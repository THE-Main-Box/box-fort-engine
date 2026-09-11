package official.sketchbook.game.components_related.interfaces.liquid;


import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.physics.PhysicsComponent;

public interface PhysicalLiquidInteractableObjectII extends LIOBase{

    PhysicsComponent getPhysicsC();
    MovementComponent getMoveC();

}
