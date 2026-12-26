package official.sketchbook.game.serialization.editor.tiles;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.world_gen.serialization.world.GenerationStyle;

import java.util.HashSet;

/** Existing IDs are scoped to a generator. New IDs are unique across the room for clarity. */
public final class TilePalette {
    private final JsonValue generators;

    public TilePalette(JsonValue generators) { this.generators=generators; }

    public int nextId() {
        var used=new HashSet<Integer>();
        for (var generator:generators) {
            if (generator.has("tiles")) for (var t:generator.get("tiles")) used.add(t.getInt("id"));
            else used.add(generator.getInt("tile_id",0));
        }
        int id=1;
        while (used.contains(id)) id++;
        return id;
    }

    public JsonValue addTile(JsonValue generator) {
        return addTile(generator,nextId());
    }

    public JsonValue addTile(JsonValue generator,int id) {
        checkTile(generator,id);
        var tiles=generator.get("tiles");
        JsonValue tile;
        if (tiles.size==0) {
            var defaults=new GenerationStyle.Tile();
            defaults.objectType="ENVIRONMENT";
            defaults.category.add("ENVIRONMENT");
            defaults.mask.addAll(java.util.List.of("ENTITIES","PROJECTILES","SENSOR","VEHICLE"));
            tile=SaveDataJson.toTree(defaults.toSaveData());
        } else tile=copy(tiles.child);
        tile.get("id").set((long)id,null);
        var color=new Color().fromHsv((id*137.508f)%360,.57f,.88f);
        tile.get("red").set((long)Math.round(color.r*255),null);
        tile.get("green").set((long)Math.round(color.g*255),null);
        tile.get("blue").set((long)Math.round(color.b*255),null);
        tiles.addChild(tile);
        return tile;
    }

    public static void checkTile(JsonValue generator,int id) {
        if (id<=0) throw new IllegalArgumentException("Tile ID must be positive");
        if (generator.has("tiles")) for (var tile:generator.get("tiles"))
            if (tile.getInt("id")==id) throw new IllegalArgumentException("Tile ID already used in this style");
    }

    public int nextStyle() {
        var used=new HashSet<Integer>();
        for (var g:generators) used.add(g.getInt("style"));
        int id=0;
        while (used.contains(id)) id++;
        return id;
    }

    public void checkStyle(int id) {
        if (id<0) throw new IllegalArgumentException("Style ID must be non-negative");
        for (var g:generators) if (g.getInt("style")==id)
            throw new IllegalArgumentException("Style ID already used");
    }

    private int nextLiquid() {
        int id=1;
        for (var g:generators) if (g.has("tile_id")) id=Math.max(id,g.getInt("id")+1);
        return id;
    }

    public JsonValue create(boolean liquid,int style,int tileId) {
        checkStyle(style);
        if (tileId<=0) throw new IllegalArgumentException("Tile ID must be positive");
        GenerationStyle model;
        if (liquid) {
            var water=new GenerationStyle.Liquid();
            water.id=nextLiquid();
            water.tileId=tileId;
            water.name="Liquid "+water.id;
            water.density=8;
            water.drag=3;
            water.dynamicSurface=true;
            model=water;
        } else model=new GenerationStyle.Structure();
        model.style=style;
        var result=SaveDataJson.toTree(official.sketchbook.engine.dataSavingSys.SaveMapper.document(model));
        if (!liquid) addTile(result,tileId);
        generators.addChild(result);
        return result;
    }

    public JsonValue duplicate(JsonValue source, boolean freshTiles) {
        if (source.has("tile_id")) return duplicateLiquid(source);
        var next=copy(source);
        next.get("style").set((long)nextStyle(),null);
        generators.addChild(next);
        if (freshTiles) for (var tile:next.get("tiles")) tile.get("id").set((long)nextId(),null);
        return next;
    }

    public JsonValue duplicateLiquid(JsonValue source) {
        var next=copy(source);
        int style=nextStyle(),liquidId=nextLiquid();
        next.get("style").set((long)style,null);
        next.get("id").set((long)liquidId,null);
        next.get("tile_id").set((long)nextId(),null);
        next.get("name").set(source.getString("name")+" "+liquidId);
        generators.addChild(next);
        return next;
    }

    private static JsonValue copy(JsonValue value) {
        return new JsonReader().parse(value.toJson(JsonWriter.OutputType.json));
    }
}
