package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics;


import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.movement.MovementComponent;

public interface MovableObjectII {
    Transform getTransform();
    MovementComponent getMoveC();
}
