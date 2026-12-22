package official.sketchbook.game.components_related.vehicle.pieces.logical;

import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.game.components_related.interact.WiringTriggererManagementComponent;
import official.sketchbook.game.components_related.interfaces.interaction.*;
import official.sketchbook.game.components_related.vehicle.base.VehicleInteractableComponent;
import official.sketchbook.game.util.enumerators.VehicleComponentType;

@Editable(kind = Editable.Kind.EMBEDDED, name = "Button")
@SaveType("vehicle_button")
public final class VehicleButton extends VehicleInteractableComponent implements WiringTriggerer {
    public VehicleButton() { type = VehicleComponentType.LOGICAL_INTERNAL; }

    @Override public String interactionHint() { return "Botão"; }

    @Override public boolean canInteract() { return true; }
    @Override public void executeInteraction(InteractionTriggerer triggerer) { shootInteractionBySelf(); }
    @Override public WiringTriggererManagementComponent getTriggerManager() {
        return ((WiringTriggerManagerII) ownerSection).getWiringTriggerManagerC();
    }
}
