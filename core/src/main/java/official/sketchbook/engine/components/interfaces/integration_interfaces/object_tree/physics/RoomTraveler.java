package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics;

import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.world_gen.model.PlayableRoom;

/** Called between physics steps. Only the Box2D representation is world-local. */
public interface RoomTraveler extends PhysicalGameObjectII {
    RoomObjectScope getRoomScope();
    PlayableRoom getOwnerRoom();
    void transferTo(PhysicalGameObjectDataManager destination, PlayableRoom room, float x, float y, float z);
}
