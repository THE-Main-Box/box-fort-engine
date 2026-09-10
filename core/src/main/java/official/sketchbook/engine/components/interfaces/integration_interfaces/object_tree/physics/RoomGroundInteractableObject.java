package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics;


import official.sketchbook.engine.world_gen.model.PlayableRoom;

public interface RoomGroundInteractableObject extends GroundInteractableObjectII {

    PlayableRoom getOwnerRoom();

}
