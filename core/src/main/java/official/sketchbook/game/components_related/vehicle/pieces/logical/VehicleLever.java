package official.sketchbook.game.components_related.vehicle.pieces.logical;

import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.game.components_related.interact.WiringTriggererManagementComponent;
import official.sketchbook.game.components_related.interfaces.interaction.*;
import official.sketchbook.game.components_related.vehicle.base.VehicleInteractableComponent;
import official.sketchbook.game.util.enumerators.VehicleComponentType;

@Editable(kind = Editable.Kind.EMBEDDED, name = "Lever")
@SaveType("vehicle_lever")
public final class VehicleLever extends VehicleInteractableComponent implements WiringTriggerer {
    @SaveField(value = "active", required = false)
    private boolean active;

    public boolean isActive() { return active; }
    @Override public ControlSignal signal() { return active ? ControlSignal.ON : ControlSignal.OFF; }

    public VehicleLever() { type = VehicleComponentType.LOGICAL_INTERNAL; }

    @Override public String interactionHint() { return active ? "Desligar alavanca" : "Ligar alavanca"; }

    @Override public boolean canInteract() { return true; }
    @Override public void executeInteraction(InteractionTriggerer triggerer) {
        active = !active;
        shootInteractionBySelf();
    }
    @Override public WiringTriggererManagementComponent getTriggerManager() {
        return ((WiringTriggerManagerII) ownerSection).getWiringTriggerManagerC();
    }
}
