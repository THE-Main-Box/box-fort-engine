package official.sketchbook.game.dataManager_related;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.world_gen.blueprint.room.RoomExit;
import official.sketchbook.game.components_related.interfaces.interaction.InteractableObjectII;
import official.sketchbook.game.components_related.interfaces.interaction.InteractionTriggerer;
import official.sketchbook.game.gameObject_related.player.Player;

import static official.sketchbook.PhysicsConfiguration.*;

/** Logical area sensor. Interaction only queues a request, never edits a locked world. */
final class RoomPassage implements InteractableObjectII {
    private final Vector2 center = new Vector2();
    private Player owner;
    private RoomExit nearby;
    private boolean requested, arriving;

    void clear() {
        if (owner != null && nearby != null && nearby.interact)
            owner.getTriggerC().removeInteractable(this);
        owner = null;
        nearby = null;
        requested = false;
        arriving = false;
    }

    void arrived() { arriving = true; }

    RoomExit poll(Player player, java.util.List<RoomExit> exits) {
        var pos = player.getBody().getPosition();
        RoomExit found = null;
        for (var exit : exits) {
            if (exit.contains(toPixels(pos.x), toPixels(pos.y))) {
                found = exit;
                break;
            }
        }
        if (arriving && found != null) return null;
        arriving = false;
        if (nearby != found || owner != player) {
            clear();
            owner = player;
            nearby = found;
            if (found != null && found.interact) {
                center.set(toMeters(found.x + found.width/2), toMeters(found.y + found.height/2));
                player.getTriggerC().addInteractable(this);
            }
        }
        if (found == null || (found.interact && !requested)) return null;
        requested = false;
        return found;
    }

    @Override public boolean canInteract() { return nearby != null && nearby.interact; }
    @Override public String interactionHint() { return "Entrar / " + nearby.id; }
    @Override public void executeInteraction(InteractionTriggerer actor) { requested = actor == owner; }
    @Override public FixtureData getTriggerFixData() { return null; }
    @Override public Vector2 getCoordinatesInMeters() { return center; }
}
