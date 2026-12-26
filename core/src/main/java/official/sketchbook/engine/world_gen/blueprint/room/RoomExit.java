package official.sketchbook.engine.world_gen.blueprint.room;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

/** Non-solid rectangular trigger, measured from its bottom-left corner in room pixels. */
public final class RoomExit implements EmbeddedSaveData {
    @SaveField(identifier = true) public String id = "exit";
    @SaveField public float x, y, width = 24, height = 48;
    @SaveField("target_room") public int targetRoom;
    @SaveField("target_spawn") public String targetSpawn = "spawn";
    @SaveField("requires_interaction") public boolean interact;
    @SaveField("match_height") public boolean matchHeight;

    public boolean contains(float px, float py) {
        return px >= x && py >= y && px <= x + width && py <= y + height;
    }
}
