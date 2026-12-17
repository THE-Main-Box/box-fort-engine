package official.sketchbook.game.components_related.vehicle.docking;

import official.sketchbook.game.util.constants.WorldConstants.Docking;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Joint;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.physics.box2d.joints.WeldJointDef;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.game.components_related.interfaces.dock.Dockable;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;
import official.sketchbook.game.components_related.interfaces.dock.JointBreakData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static official.sketchbook.PhysicsConfiguration.toMeters;

public class DockManagerComponent implements Component {

    /// Resultado da validação de um par de pontos: diz POR QUE um dock foi recusado
    public enum DockCheck {
        OK,
        MANAGER_DISPOSED,
        DISABLED,
        INVALID_PART,
        SAME_OWNER,
        NO_WELD_POINTS,
        POINT_BUSY,
        INCOMPATIBLE
    }

    // ============================================================
    // QUEBRA DE JOINT (separação forçada)
    // ============================================================

    private float settleDistanceSq = toMeters(Docking.SETTLE_DISTANCE_PX) * toMeters(Docking.SETTLE_DISTANCE_PX);
    private float breakDistanceOverridePx;
    private float previousStepSeconds;

    /// Se true, quando um dock quebra todos os docks ativos entre o mesmo par de nodes quebram junto.
    /// Se false, só o que passou do limite quebra.
    private boolean breakWholePair = true;

    /// Docks que já assentaram, identificados pela primeira joint (as joints são compartilhadas pelos dois lados)
    private final HashSet<Joint> settledJoints = new HashSet<>();

    /// Quebras detectadas/pedidas, processadas fora do step, antes da fila de dock/undock
    private final List<JointBreakData> pendingBreaks = new ArrayList<>();

    private boolean disposed = false;

    /// Pontos com dock ativo. Os DOIS lados de um dock guardam os DOIS pontos,
    /// então qualquer manager responde "este ponto está ocupado?" sem conhecer o outro lado.
    private final HashSet<DockingPart> reservedPoints = new HashSet<>();

    /// Docks ativos: permitem undock a partir de qualquer lado e dispose limpo
    private final List<ActiveDock> activeDocks = new ArrayList<>();

    /// Pedidos feitos durante o step (contact listener, fios disparados por sensor).
    /// O World está travado nesse momento: nada de createJoint/destroyJoint aqui,
    /// só enfileira. O update executa depois que o step terminou.
    private final List<DockRequest> pendingRequests = new ArrayList<>();

    private enum Action { CONTACT, MANUAL, UNDOCK }

    private record DockRequest(DockingPart local, DockingPart remote, Action action) {

    }

    /**
     * Ajusta os limiares da detecção de quebra, em PIXELS.
     *
     * @param settlePx erro máximo de âncora para o dock ser considerado assentado
     * @param breakPx  erro de âncora acima do qual um dock assentado quebra
     */
    public void setForcedSeparationThresholds(float settlePx, float breakPx) {
        float settleM = toMeters(settlePx);
        breakDistanceOverridePx = breakPx;
        settleDistanceSq = settleM * settleM;
    }

    public void setBreakWholePair(boolean breakWholePair) {
        this.breakWholePair = breakWholePair;
    }

    // ============================================================
    // PEDIDOS: seguros de chamar de dentro do step
    // ============================================================

    /**
     * Enfileira um pedido de dock. Idempotente dentro da fila atual: se já existe um
     * pedido de dock pendente para o MESMO par (nas duas ordens: A pedindo B ou B
     * pedindo A representam a mesma intenção), não duplica.
     * <p>
     * Sem essa checagem, um VehicleDockComponent com dockOnContact=true chama isto a
     * CADA frame enquanto o candidato continuar no alcance do raio e o dock ainda não
     * tiver se concretizado (o dock só acontece no próximo update), e a fila cresce
     * um pedido por frame, sem limite. Foi exatamente esse o bug observado em
     * teste: a fila acumulou 200+ pedidos idênticos antes do primeiro ser processado.
     */
    public void requestContactDock(DockingPart local, DockingPart remote) {
        if (local != null && local.canDockOnContactWith(remote)) {
            enqueue(local, remote, Action.CONTACT);
        }
    }

    public void requestDock(DockingPart local, DockingPart remote) {
        enqueue(local, remote, Action.MANUAL);
    }

    public void requestUndock(DockingPart local, DockingPart remote) {
        enqueue(local, remote, Action.UNDOCK);
    }

    private void enqueue(DockingPart local, DockingPart remote, Action action) {
        for (DockRequest request : pendingRequests) {
            if (request.action() != action) continue;
            if (request.local() == local && request.remote() == remote
                || request.local() == remote && request.remote() == local) return;
        }
        pendingRequests.add(new DockRequest(local, remote, action));
    }

