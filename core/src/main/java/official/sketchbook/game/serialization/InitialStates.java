package official.sketchbook.game.serialization;

import official.sketchbook.game.world_gen.serialization.world.EdgePassage;
import com.badlogic.gdx.utils.JsonReader;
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
        applyStarterLayout(world);
        return world;
    }

    public static boolean upgradeLayout(WorldSave world) {
        return world.rooms.size() == 1 && world.active().legacyLayout && applyStarterLayout(world);
    }

    private static boolean applyStarterLayout(WorldSave world) {
        var first = world.active();
        if (!first.exits.isEmpty() || !first.spawns.isEmpty()) return false;
        for (var link : new JsonReader().parse(Gdx.files.internal("initial-passages.json"))) {
            boolean left = first.blueprintId == link.getInt("left_blueprint");
            if (!left && first.blueprintId != link.getInt("right_blueprint")) continue;
            var data = SaveDataJson.fromJson(Gdx.files.internal(link.getString(left ? "right_asset" : "left_asset")).readString("UTF-8"));
            var other = data.has("version") ? WorldSave.legacyRoom(data)
                : room(SaveMapper.document(data, RoomBlueprint.class));
            world.add(other);
            var edges = new EdgePassage(link.getInt("border_tiles"), link.getInt("trigger_tiles"), link.getInt("arrival_tiles"));
            edges.connect(left ? first : other, left ? other : first);
            world.validate();
            return true;
        }
        return false;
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
        var room = new RoomBlueprint(name, w, h, template.styles, new int[template.styles.length][h][w]);
        room.generators = template.generators;
        return room;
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
