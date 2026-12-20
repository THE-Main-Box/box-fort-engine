package official.sketchbook.game.world_gen.serialization.world;

import official.sketchbook.engine.dataSavingSys.SerializedEnum;

@SerializedEnum(single = "room_mode")
public enum RoomMode {
    ACTIVE, SIMULATED, INACTIVE
}
