package official.sketchbook.game.components_related.interfaces.physics;


import official.sketchbook.engine.components.coordinates.Transform;

public interface GroundInteractableObjectII {
    Transform getTransform();
    boolean isOnGround();
}
