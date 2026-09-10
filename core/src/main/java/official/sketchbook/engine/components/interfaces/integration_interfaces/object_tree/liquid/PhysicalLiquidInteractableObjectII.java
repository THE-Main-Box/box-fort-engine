package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.liquid;


import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.physics.PhysicsComponent;

public interface PhysicalLiquidInteractableObjectII extends LIOBase{

    PhysicsComponent getPhysicsC();
    MovementComponent getMoveC();

}
