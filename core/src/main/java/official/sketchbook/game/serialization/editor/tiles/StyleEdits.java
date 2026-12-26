package official.sketchbook.game.serialization.editor.tiles;

import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.game.serialization.editor.RoomScene;

import java.util.HashSet;
import java.util.Set;

/** Keep palette IDs, layer assignments and native cell grids in sync. */
public final class StyleEdits {
    private final RoomScene scene;
    public final JsonValue generators;
    public final TilePalette palette;

    public StyleEdits(RoomScene scene) {
        this.scene=scene;
        generators=scene.room.get("generators");
        palette=new TilePalette(generators);
    }

    private void assign(int z,int id) {
        scene.styles[z]=id;
        scene.room.get("layer_generation_styles").get("items").get(z).set((long)id,null);
    }

    public void renumber(JsonValue generator,int id) {
        int previous=generator.getInt("style");
        if (previous==id) return;
        palette.checkStyle(id);
        for (int z=0;z<scene.styles.length;z++) if (scene.styles[z]==previous) assign(z,id);
        generator.get("style").set((long)id,null);
    }

    private static Set<Integer> ids(JsonValue generator) {
        var ids=new HashSet<Integer>();
        if (generator.has("tile_id")) ids.add(generator.getInt("tile_id"));
        else for (var tile:generator.get("tiles")) ids.add(tile.getInt("id"));
        return ids;
    }

    /** Rebinding keeps compatible cells. Preview and commit use the same predicate. */
    public int bind(int z,JsonValue generator,boolean apply) {
        var valid=ids(generator);
        int count=0;
        for (var row:scene.cells[z]) for (int x=0;x<row.length;x++) {
            if (row[x]==0 || valid.contains(row[x])) continue;
            count++;
            if (apply) row[x]=0;
        }
        if (apply) assign(z,generator.getInt("style"));
        return count;
    }

    private int rewrite(JsonValue generator,int from,int to,boolean apply) {
        int count=0;
        for (int z=0;z<scene.styles.length;z++) {
            if (scene.styles[z]!=generator.getInt("style")) continue;
            for (var row:scene.cells[z]) for (int x=0;x<row.length;x++) {
                if (row[x]==0 || from!=0 && row[x]!=from) continue;
                count++;
                if (apply) row[x]=to;
            }
        }
        return count;
    }

    public int usage(JsonValue generator,int id) { return rewrite(generator,id,0,false); }

    public void renumberTile(JsonValue generator,JsonValue tile,int id) {
        String key=tile==generator ? "tile_id" : "id";
        int old=tile.getInt(key);
        if (id==old) return;
        TilePalette.checkTile(generator,id);
        rewrite(generator,old,id,true);
        tile.get(key).set((long)id,null);
    }

    public boolean shared(JsonValue generator) {
        int count=0;
        for (int style:scene.styles) if (style==generator.getInt("style") && ++count>1) return true;
        return false;
    }

    // Legacy layers may share a style. Detach only the edited layer, retaining existing cell IDs.
    public JsonValue localStructure(int layer) {
        var g=scene.generator(layer);
        if (!g.has("tiles")) throw new IllegalArgumentException("Expected a structure");
        if (!shared(g)) return g;
        var copy=palette.duplicate(g,false);
        assign(layer,copy.getInt("style"));
        return copy;
    }

    public JsonValue removeLocalTile(int layer,JsonValue tile,int replacement) {
        var source=scene.generator(layer);
        if (tile.parent!=source.get("tiles")) throw new IllegalArgumentException("Tile outside layer");
        var g=localStructure(layer);
        for (var t:g.get("tiles")) if (t.getInt("id")==tile.getInt("id")) {
            removeTile(g,t,replacement);
            return g;
        }
        throw new IllegalArgumentException("Missing tile");
    }

    public void removeTile(JsonValue generator,JsonValue tile,int replacement) {
        if (shared(generator)) throw new IllegalArgumentException("Select a single layer first");
        int old=tile.getInt("id");
        if (tile.parent!=generator.get("tiles") || replacement==old || replacement!=0 && !ids(generator).contains(replacement))
            throw new IllegalArgumentException("Choose a different tile in this style");
        rewrite(generator,old,replacement,true);
        remove(generator.get("tiles"),tile);
    }

    public void removeStyle(JsonValue generator) {
        if (shared(generator)) throw new IllegalArgumentException("Select a single layer first");
        rewrite(generator,0,0,true);
        for (int z=0;z<scene.styles.length;z++) if (scene.generator(z)==generator) assign(z,-1);
        remove(generators,generator);
    }

    private static void remove(JsonValue list,JsonValue item) {
        for (int i=0;i<list.size;i++) if (list.get(i)==item) { list.remove(i); return; }
    }
}
