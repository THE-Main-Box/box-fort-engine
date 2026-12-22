package official.sketchbook.game.components_related.vehicle.pieces.physical;

import official.sketchbook.engine.dataSavingSys.Editable;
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
 * joints é o manager, no update, fora do step.
 */
@WireInput.Ports(WireInput.DOCK)
@SaveType(VehicleDockComponent.TYPE_KEY)
@Editable(kind = Editable.Kind.EMBEDDED, name = "Dock", config = VehicleDockComponent.DockConfig.class)
public class VehicleDockComponent extends VehicleInteractableComponent
    implements
    DockingPart,
    InteractableObjectII,
    ProximityInteractableObjectII,
    WiringControllableObjectII,
    SerializableWirableConfigurable,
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

    @SaveField(value = "dock_enabled", required = false)
    private boolean dockEnabled = true;

    @Editable(kind = Editable.Kind.EMBEDDED, name = "Dock config")
    public record DockConfig(boolean enabled, Boolean docked) implements WiringConfig {
        public DockConfig(boolean enabled) { this(enabled, null); }
    }

    private DockConfig currentConfig;
    private boolean commandPending;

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
        return RayCastPool.getInstance(getOwner().getBody().getWorld());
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

    /** Detecta após a física. O manager consome o pedido no próximo update. */
    @Override
    protected void executePostUpdate() {
        dockDetectionC.detectDock();

        if (dockDetectionC.getDetected() != releasedPartner) releasedPartner = null;
        if (isDocked()) return;

        VehicleDockComponent other = findCandidate();
        if (other != null) {
            getOwner().getDockingManagerC().requestContactDock(this, other);
        }
    }

    @Override
    public void receiveSignal(ControlSignal signal, WireInput input) {
        if (input == WireInput.DOCK) requestCoupling(signal.apply(isDocked()));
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
        shootInteractionBySelf();
    }

    /// Fio
    @Override
    public void executeWiringInteraction() {
        if (commandPending) {
            commandPending = false;
            if (currentConfig.docked() == null) setDockEnabled(currentConfig.enabled());
            else requestCoupling(currentConfig.docked());
        } else {
            toggleDock();
        }
    }

    @Override
    public void setCurrentConfiguration(WiringConfig config) {
        if (config instanceof DockConfig dockConfig) {
            currentConfig = dockConfig;
            commandPending = true;
        }
    }

    @Override
    public DockConfig getCurrentConfiguration() {
        return currentConfig;
    }

    @Override
    public SaveData saveWiringConfig(WiringConfig config) {
        if (!(config instanceof DockConfig dock)) return null;
        var state = new SaveData().put("dock_enabled", dock.enabled());
        if (dock.docked() != null) state.put("docked",dock.docked());
        return state;
    }

    @Override
    public void loadWiringConfig(SaveData data) {
        currentConfig = new DockConfig(data.getBooleanRequired("dock_enabled"),
            data.has("docked") ? data.getBooleanRequired("docked") : null);
        commandPending = false;
    }

    /** O manager aplica os pedidos entre steps. Soltar mantém a porta disponível. */
    public boolean requestCoupling(boolean docked) {
        var manager = getOwner().getDockingManagerC();
        if (!docked) {
            var connection = manager.findActiveDock(this);
            if (connection != null) manager.requestUndock(this,connection.remote());
            return true;
        }
        setDockEnabled(true);
        if (isDocked()) return true;
        var candidate = findCandidate();
        if (candidate == null) return false;
        manager.requestDock(this,candidate);
        return true;
    }

    @Override
    public String interactionHint() { return isDocked() ? "Desacoplar" : "Acoplar"; }

    @Override public boolean canInteract() {
        return !dockEnabled || isDocked() || findCandidate() != null;
    }

    @Override
    public boolean canInteractByWire() {
        return commandPending || canInteract();
    }

    @Override
    public boolean isDockEnabled() {
        return dockEnabled;
    }

    public void setDockEnabled(boolean enabled) {
        if (dockEnabled == enabled) return;
        dockEnabled = enabled;
        releasedPartner = null;
    }

    private void toggleDock() {
        if (dockEnabled && isDocked()) {
            setDockEnabled(false);
            return;
        }

        setDockEnabled(true);
        VehicleDockComponent candidate = findCandidate();
        if (candidate != null) {
            getOwner().getDockingManagerC().requestDock(this, candidate);
        }
    }

    public boolean isDocked() {
        return getOwner().getDockingManagerC().isDocked(this);
    }

    private VehicleDockComponent findCandidate() {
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

    @Override
    public boolean acceptsContactFrom(DockingPart other) {
        return other != releasedPartner && DockingPart.super.acceptsContactFrom(other);
    }

    @Override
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
        releasedPartner = dockEnabled && other instanceof VehicleDockComponent otherDock
            && otherDock.isDockEnabled() ? otherDock : null;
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
