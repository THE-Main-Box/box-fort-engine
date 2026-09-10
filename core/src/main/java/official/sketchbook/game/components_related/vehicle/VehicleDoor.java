package official.sketchbook.game.components_related.vehicle;


import official.sketchbook.engine.components.interact.InteractTriggerComponent;
import official.sketchbook.engine.components.interact.WiringTriggererManagementComponent;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction.InteractionTriggerer;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction.ProximityInteractableObjectII;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction.WirableObjectII;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction.WiringTriggerer;
import official.sketchbook.engine.components.objects.TangibleSwitchComponent;
import official.sketchbook.engine.components.objects.TimerComponent;
import official.sketchbook.engine.components.vehicle.VehicleInteractableComponent;
import official.sketchbook.engine.obj_tree.vehicle_related.SubmarineNode;
import official.sketchbook.engine.util.enumerators.VehicleComponentType;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;

import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.engine.util.enumerators.VehicleComponentType.PHYSICAL_INTERNAL;

public class VehicleDoor extends VehicleInteractableComponent
    implements
    WirableObjectII,
    WiringTriggerer,
    ProximityInteractableObjectII {

    public static final String TYPE_KEY = "vehicle_door";

    public boolean
        open,
        broken,
        locked;

    private TangibleSwitchComponent tangibleComponent;
    private boolean
        pendingStateUpdate = false;
    private List<InteractionTriggerer> nearList;

    private TimerComponent closeTimer = new TimerComponent();

    /// Construtor "vivo" ? usado quando o jogo cria a porta diretamente
    /// (editor, spawn manual, testSubmarinePersistence etc).
    public VehicleDoor(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData,
        float closeTime,
        boolean broken,
        boolean locked,
        boolean open
    ) {
        super(id, PHYSICAL_INTERNAL, fixData, triggerFixData);
        this.broken = broken;
        this.locked = locked;
        this.open = open;

        this.closeTimer.setTargetTime(closeTime);
    }

    public VehicleDoor(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData,
        boolean broken,
        boolean locked,
        boolean open
    ) {
        super(id, PHYSICAL_INTERNAL, fixData, triggerFixData);
        this.broken = broken;
        this.locked = locked;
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
            open,
            fixList
        );
        this.nearList = new ArrayList<>();
    }

    @Override
    protected void executeUpdate(float delta) {
        updateClosingState();

        closeTimer.update(delta);
    }

    private void updateClosingState(){
        if(isNear() || !open) return;

        if(closeTimer.isFinished()){
            this.updateDoorOpenState(false);
        } else {
            closeTimer.reset();
            closeTimer.start();
        }

    }

    @Override
    public void executeInteraction(InteractionTriggerer triggerer) {
        updateDoorOpenState(!this.open);

        if(getTriggerManager().hasTriggerer(this))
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

    public boolean canInteract() {
        return !broken && !locked;
    }

    @Override
    public boolean canWireInteract() {
        return canInteract();
    }

    @Override
    public WiringTriggererManagementComponent getTriggerManager() {
        return ( (SubmarineNode) ownerSection).getWiringTriggerManagerC();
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
        return new SaveData()
            .put("id", id)
            .putTypeKey(TYPE_KEY)
            .putEmbedded("fix_data", FixtureDataBlueprint.toBlueprint(fixData))
            .putEmbedded("trigger_fix_data", FixtureDataBlueprint.toBlueprint(triggerFixData))
            .put("close_time", closeTimer.getTargetTime())
            .put("broken", broken)
            .put("locked", locked)
            .put("open", open);
    }

    @Override
    public void load(SaveData data) {
        this.id = data.getStringRequired("id");

        FixtureDataBlueprint fixBp = data.getEmbedded("fix_data", FixtureDataBlueprint.class);
        FixtureDataBlueprint triggerBp = data.getEmbedded("trigger_fix_data", FixtureDataBlueprint.class);

        // globalOffset s� existe no momento de attach (depende de onde o
        // componente est� no node) ? aqui usamos 0,0, e attachToSection
        // pode reaplicar o offset real antes de initObject() se precisar.
        this.fixData = fixBp.toFixtureData(0, 0);
        this.triggerFixData = triggerBp.toFixtureData(0, 0);

        this.closeTimer.setTargetTime(
            data.getFloat("close_time", 0)
        );

        this.broken = data.getBoolean("broken", false);
        this.locked = data.getBoolean("locked", false);
        this.open = data.getBoolean("open", false);

        this.type = VehicleComponentType.PHYSICAL_INTERNAL;
    }

    @Override
    public boolean toUpdate() {
        return true;
    }

    @Override
    public boolean toPostUpdate() {
        return true;
    }
}
