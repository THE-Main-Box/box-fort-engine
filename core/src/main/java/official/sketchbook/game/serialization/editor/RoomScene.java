package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.room.*;
import official.sketchbook.game.serialization.InitialStates;
import official.sketchbook.game.serialization.RoomObjects;
import official.sketchbook.game.world_gen.serialization.player.*;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.*;
import official.sketchbook.game.world_gen.serialization.world.*;

import java.io.IOException;
import java.util.*;

/** One editable room. External state files never become embedded placements. */
public final class RoomScene {
    static final int DEFAULT_TILE_SIZE=8;
    public final JsonValue room;
    public int[][][] cells;
    public int width, height;
    public int tile;
    public int[] styles;
    public JsonValue isolated;
    private final RoomBlueprint blueprint;
    private final Map<JsonValue, RoomObjects.Entry> linked = new LinkedHashMap<>();
    private final List<RoomObjects.Entry> removed = new ArrayList<>();
    private final Map<JsonValue, String> baseline = new IdentityHashMap<>();

    RoomScene(FileHandle file, JsonValue room, Object model, int[][][] grid) {
        this.room = room;
        blueprint = model instanceof RoomBlueprint bp ? bp : null;
        if (blueprint != null) {
            cells = grid;
            blueprint.grid = cells;
            width = blueprint.gridWidth;
            height = blueprint.gridHeight;
            styles = blueprint.layerGenerationStyles;
            tile = DEFAULT_TILE_SIZE;
            if (!room.has("generators")) {
                var template = InitialStates.room(null);
                room.addChild("generators", SaveDataJson.toTree(template.toSaveData()).remove("generators"));
            }
        } else {
            var world = (WorldSave) model;
            var state = world.room(room.getInt("id"));
            cells = state.grid.decompress();
            width = state.grid.width();
            height = state.grid.height();
            styles = state.styles;
            tile = state.tileSize;
            for (var entry : RoomObjects.list(file, world.active().id)) {
                if (!entry.in(file.name(), state.id)) continue;
                var node = new JsonReader().parse(entry.original());
                if (entry.kind() == RoomObjects.Kind.PLAYER && !node.has("player"))
                    node = SaveDataJson.toTree(SaveMapper.document(PlayerState.fromSave(SaveDataJson.fromTree(node))));
                linked.put(node,entry);
            }
        }
    }

    void index(EditorFields fields) {
        linked.forEach((node, entry) -> {
            fields.index(node, node.has("player") ? PlayerState.class : SubmarineState.class);
            baseline.computeIfAbsent(node, n -> n.toJson(JsonWriter.OutputType.json));
        });
    }

    public List<JsonValue> objects() {
        var result = new ArrayList<>(linked.keySet());
        for (String list : List.of("placements","exits","spawn_points"))
            for (var node : room.get(list)) result.add(node);
        return result;
    }

    public void remove(JsonValue item) {
        var entry = linked.remove(item);
        if (entry != null) {
            baseline.remove(item);
            removed.add(entry);
            return;
        }
        var list = item.parent;
        if (list == null || list.parent != room || !list.isArray()) return;
        for (int i=0; i<list.size; i++) {
            if (list.get(i)==item) {
                list.remove(i);
                return;
            }
        }
    }

    public JsonValue add(FileHandle file, float x, float y) {
        var bp = SaveDataJson.fromJson(file.readString("UTF-8"));
        JsonValue item;
        if (SaveMapper.key(PlayerBlueprint.class).equals(bp.getTypeKey())) {
            var state = InitialStates.player(SaveMapper.document(bp,PlayerBlueprint.class));
            state.x = x;
            state.y = y;
            item = SaveDataJson.toTree(SaveMapper.document(state));
        } else {
            var sub = SaveMapper.document(bp,SubmarineBlueprint.class);
            item = SaveDataJson.toTree(SaveMapper.document(new SubmarineState(sub,x,y)));
        }
        room.get("placements").addChild(item);
        return item;
    }

    public int addLayer(JsonValue generator) {
        return addLayer(generator,true);
    }

    public void checkLayerCapacity() {
        if ((long)width*height > 16_777_216/(cells.length+1))
            throw new IllegalArgumentException("Room cell limit exceeded");
    }

