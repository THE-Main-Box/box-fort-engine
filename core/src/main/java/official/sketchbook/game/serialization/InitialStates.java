package official.sketchbook.game.serialization;

import official.sketchbook.game.world_gen.serialization.world.CoastalPassage;
import com.badlogic.gdx.Gdx;
import official.sketchbook.game.world_gen.serialization.world.RoomState;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;

public final class InitialStates {
    static final String DEFAULT_ROOM = "flooded_test_room.json";
    static final int PLAYER_X = 300, PLAYER_Y = 264, SUB_X = 400, SUB_Y = 414;

    private InitialStates() {}

    public static WorldSave world(RoomBlueprint blueprint) {
        var world = new WorldSave();
        world.add(room(blueprint));
        if (world.active().blueprintId == CoastalPassage.FLOODED) {
            var beach = Gdx.files.internal("world/beach.json").readString("UTF-8");
            world.add(room(SaveMapper.document(SaveDataJson.fromJson(beach), RoomBlueprint.class)));
        }
        completeCoast(world);
        return world;
    }

    public static void upgradeCoast(WorldSave world) {
        if (world.rooms.stream().anyMatch(r -> r.legacyLayout && r.blueprintId == CoastalPassage.BEACH))
            completeCoast(world);
    }

    public static void completeCoast(WorldSave world) {
        if (world.rooms.size() == 1 && world.active().blueprintId == CoastalPassage.BEACH)
            world.add(room(null));
        CoastalPassage.connect(world);
    }

    public static RoomState room(RoomBlueprint blueprint) {
        var json = Gdx.files.internal("world/" + DEFAULT_ROOM).readString("UTF-8");
        var state = WorldSave.legacyRoom(SaveDataJson.fromJson(json));
        if (blueprint != null) state.setBlueprint(blueprint);
        state.validate();
        return state;
    }

    public static RoomBlueprint emptyRoom(String name) {
        var template = room(null);
        int w = template.grid.width(), h = template.grid.height();
        return new RoomBlueprint(name, w, h, template.styles, new int[template.styles.length][h][w]);
    }

    public static PlayerState player(PlayerBlueprint bp) {
        var state = new PlayerState();
        state.player = bp;
        state.x = PLAYER_X;
        state.y = PLAYER_Y;
        return state;
    }

    public static SubmarineState submarine(SubmarineBlueprint bp) {
        return new SubmarineState(bp, SUB_X, SUB_Y);
    }
}
