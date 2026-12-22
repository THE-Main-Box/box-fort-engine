package official.sketchbook.game.components_related.vehicle.pieces.physical;

import official.sketchbook.engine.dataSavingSys.Editable;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.game.components_related.interact.WiringTriggererManagementComponent;
import official.sketchbook.game.components_related.interfaces.interaction.*;
import official.sketchbook.engine.components.objects.TangibleSwitchComponent;
import official.sketchbook.engine.components.objects.TimerComponent;
import official.sketchbook.game.components_related.vehicle.base.VehicleInteractableComponent;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.game.util.enumerators.VehicleComponentType.PHYSICAL_INTERNAL;

@WireInput.Ports(WireInput.DOOR)
@SaveType(VehicleDoor.TYPE_KEY)
@Editable(kind = Editable.Kind.EMBEDDED, name = "Door")
public class VehicleDoor extends VehicleInteractableComponent
    implements
    WirableObjectII,
    WiringTriggerer,
    ProximityInteractableObjectII {

    public static final String TYPE_KEY = "vehicle_door";

    /** Parede de montagem no editor. A física recebe as coordenadas finais no nó. */
    @SaveField(value = "mount_part_id", required = false)
    public int mountPartId = -1;

    @SaveField(value = "can_interact_by_wire", required = false)
    public boolean canInteractByWire = true;
    @SaveField(value = "can_interact", required = false)
    public boolean canInteract = true;

    protected boolean pendingStateUpdate = false;

    @SaveField(value = "open", required = false)
    protected boolean open;

    protected TangibleSwitchComponent tangibleComponent;


    protected final List<InteractionTriggerer> nearList = new ArrayList<>();

    protected final TimerComponent closeTimer = new TimerComponent();

    /// Construtor "vivo" ? usado quando o jogo cria a porta diretamente
    /// (editor, spawn manual, testSubmarinePersistence etc).
    public VehicleDoor(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData,
        float closeTime,
        boolean open
    ) {
        super(id, PHYSICAL_INTERNAL, fixData, triggerFixData);
        this.open = open;

        this.closeTimer.setTargetTime(closeTime);
    }

    public VehicleDoor(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData,
        boolean open
    ) {
        super(id, PHYSICAL_INTERNAL, fixData, triggerFixData);
        this.open = open;
    }

    /// Construtor vazio ? exigido pra reflection (getEmbeddedList/newInstance).
    /// Fica em estado incompleto de prop�sito at� load() popular os campos.
    public VehicleDoor() {
        super();
    }

    @Override
    public void initObject() {
        super.initObject();
        this.tangibleComponent = new TangibleSwitchComponent(
            fixList.get(0).getFilterData().maskBits,
            !open,
            fixList
        );
        tangibleComponent.updateTangibleState();
    }

    @SaveField(value = "held_open", required = false)
    private boolean heldOpen;

    @Override
    public void receiveSignal(ControlSignal signal, WireInput input) {
        if (input != WireInput.DOOR || !canInteractByWire()) return;
        heldOpen = signal == ControlSignal.ON;
        updateDoorOpenState(signal.apply(open));
    }

    @Override
    protected void executeUpdate(float delta) {
        if (heldOpen) return;
        if (!open || isNear() || closeTimer.getTargetTime() <= 0) {
            closeTimer.stop();
            closeTimer.reset();
            return;
        }
        if (!closeTimer.isRunning()) closeTimer.start();
        closeTimer.update(delta);
        if (closeTimer.isFinished()) updateDoorOpenState(false);
    }

    @Override
    public void executeInteraction(InteractionTriggerer triggerer) {
        updateDoorOpenState(!this.open);

        if (getTriggerManager().hasTriggerer(this))
            shootInteractionBySelf();
    }

    @Override
    public void executeWiringInteraction() {
        updateDoorOpenState(!this.open);

    }

    @Override
    protected void executePostUpdate() {
        super.executePostUpdate();
        if (!pendingStateUpdate) return;
        tangibleComponent.updateTangibleState();
        pendingStateUpdate = false;
    }

    protected void updateDoorOpenState(boolean newOpenState) {
        if (!newOpenState) heldOpen = false;
        if (newOpenState == open) return;
        this.open = newOpenState;
        this.tangibleComponent.setTangible(!newOpenState);
        this.pendingStateUpdate = true;
    }

    //    protected void updateDoorOpenState(boolean newOpenState) {
//        if (newOpenState == open) return;
//        this.open = newOpenState;
//        this.tangibleComponent.setTangible(!newOpenState);
//        this.pendingStateUpdate = true;
//    }

    public String interactionHint() { return isOpen() ? "Fechar porta" : "Abrir porta"; }

    @Override public boolean canInteract() {
        return canInteract;
    }

    @Override
    public boolean canInteractByWire() {
        return canInteractByWire;
    }

    @Override
    public WiringTriggererManagementComponent getTriggerManager() {
        return ((WiringTriggerManagerII) ownerSection).getWiringTriggerManagerC();
    }

    @Override
    public List<InteractionTriggerer> getNearList() {
        return nearList;
    }

    // ============================================================
    // SERIALIZA��O ? o pr�prio componente sabe se descrever
    // ============================================================

    @Override
    public SaveData toSaveData() {
        return super.toSaveData().put("close_time", closeTimer.getTargetTime());
    }

    @Override
    public void load(SaveData data) {
        canInteract = canInteractByWire = false;
        super.load(data);
        if (fixData == null) throw new IllegalArgumentException("Porta sem fixture: " + id);
        closeTimer.setTargetTime(data.getFloat("close_time", 0));
        type = PHYSICAL_INTERNAL;
    }

    @Override
    public boolean toUpdate() {
        return true;
    }

    @Override
    public boolean toPostUpdate() {
        return true;
    }

    public boolean isOpen() {
        return open;
    }

}
