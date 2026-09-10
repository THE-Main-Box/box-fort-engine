package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics;

import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.engine.components.movement.JumpComponent;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.physics.PhysicsComponent;

public interface JumpCapableObjectII {

    default void jump(boolean cancelJump){
        getJumpC().jump(cancelJump);
    }

    boolean canJump();
    boolean isOnGround();

    Body getBody();
    PhysicsComponent getPhysicsC();
    MovementComponent getMoveC();
    JumpComponent getJumpC();
}