    /**
     * Pede a quebra de um dock por outro sistema (dano, explosão etc.). Seguro de chamar
     * de dentro do step: só enfileira. É um pipeline separado do undock: nenhum
     * onUndocked é chamado, só onJointBreak.
     */
    public void requestJointBreak(DockingPart local, DockingPart remote, JointBreakData.Cause cause) {
        queueBreak(new JointBreakData(local, remote, cause, 0f));
    }

    private void queueBreak(JointBreakData event) {
        for (int i = 0; i < pendingBreaks.size(); i++) {
            JointBreakData pending = pendingBreaks.get(i);

            boolean samePairSameOrder = pending.local() == event.local() && pending.other() == event.other();
            boolean samePairSwapped = pending.local() == event.other() && pending.other() == event.local();

            if (samePairSameOrder || samePairSwapped) return;
        }

        pendingBreaks.add(event);
    }

    @Override
    public void postUpdate() {

    }

    public void update(float delta) {
        // O manager de objetos chama update antes de World.step(delta).
        float inverseStep = previousStepSeconds > 0 ? 1f / previousStepSeconds : 0f;
        previousStepSeconds = delta;
        detectForcedSeparations(inverseStep);

        // 2) quebras primeiro: um dock quebrado não pode ser desfeito/refeito pela fila abaixo
        processPendingBreaks();

        if (pendingRequests.isEmpty()) return;

        for (int i = 0; i < pendingRequests.size(); i++) {
            DockRequest request = pendingRequests.get(i);

            if (request.action() == Action.UNDOCK) {
                unDock(request.local(), request.remote());
            } else if (request.action() == Action.MANUAL
                || request.local().canDockOnContactWith(request.remote())) {
                tryDock(request.local(), request.remote());
            }
        }

        pendingRequests.clear();
    }

    // ============================================================
    // DETECÇÃO DE SEPARAÇÃO FORÇADA
    // ============================================================

    private void detectForcedSeparations(float inverseStep) {
        for (ActiveDock dock : activeDocks) {
            // Usa o último comando recebido antes do step, sem tratar a soltura como ruptura.
            if (!dock.local().isDockEnabled() || !dock.remote().isDockEnabled()) {
                requestUndock(dock.local(), dock.remote());
                continue;
            }
            List<Joint> joints = dock.joints();
            if (joints.isEmpty()) continue;
            float errorSq = maxAnchorErrorSq(joints);
            Joint key = joints.get(0);
            // Não interpretar o impulso inicial de alinhamento como sobrecarga.
            if (!settledJoints.contains(key)) {
                if (errorSq <= settleDistanceSq) settledJoints.add(key);
                continue;
            }
            var cause = overload(dock, errorSq, inverseStep);
            if (cause != null) queueBreaksFor(dock, errorSq, cause, inverseStep);
        }
    }

    // Zero no JSON significa limite desativado. Nesse caso vale o limite do outro lado.
    private static float sharedLimit(float a, float b) {
        if (Float.isInfinite(a)) return b;
        if (Float.isInfinite(b)) return a;
        return a * 0.5f + b * 0.5f;
    }

    private JointBreakData.Cause overload(ActiveDock dock, float errorSq, float inverseStep) {
        DockingPart a = dock.local();
        DockingPart b = dock.remote();
        float distance = toMeters(breakDistanceOverridePx > 0 ? breakDistanceOverridePx
            : Math.min(a.getBreakDistancePx(), b.getBreakDistancePx()));
        if (errorSq > distance * distance) return JointBreakData.Cause.STRETCH;
        if (inverseStep == 0) return null;

        float force = sharedLimit(a.getMaxForce(), b.getMaxForce());
        float torque = sharedLimit(a.getMaxTorque(), b.getMaxTorque());
        for (Joint joint : dock.joints()) {
            if (Float.isFinite(force) && joint.getReactionForce(inverseStep).len2() > force * force) {
                return JointBreakData.Cause.FORCE;
            }
            if (Float.isFinite(torque) && Math.abs(joint.getReactionTorque(inverseStep)) > torque) {
                return JointBreakData.Cause.TORQUE;
            }
        }
        return null;
    }

    private void queueBreaksFor(ActiveDock trigger, float triggerErrorSq, JointBreakData.Cause reason, float inverseStep) {
        queueBreak(new JointBreakData(trigger.local(), trigger.remote(), reason, (float) Math.sqrt(triggerErrorSq)));

        if (!breakWholePair) return;

        Dockable remoteOwner = trigger.remote().getOwner();
        if (remoteOwner == null) return;

        for (int i = 0; i < activeDocks.size(); i++) {
            ActiveDock candidate = activeDocks.get(i);

            if (candidate == trigger) continue;
            if (candidate.remote().getOwner() != remoteOwner) continue;

            List<Joint> joints = candidate.joints();
            float errorSq = joints.isEmpty() ? 0f : maxAnchorErrorSq(joints);

            var cause = overload(candidate, errorSq, inverseStep);
            if (cause == null) cause = JointBreakData.Cause.PAIR_COLLAPSE;

            queueBreak(new JointBreakData(
                candidate.local(),
                candidate.remote(),
                cause,
                (float) Math.sqrt(errorSq)
            ));
        }
    }

