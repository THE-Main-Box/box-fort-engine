package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;
import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.serialization.InitialStates;
import official.sketchbook.game.util.enumerators.CollisionLayers;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.*;

import java.io.IOException;
import official.sketchbook.game.serialization.SaveSlots;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;

import static official.sketchbook.game.util.path.SerializationPaths.*;

public final class ObjectFactory {
    private final ProjectObjects files;

    public ObjectFactory(ProjectObjects files) {
        this.files = files;
    }

    /** Instala uma vez. Se o usuário apagar ou editar a BP, o editor respeita a alteração. */
    public static void installBeach() throws IOException {
        var root = com.badlogic.gdx.Gdx.files.external(ROOT);
        var marker = root.child("editor/.beach-installed");
        if (marker.exists()) return;
        var target = root.child(Blueprints.BP_ROOMS).child("beach.json");
        if (!target.exists()) {
            var json = com.badlogic.gdx.Gdx.files.internal("world/beach.json").readString("UTF-8");
            var bp = SaveMapper.document(SaveDataJson.fromJson(json), RoomBlueprint.class);
            InitialStates.room(bp);
            new ProjectObjects().create(Blueprints.BP_ROOMS, "beach", bp);
        }
        marker.writeString("1", false);
    }

    public FileHandle blueprint(Class<?> model, String name) throws IOException {
        if (model == PlayerBlueprint.class) {
            var player = new PlayerBlueprint();
            player.name = name;
            player.mass = 2.5f;
            return files.create(Blueprints.BP_ENTITIES, name, player);
        }
        if (model == RoomBlueprint.class) {
            return files.create(Blueprints.BP_ROOMS, name, InitialStates.emptyRoom(name));
        }
        if (model == SubmarineBlueprint.class) {
            return files.create(Blueprints.Vehicles.BP_SUB, name, hull(name));
        }
        throw new IOException("Unsupported blueprint");
    }

    private static SubmarineBlueprint hull(String tag) {
        var submarine = new SubmarineBlueprint();
        submarine.tag = tag;
        for (var layer : NodeDrawing.Layer.values()) {
            if (layer == NodeDrawing.Layer.IMAGE) continue;
            var color = new PaletteColor();
            color.id = layer.name();
            color.name = layer.name().toLowerCase(java.util.Locale.ROOT);
            color.r = Math.round(layer.fill.r * 255);
            color.g = Math.round(layer.fill.g * 255);
            color.b = Math.round(layer.fill.b * 255);
            submarine.palette.add(color);
        }
        submarine.nodes.add(hullNode());
        return submarine;
    }

    static SubmarineNodeBlueprint hullNode() {
        var node = new SubmarineNodeBlueprint();
        node.id = "hull";
        node.exterior.add(new Vector2(-60, -30));
        node.exterior.add(new Vector2(-60, 30));
        node.exterior.add(new Vector2(60, 30));
        node.exterior.add(new Vector2(60, -30));
        node.partList.add(corridor());
        return node;
    }

    static SubmarinePartBlueprint corridor() {
        var part = new SubmarinePartBlueprint(1, "hull", 2, 0, 0, 0, 0);
        for (int y : new int[]{-25, 25}) {
            var fixture = new FixtureDataBlueprint();
            fixture.width = 120;
            fixture.height = 10;
            fixture.offsetY = y;
            fixture.friction = 1;
            fixture.categoryBit = CollisionLayers.VEHICLE.bit();
            fixture.maskBit = CollisionLayers.VEHICLE_PASSENGER.bit();
            part.fixtures.add(fixture);
        }
        return part;
    }

    public FileHandle fromBlueprint(FileHandle file, Class<?> type, int roomId) throws IOException {
        var bp = SaveMapper.document(SaveDataJson.fromJson(file.readString("UTF-8")), type);
        var target = SaveSlots.worldFile();
        if (!target.exists()) throw new IOException("Create an empty world first");
        var document = new WorldDocument(target);
        if (bp instanceof RoomBlueprint room) {
            document.add(room);
            document.save();
            return target;
        }
        document.world.room(roomId);
        if (bp instanceof PlayerBlueprint player) {
            var state = InitialStates.player(player);
            state.roomId = roomId;
            state.worldFile = target.name();
            return files.create(SaveCategories.entities(), "player", state);
        }
        if (bp instanceof SubmarineBlueprint sub) {
            var state = InitialStates.submarine(sub);
            state.roomId = roomId;
            state.worldFile = target.name();
            return files.create(SaveCategories.vehicles(), sub.tag + "_state", state);
        }
        throw new IOException("Unsupported blueprint");
    }

    public FileHandle emptyWorld() throws IOException {
        var file = files.create(getCurrentSaveFilePath(), "world", new WorldSave());
        SaveSlots.selectWorld(file);
        return file;
    }
}
