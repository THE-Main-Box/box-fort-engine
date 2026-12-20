package official.sketchbook.game.components_related.vehicle.pieces.logical;

import official.sketchbook.engine.dataSavingSys.Editable;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.game.components_related.interfaces.interaction.InteractionTriggerer;
import official.sketchbook.engine.components.sys_utils.system_utilitary.ControllerGroup;
import official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent;
import official.sketchbook.game.components_related.vehicle.base.VehicleInteractableComponent;
import official.sketchbook.game.util.enumerators.VehicleComponentType;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import java.util.ArrayList;
import java.util.Map;

@SaveType(VehicleControllerComponent.TYPE_KEY)
@Editable(kind = Editable.Kind.EMBEDDED, name = "Controller")
public class VehicleControllerComponent extends VehicleInteractableComponent {

    public static final String TYPE_KEY = "vehicle_controller";

    @SaveField(value = "groups", required = false)
    private ArrayList<ControllerGroup> groups;

    public VehicleControllerComponent(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData
    ) {
        super(id, VehicleComponentType.LOGICAL_INTERNAL, fixData, triggerFixData);
        this.groups = new ArrayList<>();
    }

    /// Construtor vazio ? exigido pra reflection (registry).
    public VehicleControllerComponent() {
        super();
        this.groups = new ArrayList<>();
    }

    @Override
    public void initObject() {
        super.initObject();
    }

    @Override
    public void executeInteraction(InteractionTriggerer triggerer) {
        PendingGroupInput.set(this);
    }

    @Override
    public boolean canInteract() {
        return true;
    }

    public ControllerGroup addGroup(String name) {
        ControllerGroup group = new ControllerGroup(name);
        groups.add(group);
        return group;
    }

    public void removeGroup(ControllerGroup group) {
        group.clear();
        groups.remove(group);
    }

    public void triggerGroup(ControllerGroup group) {
        group.trigger();
    }

    public ArrayList<ControllerGroup> getGroups() {
        return groups;
    }

    @Override
    public void executeDispose() {
        super.executeDispose();
        for (int i = 0; i < groups.size(); i++) {
            groups.get(i).clear();
        }
        groups.clear();
    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
    }

    // ============================================================
    // SERIALIZA??O
    // ============================================================

    @Override
    public void load(SaveData data) {
        super.load(data);
        type = VehicleComponentType.LOGICAL_INTERNAL;
    }

    @Override
    public void resolveReferences(Map<String, VehicleBaseComponent> byId) {
        for (int i = 0; i < groups.size(); i++) {
            groups.get(i).resolveReferences(byId);
        }
    }

    public static class PendingGroupInput {
        private static VehicleControllerComponent pendingController = null;

        public static void set(VehicleControllerComponent controller) {
            pendingController = controller;
            System.out.println("Controller ativo: " + controller.id);
            System.out.println("Grupos disponíveis:");
            for (int i = 0; i < controller.groups.size(); i++) {
                System.out.println("  [" + i + "] " + controller.groups.get(i).name);
            }
            System.out.println("Chame PendingGroupInput.trigger(index) para acionar um grupo.");
        }

        public static void trigger(int index) {
            if (pendingController == null) return;
            if (index < 0 || index >= pendingController.groups.size()) return;
            pendingController.triggerGroup(pendingController.groups.get(index));
        }

        public static void clear() {
            pendingController = null;
        }

        public static boolean hasPending() {
            return pendingController != null;
        }
    }
}
