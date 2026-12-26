package official.sketchbook.game.world_gen.serialization.world;

import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;

/** Placement coordinates are local to the containing room, including inside reusable blueprints. */
public final class RoomPlacement {
    private RoomPlacement() {}

    public static void validate(RoomState room, SaveData data) {
        if (data.has("player")) {
            var player = PlayerState.fromSave(data);
            check(room,player.spawnPoint,player.x,player.y,player.player.scale);
        } else {
            var sub = SaveMapper.document(data,SubmarineState.class);
            if (sub.submarine.nodes.isEmpty()) throw new IllegalArgumentException("A submarine needs a node");
            check(room,sub.spawnPoint,sub.spawnX,sub.spawnY,sub.scale);
        }
    }

    private static void check(RoomState room,String spawn,float x,float y,float scale) {
        if (!spawn.isBlank()) room.spawn(spawn);
        if (!Float.isFinite(x) || !Float.isFinite(y) || !(scale>0 && Float.isFinite(scale)))
            throw new IllegalArgumentException("Invalid placement coordinates or scale");
    }
}
