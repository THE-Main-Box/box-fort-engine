package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.files.FileHandle;
import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;

import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.game.util.helper.body.HullFixtures;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** Edita a árvore original, preservando campos que não pertencem ao modelo. */
public final class EditorDocument {
    private final FileHandle file;
    private final Class<?> model;
    private final java.util.Map<JsonValue,WallDoor.Pose> partPoses = new java.util.IdentityHashMap<>();
    private final EditorFields fields = new EditorFields();
    private String original;
    public final JsonValue root;
    public int[][][] roomGrid;

    public EditorDocument(FileHandle file, Class<?> model) {
        this.file = file;
        this.model = model;
        original = file.readString("UTF-8");
        var tree = new JsonReader().parse(original);
        if (model == WorldSave.class) {
            var world = (WorldSave) decode(tree);
            if (official.sketchbook.game.serialization.InitialStates.upgradeLayout(world)) {
                var rooms = SaveDataJson.toTree(SaveMapper.document(world)).get("rooms");
                if (!tree.has("rooms")) tree = SaveDataJson.toTree(SaveMapper.document(world));
                else {
                    var source = tree.get("rooms").child;
                    source.addChild("exits", rooms.child.remove("exits"));
                    source.addChild("spawn_points", rooms.child.remove("spawn_points"));
                    tree.get("rooms").addChild(rooms.remove(1));
                }
            }
        }
        root = tree;
        indexChanges();
        var loaded = decode(root);
        roomGrid = loaded instanceof RoomBlueprint bp ? bp.grid : null;
    }

    public RoomScene scene;

    public void openRoom(JsonValue node) {
        if (model != RoomBlueprint.class && !(model == WorldSave.class && node != root)) return;
        scene = new RoomScene(file, node, decode(root), roomGrid);
        indexChanges();
    }

    public JsonValue submarine() {
        if (scene != null) return scene.isolated;
        if (model == SubmarineBlueprint.class) return root;
        return model == SubmarineState.class ? root.get("submarine") : null;
    }

    public void indexChanges() {
        fields.index(root,model);
        if (scene != null) scene.index(fields);
        var sub = submarine();
        if (sub == null || !sub.has("nodes")) return;
        for (var node : sub.get("nodes")) if (node.has("part_list"))
            for (var part : node.get("part_list")) updatePose(part);
    }

    private void updatePose(JsonValue part) {
        var previous = partPoses.put(part,WallDoor.Pose.of(part));
        if (previous != null) previous.follow(part);
    }

    public Editable editable(JsonValue node) {
        var type = fields.model(node);
        return type == null ? null : type.getAnnotation(Editable.class);
    }

    public boolean utilityItem(JsonValue node) {
        return fields.model(node) == ItemBlueprint.class && "utility".equals(node.parent.parent.name);
    }

    public boolean selectUtility(JsonValue item) {
        if (!utilityItem(item) || "STORED".equals(item.getString("item_behavior"))) return false;
        for (var other : item.parent) {
            other.get("selected").set(other == item);
            if (other != item) other.get("active").set(false);
        }
        return true;
    }

    public EnumCatalog.Field enumField(EnumCatalog catalog, JsonValue node) {
        return catalog.field(node, fields.model(node.parent));
    }

    public EditorCollection collection(JsonValue list) { return fields.collections.get(list); }

    public String identifier(JsonValue node) { return fields.identifier(node); }

    public String missingIdentifier(JsonValue node) { return fields.missingName(node); }

    public java.util.Map<String, String> identifierMetadata() {
        return java.util.Map.copyOf(fields.metadata);
    }

    public void prepareLiquid(JsonValue node) { fields.prepareLiquid(node); }

    public String display(JsonValue node) { return fields.display(node); }

    public boolean isBoolean(JsonValue node) { return fields.isBoolean(node); }

    public void edit(JsonValue node, String text) {
        fields.edit(node,text);
        if (partPoses.containsKey(node.parent)) updatePose(node.parent);
    }

    private Object decode(JsonValue value) {
        var data = SaveDataJson.fromTree(value);
        if (model == PlayerState.class) return PlayerState.fromSave(data);
        return SaveMapper.document(data, model);
    }

    public void save() throws IOException {
        if (!original.equals(file.readString("UTF-8"))) throw new IOException("File changed on disk");
        if (scene != null) {
            scene.pack();
            if (model==RoomBlueprint.class) roomGrid=scene.cells;
        }
        var loaded = decode(root);
        if (loaded instanceof SubmarineState state) loaded = state.submarine;
        if (loaded instanceof SubmarineBlueprint sub) {
            if (sub.nodes.isEmpty()) throw new IOException("Add a node before saving");
            SubmarineEdits.validateConnections(sub);
            for (var node : sub.nodes) {
                if (!node.exterior.isEmpty()) HullFixtures.polygons(node.exterior);
            }
        }
        if (loaded instanceof WorldSave world) world.validate();
        if (loaded instanceof RoomBlueprint room && room.generators != null) {
            var state=new official.sketchbook.game.world_gen.serialization.world.RoomState();
            state.tileSize=scene==null ? RoomScene.DEFAULT_TILE_SIZE : scene.tile;
            state.setBlueprint(room);
            state.validate();
        }
        var output = root;
        if (loaded instanceof RoomBlueprint bp && roomGrid != null && root.get("grid").has("items")) {
            var packed = bp.packedGrid();
            output = new JsonReader().parse(root.toJson(JsonWriter.OutputType.json));
            var grid = output.get("grid");
            grid.remove("items");
            grid.addChild("packed_layers", SaveDataJson.toTree(packed).remove("packed_layers"));
        }
        String json = output.prettyPrint(JsonWriter.OutputType.json, 120);
        var verified = decode(new JsonReader().parse(json));
        if (verified instanceof RoomBlueprint bp && !Arrays.deepEquals(roomGrid, bp.grid)) {
            throw new IOException("Grid mismatch");
        }
        if (scene == null || model == RoomBlueprint.class) write(file, json);
        else scene.write(file,json);
        original = json;
    }

    static void write(FileHandle file, String text) throws IOException {
        var path = file.file().toPath();
        Files.createDirectories(path.getParent());
        var temp = Files.createTempFile(path.getParent(), ".editor-", ".tmp");
        try {
            Files.writeString(temp, text);
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
