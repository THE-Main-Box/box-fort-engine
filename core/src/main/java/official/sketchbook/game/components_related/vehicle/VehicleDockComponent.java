package official.sketchbook.game.components_related.vehicle;

import official.sketchbook.game.util.constants.WorldConstants.Docking;
import official.sketchbook.engine.util.exceptions.LocalToPersistenceDataCoherenceException;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.util.exceptions.IncorrectIntegrationInterfaceImplementation;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.game.components_related.interact.WiringTriggererManagementComponent;
import official.sketchbook.game.components_related.interfaces.dock.Dockable;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;
import official.sketchbook.game.components_related.interfaces.dock.JointBreakData;
import official.sketchbook.game.components_related.interfaces.interaction.*;
import official.sketchbook.game.components_related.physics.RayCastDockDetectionComponent;
import official.sketchbook.game.components_related.vehicle.base.VehicleInteractableComponent;
import official.sketchbook.game.components_related.vehicle.docking.ActiveDock;
import official.sketchbook.game.components_related.vehicle.docking.DockManagerComponent;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;
import official.sketchbook.game.util.enumerators.VehicleComponentType;

import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.PhysicsConfiguration.toMeters;

/**
 * Ponto de dock. Três formas de acionar:
 * - jogador (executeInteraction)
 * - fio (executeWiringInteraction)
 * - raycast por weld point, contra outro DockingPart compatível (dockOnContact)
 * <p>
 * As três só ENFILEIRAM pedido no DockManagerComponent — quem cria/destrói
 * joints é o manager, no postUpdate, fora do step.
 */