    /// Maior erro de âncora (ao quadrado, em metros) entre as joints de um dock
    private static float maxAnchorErrorSq(List<Joint> joints) {
        float max = 0f;

        for (int i = 0; i < joints.size(); i++) {
            Joint joint = joints.get(i);

            // getAnchorA/getAnchorB devolvem o MESMO Vector2 interno: copiar os valores antes da segunda chamada
            Vector2 a = joint.getAnchorA();
            float ax = a.x;
            float ay = a.y;

            Vector2 b = joint.getAnchorB();
            float dx = b.x - ax;
            float dy = b.y - ay;

            float distSq = dx * dx + dy * dy;
            if (distSq > max) max = distSq;
        }

        return max;
    }

    private void processPendingBreaks() {
        if (pendingBreaks.isEmpty()) return;

        for (int i = 0; i < pendingBreaks.size(); i++) {
            breakDock(pendingBreaks.get(i));
        }

        pendingBreaks.clear();
    }

    /**
     * Pipeline de quebra: espelho do undock, mas SEM onUndocked. Destrói as joints,
     * desregistra o dock dos dois lados e notifica onJointBreak nos dois pontos
     * (cada um recebe o evento do seu ponto de vista). Somente fora do step.
     */
    private void breakDock(JointBreakData event) {
        ActiveDock found = findActiveDock(event.local(), event.other());
        if (found == null) return; // já foi desfeito (undock ou quebra processada pelo outro manager)

        executeUndock(found);
        removeDockRecords(found);

        event.local().onJointBreak(event);
        event.other().onJointBreak(event.mirrored());
    }

    private ActiveDock findActiveDock(DockingPart local, DockingPart remote) {
        for (int i = 0; i < activeDocks.size(); i++) {
            ActiveDock candidate = activeDocks.get(i);
            if (candidate.local() == local && candidate.remote() == remote) return candidate;
        }
        return null;
    }

    // ============================================================
    // DOCK: três passos separados: validar / executar / registrar
    // Somente fora do step.
    // ============================================================

    /// Passo 1: só valida, não altera nada
    public DockCheck check(DockingPart local, DockingPart remote) {

        if (disposed) return DockCheck.MANAGER_DISPOSED;

        if (local == null || remote == null) return DockCheck.INVALID_PART;
        if (!local.isDockEnabled() || !remote.isDockEnabled()) return DockCheck.DISABLED;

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
     * Passo 2: parte física. Só cria as joints; não valida e não registra.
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

        // Ângulo que falta pra direção de B ficar exatamente oposta à de A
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
     * Passo 3: bookkeeping. Registra o dock neste manager E no do receptor.
     * O receptor só é registrado pra permitir undock a partir dos dois lados;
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
    // UNDOCK: espelho do dock: executar / desregistrar
    // ============================================================

    public void unDock(DockingPart local, DockingPart remote) {

        ActiveDock found = findActiveDock(local, remote);

        if (found == null) return;

        executeUndock(found);
        unregisterDock(found);
    }

    /// Parte física: destrói as joints (compartilhadas, uma vez só) e esquece o estado de "assentado"
    protected void executeUndock(ActiveDock activeDock) {

        List<Joint> joints = activeDock.joints();

        if (!joints.isEmpty()) {
            settledJoints.remove(joints.get(0));
        }

        for (int i = 0; i < joints.size(); i++) {
            Joint joint = joints.get(i);
            joint.getBodyA().getWorld().destroyJoint(joint);
        }
    }

    /// Bookkeeping do undock: remove o dock dos dois lados e notifica onUndocked
    protected void unregisterDock(ActiveDock activeDock) {

        DockingPart local = activeDock.local();
        DockingPart remote = activeDock.remote();

        removeDockRecords(activeDock);

        local.onUndocked(remote);
        remote.onUndocked(local);
    }

    /// Remove o dock deste manager e do receptor, sem notificar ninguém (undock e quebra notificam por conta própria)
    private void removeDockRecords(ActiveDock activeDock) {

        DockingPart local = activeDock.local();
        DockingPart remote = activeDock.remote();

        removeActiveDock(local, remote);

        Dockable remoteOwner = remote.getOwner();
        if (remoteOwner != null) { // null só em teardown: o outro lado já foi nullificado
            remoteOwner.getDockingManagerC().removeActiveDock(remote, local);
        }
    }

    void removeActiveDock(DockingPart local, DockingPart remote) {
        for (int i = activeDocks.size() - 1; i >= 0; i--) {
            ActiveDock candidate = activeDocks.get(i);
            if (candidate.local() == local && candidate.remote() == remote) {
                if (!candidate.joints().isEmpty()) settledJoints.remove(candidate.joints().get(0));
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
        pendingBreaks.clear();
        settledJoints.clear();
    }

    @Override
    public void executeDispose() {
        pendingRequests.clear();
        pendingBreaks.clear();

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
