package official.sketchbook.game.components_related.vehicle.pieces.physical;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.game.components_related.interfaces.interaction.Climbable;
import official.sketchbook.game.components_related.interfaces.interaction.InteractionTriggerer;
import official.sketchbook.game.components_related.vehicle.base.VehicleInteractableComponent;
import official.sketchbook.game.gameObject_related.player.Player;
import official.sketchbook.game.util.enumerators.VehicleComponentType;

import static official.sketchbook.PhysicsConfiguration.toMeters;

@Editable(kind = Editable.Kind.EMBEDDED, name = "Ladder")
@SaveType("vehicle_ladder")
public final class VehicleLadder extends VehicleInteractableComponent implements Climbable {
    public VehicleLadder() { type = VehicleComponentType.PHYSICAL_INTERNAL; }

    @Override public String interactionHint() { return "Escada"; }

    @Override public boolean canInteract() {
        return !isDisposed() && ownerSection != null && triggerFixData != null && triggerFixData.height > 0;
    }

    @Override public void executeInteraction(InteractionTriggerer actor) {
        if (actor instanceof Player player) player.getControllerC().climb(this);
    }

    @Override public void endpoints(Vector2 bottom, Vector2 top) {
        var body = ownerSection.getInternalBody();
        var data = triggerFixData;
        float x = toMeters(data.globalOffsetX + data.offsetX);
        float y = toMeters(data.globalOffsetY + data.offsetY);
        top.set(0,toMeters(data.height)/2).rotateDeg(data.rotation);
        bottom.set(x,y).sub(top);
        top.add(x,y);
        bottom.set(body.getWorldPoint(bottom));
        top.set(body.getWorldPoint(top));
    }

    @Override public void velocityAt(Vector2 position, Vector2 result) {
        result.set(ownerSection.getBody().getLinearVelocityFromWorldPoint(position));
    }
}
