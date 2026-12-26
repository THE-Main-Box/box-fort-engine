package official.sketchbook.engine.obj_tree;


import official.sketchbook.engine.data_management.BaseGameObjectDataManager;
import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.world_gen.model.PlayableRoom;

public abstract class BaseRoomGameObject extends GameObject {


    protected PlayableRoom ownerRoom;
    public final RoomObjectScope roomScope;

    public BaseRoomGameObject(
        BaseGameObjectDataManager worldDataManager,
        PlayableRoom ownerRoom,
        RoomObjectScope roomScope
    ) {
        super(worldDataManager);

        this.roomScope = roomScope;

        setOwnerRoom(ownerRoom);
    }

    @Override
    protected void onObjectDestruction() {
        if(ownerRoom != null){
            ownerRoom.removeRoomObject(this);
        }

    }

    public void onRoomSwitch(PlayableRoom newRoom){
        setOwnerRoom(newRoom);
    }

    public RoomObjectScope getRoomScope() { return roomScope; }

    public PlayableRoom getOwnerRoom() {
        return ownerRoom;
    }

    public void setOwnerRoom(PlayableRoom ownerRoom) {
        if (this.ownerRoom == ownerRoom) return;
        if (this.ownerRoom != null) this.ownerRoom.removeRoomObject(this);
        this.ownerRoom = ownerRoom;
        if(ownerRoom != null){
            this.ownerRoom.addNewRoomGameObject(this);
        }
    }

}