@SaveType(VehicleDockComponent.TYPE_KEY)
public class VehicleDockComponent extends VehicleInteractableComponent
    implements
    DockingPart,
    InteractableObjectII,
    ProximityInteractableObjectII,
    WirableObjectII,
    WiringTriggerer {


    public static final String TYPE_KEY = "base_vehicle_docking_part";

    /// Pontos de solda — locais ao body do node, em metros
    @SaveField(value = "weld_points", required = false)
    protected List<Vector2> weldPoints = new ArrayList<>();

    /// Interagentes (player etc.) perto da porta — usado pelo ProximityInteractableObjectII
    protected final List<InteractionTriggerer> nearList = new ArrayList<>();

    /// Dimensões da porta, em metros — só mudam em updateDimensions()
    protected final Vector2 dimensions = new Vector2();

    /// Direção "de fora" da porta no espaço do body (unitário). Ex: (1, 0) = porta virada pra +x
    @SaveField("local_orientation")
    protected Vector2 localOrientation = new Vector2();

    /// Direção da porta no mundo (unitário) — buffer, atualizado a cada getRotation()
    protected final Vector2 rotation = new Vector2();

    /// Detecção de outro dock por raycast — um raio por weld point, ver RayCastDockDetectionComponent.
    /// NÃO é registrado como componente separado no componentManager: detectDock() é chamado
    /// explicitamente por este componente, em executePostUpdate(), pra não depender de ordem
    /// de registro entre dois componentes distintos.
    protected RayCastDockDetectionComponent dockDetectionC;

    /// Alcance do raio de detecção, em PIXELS — repassado ao dockDetectionC em initObject()
    @SaveField(value = "dock_radius", required = false)
    protected float dockRadius = 20f;

    /// Se true, detectar um dock compatível e livre no raio faz o dock sozinho
    @SaveField(value = "dock_on_contact", required = false)
    protected boolean dockOnContact = true;

    // Newtons e newton-metros por solda. Zero desativa o limite correspondente.
    @SaveField(value = "max_force", required = false)
    private float maxForce;
    @SaveField(value = "max_torque", required = false)
    private float maxTorque;
    @SaveField(value = "break_distance", required = false)
    private float breakDistancePx = Docking.DEFAULT_BREAK_DISTANCE_PX;

    @Override
    public float getMaxForce() { return maxForce == 0 ? Float.POSITIVE_INFINITY : maxForce; }

    @Override
    public float getMaxTorque() { return maxTorque == 0 ? Float.POSITIVE_INFINITY : maxTorque; }

    @Override
    public float getBreakDistancePx() { return breakDistancePx; }

    public void setBreakLimits(float force, float torque, float distancePx) {
        if (!Float.isFinite(force) || force < 0 || !Float.isFinite(torque) || torque < 0
            || !Float.isFinite(distancePx) || distancePx <= Docking.SETTLE_DISTANCE_PX) {
            throw new LocalToPersistenceDataCoherenceException("Limites de ruptura inválidos no dock " + id);
        }
        maxForce = force;
        maxTorque = torque;
        breakDistancePx = distancePx;
    }

    /// Parceiro recém-liberado: sem isso o dockOnContact re-dockaria no frame seguinte
    /// ao undock, enquanto o raio ainda alcançar o mesmo parceiro. Some quando o raio
    /// para de detectá-lo.
    protected VehicleDockComponent releasedPartner;

    public VehicleDockComponent(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData,
        Vector2 localOrientation,
        List<Vector2> weldPoints
    ) {
        super(
            id,
            VehicleComponentType.PHYSICAL_EXTERNAL,
            fixData,
            triggerFixData
        );

        this.setLocalOrientation(
            localOrientation.x,
            localOrientation.y
        );

        this.weldPoints.addAll(weldPoints);
    }

    /// Construtor vazio — exigido pra reflection (registry).
    public VehicleDockComponent() {
    }

    @Override
    public void attachToSection(VehicleSection section) {
        if (section instanceof Dockable) {
            super.attachToSection(section);
        } else {
            throw new IncorrectIntegrationInterfaceImplementation(
                section.getClass().getName()
                    + " nao implementa a interface: "
                    + Dockable.class.getSimpleName()
            );
        }
    }

    @Override
    public void initObject() {
        super.initObject();

        updateDimensions();

        dockDetectionC = new RayCastDockDetectionComponent(this, getRayCastPool());
        dockDetectionC.dockRadius = dockRadius;
        dockDetectionC.initObject();

    }

    private RayCastPool getRayCastPool() {
        return RayCastPool.getInstance();
    }

    // ============================================================
    // DIMENSÕES / ROTAÇÃO — direto do Box2D, sem Transform
    // ============================================================

    @Override
    public void updateDimensions() {
        FixtureData portData = fixData != null ? fixData : triggerFixData;
        dimensions.set(toMeters(portData.width), toMeters(portData.height));
    }

    /// Só o body rotaciona: a direção no mundo é a orientação local levada pra o mundo pelo body
    @Override
    public void updateRotation() {
        rotation.set(getOwner().getBody().getWorldVector(localOrientation));
    }

    @Override
    public Vector2 getDimensions() {
        return dimensions;
    }

    @Override
    public Vector2 getRotation() {
        updateRotation();
        return rotation;
    }

    // ============================================================
    // ACIONAMENTO
    // ============================================================

    /**
     * Roda o raycast (chamada explícita e ÚNICA — dockDetectionC não é um componente
     * registrado à parte) e, se achou candidato compatível e livre, enfileira o pedido
     * de dock no manager. O manager processa a fila no PRÓPRIO postUpdate() dele —
     * então isso só funciona de fato se DockManagerComponent estiver registrado no
     * componentManager do node com a flag de postUpdate LIGADA (terceiro argumento de
     * componentManager.add(dockManagerC, ..., true)). Sem isso, requestDock() enfileira
     * e o pedido nunca é consumido.
     */
    @Override
    protected void executePostUpdate() {
        dockDetectionC.detectDock();

        if (!dockOnContact) {
            return;
        }

        if (isDocked()) {
            return;
        }

        DockingPart candidate = dockDetectionC.getDetected();

        if (candidate == null) {
            return; // raio não achou nada — já logado dentro de detectDock() se DOCK_DEBUG_LOG estiver ligado
        }

        if (candidate == releasedPartner) {
            return;
        }

        if (!(candidate instanceof VehicleDockComponent other)) {
            return;
        }

        if (other.isDisposed()) {
            return;
        }

        if (other.isDocked()) {
            return;
        }

        if (!isCompatibleWith(other)) {
            return;
        }

        getOwner().getDockingManagerC().requestDock(this, other);
    }

    @Override
    protected void executeUpdate(float delta) {

    }

    @Override
    public boolean toUpdate() {
        return true;
    }

    @Override
    public boolean toPostUpdate() {
        return true;
    }

    /// Jogador
    @Override
    public void executeInteraction(InteractionTriggerer triggerer) {
        toggleDock();
    }

    /// Fio
    @Override
    public void executeWiringInteraction() {
        toggleDock();
    }

    @Override
    public boolean canInteract() {
        return canToggleDock();
    }

    @Override
    public boolean canInteractByWire() {
        return canToggleDock();
    }

    /// Docado → pede undock. Livre → pede dock com o candidato detectado, se compatível.
    /// Ação manual: ignora a trava do dockOnContact/releasedPartner.
    private void toggleDock() {
        DockManagerComponent manager = getOwner().getDockingManagerC();

        ActiveDock active = manager.findActiveDock(this);
        if (active != null) {
            manager.requestUndock(this, active.remote());
            return;
        }

        VehicleDockComponent candidate = findManualCandidate();
        if (candidate != null) {
            manager.requestDock(this, candidate);
        }
    }

    private boolean canToggleDock() {
        return isDocked() || findManualCandidate() != null;
    }

    public boolean isDocked() {
        return getOwner().getDockingManagerC().isDocked(this);
    }

    private VehicleDockComponent findManualCandidate() {
        DockingPart candidate = dockDetectionC.getDetected();
        if (!(candidate instanceof VehicleDockComponent other)) return null;
        if (other.isDisposed() || other.isDocked()) return null;
        if (!isCompatibleWith(other)) return null;
        return other;
    }

    // ============================================================
    // DockingPart
    // ============================================================

    @Override
    public Dockable getOwner() {
        return (Dockable) ownerSection;
    }

    @Override
    public List<Vector2> getWeldPoints() {
        return weldPoints;
    }

    /// Direção "de fora" da porta no espaço do body. Não pode ser zero.
    public void setLocalOrientation(float x, float y) {
        if (x == 0f && y == 0f) {
            throw new IllegalArgumentException("A orientacao da porta nao pode ser o vetor zero");
        }
        localOrientation.set(x, y).nor();
    }

    public void setDockOnContact(boolean dockOnContact) {
        this.dockOnContact = dockOnContact;
    }

    public boolean isDockOnContact() {
        return dockOnContact;
    }

    public void setDockRadius(float dockRadius) {
        this.dockRadius = dockRadius;
        if (dockDetectionC != null) {
            dockDetectionC.dockRadius = dockRadius;
        }
    }

    public float getDockRadius() {
        return dockRadius;
    }

    @Override
    public void onUndocked(DockingPart other) {
        releasedPartner = other instanceof VehicleDockComponent otherDock ? otherDock : null;
    }

    @Override
    public void onJointBreak(JointBreakData event) {
        releasedPartner = event.other() instanceof VehicleDockComponent otherDock ? otherDock : null;
    }

    // ============================================================
    // ProximityInteractableObjectII
    // ============================================================

    @Override
    public List<InteractionTriggerer> getNearList() {
        return nearList;
    }

    // ============================================================
    // WiringTriggerer
    // ============================================================

    @Override
    public WiringTriggererManagementComponent getTriggerManager() {
        return ((WiringTriggerManagerII) ownerSection).getWiringTriggerManagerC();
    }

    // ============================================================
    // SERIALIZAÇÃO
    // ============================================================

    @Override
    public void load(SaveData data) {
        super.load(data);
        setBreakLimits(maxForce, maxTorque, breakDistancePx);
        if (fixData == null || triggerFixData == null) {
            throw new IllegalArgumentException("Dock sem fixtures: " + id);
        }
        type = VehicleComponentType.PHYSICAL_EXTERNAL;
    }

    // ============================================================
    // CICLO DE VIDA
    // ============================================================

    @Override
    public void executeDispose() {
        super.executeDispose();
        if (dockDetectionC != null) {
            dockDetectionC.executeDispose();
        }
        nearList.clear();
        releasedPartner = null;
    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
        if (dockDetectionC != null) {
            dockDetectionC.nullifyReferences();
            dockDetectionC = null;
        }
        releasedPartner = null;
    }
}
