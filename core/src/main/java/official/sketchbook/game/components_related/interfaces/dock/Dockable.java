package official.sketchbook.game.components_related.interfaces.dock;

import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.PhysicalObjectII;
import official.sketchbook.engine.components.interfaces.update.UpdatableObject;
import official.sketchbook.game.components_related.vehicle.docking.DockManagerComponent;

public interface Dockable extends UpdatableObject, PhysicalObjectII {
    DockManagerComponent getDockingManagerC();
}
