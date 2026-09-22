package official.sketchbook.game.components_related.vehicle.docking;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Joint;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.physics.box2d.joints.WeldJointDef;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.game.components_related.interfaces.dock.Dockable;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class DockManagerComponent implements Component {

    /// Resultado da validação de um par de pontos — diz POR QUE um dock foi recusado
    public enum DockCheck {
        OK,
        MANAGER_DISPOSED,
        INVALID_PART,
        SAME_OWNER,
        NO_WELD_POINTS,
        POINT_BUSY,
        INCOMPATIBLE
    }

    private boolean disposed = false;

    /// Pontos com dock ativo. Os DOIS lados de um dock guardam os DOIS pontos,
    /// então qualquer manager responde "este ponto está ocupado?" sem conhecer o outro lado.
    private final HashSet<DockingPart> reservedPoints = new HashSet<>();

    /// Docks ativos — permitem undock a partir de qualquer lado e dispose limpo
    private final List<ActiveDock> activeDocks = new ArrayList<>();

    /// Pedidos feitos durante o step (contact listener, fios disparados por sensor).
    /// O World está travado nesse momento: nada de createJoint/destroyJoint aqui,
    /// só enfileira. O postUpdate executa depois que o step terminou.
    private final List<DockRequest> pendingRequests = new ArrayList<>();

    private record DockRequest(DockingPart local, DockingPart remote, boolean undock) {

    }

    // ============================================================
    // PEDIDOS — seguros de chamar de dentro do step
    // ============================================================

    /**
     * Enfileira um pedido de dock. Idempotente dentro da fila atual: se já existe um
     * pedido de dock pendente para o MESMO par (nas duas ordens — A pedindo B ou B
     * pedindo A representam a mesma intenção), não duplica.
     * <p>
     * Sem essa checagem, um VehicleDockComponent com dockOnContact=true chama isto a
     * CADA frame enquanto o candidato continuar no alcance do raio e o dock ainda não
     * tiver se concretizado (o dock só acontece no próximo postUpdate) — a fila cresce
     * um pedido por frame, sem limite, enquanto os dois docks ficarem próximos e o
     * pedido ainda não tiver sido processado. Foi exatamente esse o bug observado em
     * teste: a fila acumulou 200+ pedidos idênticos antes do primeiro ser processado.
     */
    public void requestDock(DockingPart local, DockingPart remote) {
        if (hasPendingDock(local, remote)) return;

        pendingRequests.add(new DockRequest(local, remote, false));
    }

    private boolean hasPendingDock(DockingPart local, DockingPart remote) {
        for (int i = 0; i < pendingRequests.size(); i++) {
            DockRequest request = pendingRequests.get(i);
            if (request.undock()) continue;

            boolean samePairSameOrder = request.local() == local && request.remote() == remote;
            boolean samePairSwapped = request.local() == remote && request.remote() == local;

            if (samePairSameOrder || samePairSwapped) return true;
        }
        return false;
    }

    public void requestUndock(DockingPart local, DockingPart remote) {
        pendingRequests.add(new DockRequest(local, remote, true));
    }

    /// Precisa estar registrado no componentManager do node COM postUpdate ligado
    @Override
    public void postUpdate() {

    }

    public void update(float delta){
        executeDockUpdateLogic();
    }

    private void executeDockUpdateLogic(){
        if (pendingRequests.isEmpty()) return;

        for (int i = 0; i < pendingRequests.size(); i++) {
            DockRequest request = pendingRequests.get(i);

            if (request.undock()) {
                unDock(request.local(), request.remote());
            } else {
                tryDock(request.local(), request.remote());
            }
        }

        pendingRequests.clear();
    }

    // ============================================================
    // DOCK — três passos separados: validar / executar / registrar
    // Somente fora do step.
    // ============================================================

    /// Passo 1: só valida, não altera nada
    public DockCheck check(DockingPart local, DockingPart remote) {

        if (disposed) return DockCheck.MANAGER_DISPOSED;

        if (local == null || remote == null) return DockCheck.INVALID_PART;

        Dockable localOwner = local.getOwner();
        Dockable remoteOwner = remote.getOwner();

        if (localOwner == null || remoteOwner == null) return DockCheck.INVALID_PART;

        // Joint de um body com ele mesmo é inválida no Box2D
        if (localOwner == remoteOwner) return DockCheck.SAME_OWNER;

        // Sem pontos de solda seria um "dock" sem conexão física
        if (local.getWeldPoints().isEmpty() || remote.getWeldPoints().isEmpty()) {
            return DockCheck.NO_WELD_POINTS;
        }

        // O ponto remoto pode estar ocupado num dock com um terceiro,
        // e só o manager do dono dele sabe disso
        if (isDocked(local) || remoteOwner.getDockingManagerC().isDocked(remote)) {
            return DockCheck.POINT_BUSY;
        }

        if (!local.isCompatibleWith(remote)) return DockCheck.INCOMPATIBLE;

        return DockCheck.OK;
    }

    /// Valida e, se OK, executa e registra
    public DockCheck tryDock(DockingPart local, DockingPart remote) {


        DockCheck result = check(local, remote);
        if (result != DockCheck.OK) return result;

        List<Joint> joints = executeDock(local, remote);
        registerDock(local, remote, joints);

        return DockCheck.OK;
    }

    /**
     * Passo 2: parte física. Só cria as joints — não valida e não registra.
     * <p>
     * O referenceAngle NÃO é o ângulo relativo atual: é o ângulo em que as portas ficam
     * exatamente de frente. Assim o weld corrige o desvio residual (dentro da tolerância
     * já validada em check) e o resultado é sempre a pose correta de dock.
     */
    protected List<Joint> executeDock(DockingPart local, DockingPart remote) {

        Body bodyA = local.getOwner().getBody();
        Body bodyB = remote.getOwner().getBody();

        World world = bodyA.getWorld();

        List<Vector2> localWeldPoints = local.getWeldPoints();
        List<Vector2> remoteWeldPoints = remote.getWeldPoints();

        int weldCount = Math.min(localWeldPoints.size(), remoteWeldPoints.size());

        Vector2 rotA = local.getRotation();
        Vector2 rotB = remote.getRotation();

        // ângulo que falta pra direção de B ficar exatamente oposta à de A
        float facingError = wrapPi(
            (float) Math.atan2(rotB.y, rotB.x)
                - (float) Math.atan2(rotA.y, rotA.x)
                - MathUtils.PI
        );

        float referenceAngle = bodyB.getAngle() - bodyA.getAngle() - facingError;

        List<Joint> createdJoints = new ArrayList<>(weldCount);

        for (int i = 0; i < weldCount; i++) {

            WeldJointDef jointDef = new WeldJointDef();

            jointDef.bodyA = bodyA;
            jointDef.bodyB = bodyB;

            jointDef.localAnchorA.set(localWeldPoints.get(i));
            jointDef.localAnchorB.set(remoteWeldPoints.get(i));

            jointDef.referenceAngle = referenceAngle;

            jointDef.collideConnected = false;

            Joint joint = world.createJoint(jointDef);
            createdJoints.add(joint);
        }

        return createdJoints;
    }

    /**
     * Passo 3: bookkeeping. Registra o dock neste manager E no do receptor —
     * o receptor só é registrado pra permitir undock a partir dos dois lados;
     * as joints são as mesmas (compartilhadas pelas duas bodies).
     */
    protected void registerDock(DockingPart local, DockingPart remote, List<Joint> joints) {

        DockManagerComponent remoteManager = remote.getOwner().getDockingManagerC();

        addActiveDock(new ActiveDock(local, remote, joints));
        remoteManager.addActiveDock(new ActiveDock(remote, local, joints));

        local.onDocked(remote);
        remote.onDocked(local);
    }

    void addActiveDock(ActiveDock activeDock) {
        activeDocks.add(activeDock);
        reservedPoints.add(activeDock.local());
        reservedPoints.add(activeDock.remote());
    }

    // ============================================================
    // UNDOCK — espelho do dock: executar / desregistrar
    // ============================================================

    public void unDock(DockingPart local, DockingPart remote) {

        ActiveDock found = null;

        for (int i = 0; i < activeDocks.size(); i++) {
            ActiveDock candidate = activeDocks.get(i);
            if (candidate.local() == local && candidate.remote() == remote) {
                found = candidate;
                break;
            }
        }

        if (found == null) return;

        executeUndock(found);
        unregisterDock(found);
    }

    /// Parte física: destrói as joints (compartilhadas — uma vez só)
    protected void executeUndock(ActiveDock activeDock) {

        List<Joint> joints = activeDock.joints();

        for (int i = 0; i < joints.size(); i++) {
            Joint joint = joints.get(i);
            joint.getBodyA().getWorld().destroyJoint(joint);
        }
    }

    /// Bookkeeping: remove o dock deste manager e do receptor
    protected void unregisterDock(ActiveDock activeDock) {

        DockingPart local = activeDock.local();
        DockingPart remote = activeDock.remote();

        removeActiveDock(local, remote);

        Dockable remoteOwner = remote.getOwner();
        if (remoteOwner != null) { // null só em teardown: o outro lado já foi nullificado
            remoteOwner.getDockingManagerC().removeActiveDock(remote, local);
        }

        local.onUndocked(remote);
        remote.onUndocked(local);
    }

    void removeActiveDock(DockingPart local, DockingPart remote) {
        for (int i = activeDocks.size() - 1; i >= 0; i--) {
            ActiveDock candidate = activeDocks.get(i);
            if (candidate.local() == local && candidate.remote() == remote) {
                activeDocks.remove(i);
                break;
            }
        }

        reservedPoints.remove(local);
        reservedPoints.remove(remote);
    }

    // ============================================================
    // CONSULTAS
    // ============================================================

    public boolean isDocked(DockingPart part) {
        return reservedPoints.contains(part);
    }

    /// Dock ativo em que `local` é o ponto deste lado, ou null se estiver livre
    public ActiveDock findActiveDock(DockingPart local) {
        for (int i = 0; i < activeDocks.size(); i++) {
            ActiveDock candidate = activeDocks.get(i);
            if (candidate.local() == local) return candidate;
        }
        return null;
    }

    private static float wrapPi(float angle) {
        angle %= MathUtils.PI2;
        if (angle > MathUtils.PI) angle -= MathUtils.PI2;
        else if (angle < -MathUtils.PI) angle += MathUtils.PI2;
        return angle;
    }

    // ============================================================
    // CICLO DE VIDA
    // ============================================================

    @Override
    public void initObject() {

    }

    @Override
    public void nullifyReferences() {
        // limpa referências pra não segurar Body/World/DockingPart vivos
        // além do necessário após dispose
        activeDocks.clear();
        reservedPoints.clear();
        pendingRequests.clear();
    }

    @Override
    public void executeDispose() {
        pendingRequests.clear();

        // desfaz TODOS os docks em que este manager participa, pra não deixar
        // Joint órfã no World. Precisa rodar ANTES de os bodies serem destruídos.
        for (int i = activeDocks.size() - 1; i >= 0; i--) {
            ActiveDock activeDock = activeDocks.get(i);
            executeUndock(activeDock);
            unregisterDock(activeDock);
        }
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

}