    public int addLayer(JsonValue generator,boolean independent) {
        checkLayerCapacity();
        if (independent)
            generator=new official.sketchbook.game.serialization.editor.tiles.TilePalette(room.get("generators")).duplicate(generator,true);
        int index=cells.length;
        cells=Arrays.copyOf(cells,index+1);
        cells[index]=new int[height][width];
        styles=Arrays.copyOf(styles,index+1);
        styles[index]=generator.getInt("style");
        room.get("layer_generation_styles").get("items").addChild(new JsonValue(styles[index]));
        if (blueprint!=null) {
            blueprint.grid=cells;
            blueprint.layerGenerationStyles=styles;
        }
        return index;
    }

    public void removeLayer(int index) {
        if (cells.length<=1 || index<0 || index>=cells.length)
            throw new IllegalArgumentException("Keep at least one layer");
        int remaining=cells.length-index-1;
        System.arraycopy(cells,index+1,cells,index,remaining);
        System.arraycopy(styles,index+1,styles,index,remaining);
        cells=Arrays.copyOf(cells,cells.length-1);
        styles=Arrays.copyOf(styles,styles.length-1);
        room.get("layer_generation_styles").get("items").remove(index);
        if (blueprint!=null) {
            blueprint.grid=cells;
            blueprint.layerGenerationStyles=styles;
        }
    }

    public JsonValue generator(int layer) {
        for (var g : room.get("generators")) if (g.getInt("style") == styles[layer]) return g;
        return null;
    }

    /** Preserve the lower-left origin and each layer's horizontal resolution. */
    public void resize() {
        int w = room.getInt("grid_width"), h = room.getInt("grid_height");
        if (w <= 0 || h <= 0 || (long)w*h > 16_777_216/cells.length)
            throw new IllegalArgumentException("Invalid room size");
        int[][][] resized = new int[cells.length][][];
        for (int z=0; z<cells.length; z++) {
            int ratio=width/cells[z][0].length;
            if (ratio==0 || w%ratio!=0) throw new IllegalArgumentException("Width must be divisible by "+ratio);
            resized[z]=new int[h][w/ratio];
            for (int y=0;y<Math.min(h,height);y++)
                System.arraycopy(cells[z][y],0,resized[z][y],0,Math.min(w/ratio,cells[z][y].length));
        }
        System.arraycopy(resized,0,cells,0,cells.length);
        width=w;
        height=h;
    }

    void pack() {
        var packed = blueprint == null ? GridChunks.compress(cells).toSaveData() : blueprint.packedGrid();
        room.remove("grid");
        room.addChild("grid",SaveDataJson.toTree(packed));
    }

    void write(FileHandle file, String text) throws IOException {
        var changes = new LinkedHashMap<JsonValue,String>();
        for (var node : linked.keySet()) {
            if (baseline.get(node).equals(node.toJson(JsonWriter.OutputType.json))) continue;
            var entry = linked.get(node);
            if (!entry.original().equals(entry.file().readString("UTF-8"))) throw new IOException("Object changed on disk");
            var data = SaveDataJson.fromTree(node);
            if (node.has("submarine") && !(node.getFloat("scale",1)>0)) throw new IOException("Invalid submarine scale");
            if (node.has("player")) PlayerState.fromSave(data);
            else SubmarineEdits.validateConnections(SaveMapper.document(data,SubmarineState.class).submarine);
            changes.put(node,node.prettyPrint(JsonWriter.OutputType.json,120));
        }
        var trash = new ProjectObjects();
        var deleted = new ArrayList<ProjectObjects.Deleted>();
        var written = new ArrayList<RoomObjects.Entry>();
        try {
            for (var change : changes.entrySet()) {
                var entry = linked.get(change.getKey());
                EditorDocument.write(entry.file(),change.getValue());
                written.add(entry);
            }
            for (var entry : removed) {
                if (!entry.original().equals(entry.file().readString("UTF-8")))
                    throw new IOException("Object changed on disk: " + entry.file().name());
                deleted.add(trash.delete(entry.file(),entry.kind()==RoomObjects.Kind.PLAYER
                    ? PlayerState.class : SubmarineState.class));
            }
            EditorDocument.write(file,text);
            removed.clear();
        } catch (IOException | RuntimeException ex) {
            for (var item : deleted) {
                try { trash.restore(item); } catch (IOException error) { ex.addSuppressed(error); }
            }
            for (var entry : written) {
                try { EditorDocument.write(entry.file(),entry.original()); }
                catch (IOException error) { ex.addSuppressed(error); }
            }
            throw ex;
        }
        changes.forEach((node,json) -> {
            var old = linked.get(node);
            linked.put(node,new RoomObjects.Entry(old.file(),json,old.world(),old.roomId(),old.kind(),old.scope(),old.implicit()));
            baseline.put(node,node.toJson(JsonWriter.OutputType.json));
        });
    }
}
