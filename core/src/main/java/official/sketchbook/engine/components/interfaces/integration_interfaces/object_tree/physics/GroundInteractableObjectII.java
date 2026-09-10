package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics;


import official.sketchbook.engine.components.coordinates.Transform;

public interface GroundInteractableObjectII {
    Transform getTransform();
    boolean isOnGround();
}
