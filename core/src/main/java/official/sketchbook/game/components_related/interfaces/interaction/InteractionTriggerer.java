package official.sketchbook.game.components_related.interfaces.interaction;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.game.components_related.interact.InteractTriggerComponent;

public interface InteractionTriggerer {

    InteractTriggerComponent getTriggerC();

    Vector2 getCoordinatesInMeters();
}
