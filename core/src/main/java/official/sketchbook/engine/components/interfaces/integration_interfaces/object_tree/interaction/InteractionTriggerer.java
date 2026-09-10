package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.components.interact.InteractTriggerComponent;

public interface InteractionTriggerer {

    InteractTriggerComponent getTriggerC();

    Vector2 getCoordinatesInMeters();
}
