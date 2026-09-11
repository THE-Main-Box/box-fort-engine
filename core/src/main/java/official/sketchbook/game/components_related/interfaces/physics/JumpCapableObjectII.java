package official.sketchbook.game.components_related.interfaces.physics;

import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.game.components_related.movement.JumpComponent;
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
