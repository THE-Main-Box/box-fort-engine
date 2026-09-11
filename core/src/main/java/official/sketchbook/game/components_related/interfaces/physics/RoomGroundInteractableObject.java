package official.sketchbook.game.components_related.interfaces.physics;


import official.sketchbook.engine.world_gen.model.PlayableRoom;

public interface RoomGroundInteractableObject extends GroundInteractableObjectII {

    PlayableRoom getOwnerRoom();

}
