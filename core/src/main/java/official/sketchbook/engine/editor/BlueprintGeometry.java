package official.sketchbook.engine.editor;

import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;

import java.util.ArrayList;
import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import java.util.function.BiFunction;

final class BlueprintGeometry {
    final ArrayList<NodeDrawing> drawings = new ArrayList<>();
    final JsonValue nodes;
    final boolean terrain;
    private final JsonValue root;
    private java.util.List<PaletteColor> palette = java.util.List.of();
    final BiFunction<String,Integer,JsonValue> factory;
    JsonValue node, part;
    int index;
    boolean isolated;
    NodeDrawing.Layer layer;

    BlueprintGeometry(JsonValue root, BiFunction<String,Integer,JsonValue> factory) {
        this.factory = factory;
        this.root = root;
        terrain="terrain".equals(root.getString("__type",""));
        if (root.has("hex_hull") && !root.has("nodes")) {
            var template = factory.apply("root", 1);
            root.addChild("nodes", template.remove("nodes"));
            root.addChild("tag",template.remove("tag"));
            root.addChild("__type",template.remove("__type"));
        }
        nodes = root.get("nodes");
        if (nodes == null || !nodes.isArray()) return;
        for (var item : nodes) {
            var drawing = new NodeDrawing();
            drawing.build(item);
            drawings.add(drawing);
        }
        if (nodes.size > 0) {
            activate(0);
            if (root.has("hex_hull") && !node.has("exterior")) {
                var h = root.get("hex_hull");
                importLegacyOutline(h.getFloat("x")-x(node),h.getFloat("y")-y(node),
                    h.getFloat("width"),h.getFloat("height"),h.getFloat("tip"));
            }
        }
        if (terrain) return;
        var colors = list(root,"palette");
        if (colors.size==0) for (var layer:NodeDrawing.Layer.values()) {
            if (layer==NodeDrawing.Layer.IMAGE) continue;
            var entry = new JsonValue(JsonValue.ValueType.object);
            entry.addChild("id",new JsonValue(layer.name()));
            entry.addChild("name",new JsonValue(layer.name().toLowerCase(java.util.Locale.ROOT)));
            entry.addChild("r",new JsonValue(Math.round(layer.fill.r*255)));
            entry.addChild("g",new JsonValue(Math.round(layer.fill.g*255)));
            entry.addChild("b",new JsonValue(Math.round(layer.fill.b*255)));
            colors.addChild(entry);
        }
        updatePalette();
    }

    void updatePalette() {
        palette = new ArrayList<>();
        for (var color : root.get("palette")) {
            var entry = new PaletteColor();
            entry.load(SaveDataJson.fromTree(color));
            palette.add(entry);
        }
        for (var drawing:drawings) drawing.applyPalette(palette);
    }

    void activate(int i) {
        index = i;
        node = nodes.get(i);
        part = terrain ? null : node.get("part_list").get(0);
    }

    void addNode() {
        nodes.addChild(factory.apply("node",nodes.size));
        drawings.add(new NodeDrawing());
        activate(nodes.size-1);
        rebuild();
    }

    void addPart() {
        int id = 1;
        for (var p : node.get("part_list")) id = Math.max(id, p.getInt("id")+1);
        part = factory.apply("part",id);
        node.get("part_list").addChild(part);
        rebuild();
    }

    void rebuild() {
        drawings.get(index).build(node);
        drawings.get(index).applyPalette(palette);
    }

    static float x(JsonValue v) { return v.getFloat("offset_x",0); }
    static float y(JsonValue v) { return v.getFloat("offset_y",0); }

    static void put(JsonValue value, String key, float number) {
        if (value.has(key)) value.get(key).set((double)number,null);
        else value.addChild(key,new JsonValue((double)number));
    }

    static JsonValue point(float x, float y) {
        var v = new JsonValue(JsonValue.ValueType.object);
        put(v,"x",x);
        put(v,"y",y);
        return v;
    }

    static JsonValue list(JsonValue parent, String key) {
        if (!parent.has(key)) parent.addChild(key,new JsonValue(JsonValue.ValueType.array));
        return parent.get(key);
    }

    JsonValue rectangle(boolean room, float x, float y, float width, float height) {
        float localX = x - x(part), localY = y - y(part);
        var item = room ? point(localX,localY) : factory.apply("wall",0);
        if (!room) {
            put(item,"offset_x",localX);
            put(item,"offset_y",localY);
        }
        put(item,"width",width);
        put(item,"height",height);
        list(part,room ? "interiors" : "fixtures").addChild(item);
        rebuild();
        return item;
    }

    // Substitui a parede pela porta. Manter ambas bloquearia a passagem mesmo com a porta aberta.
    JsonValue doorAt(float px,float py) {
        for (var p : node.get("part_list")) {
            var fixtures=p.get("fixtures");
            for (int i=0;i<fixtures.size;i++) {
                var wall=fixtures.get(i);
                if (wall.getBoolean("is_circle",false) || wall.getBoolean("is_sensor",false)) continue;
                float w=wall.getFloat("width"), h=wall.getFloat("height");
                float cx=x(p)+x(wall), cy=y(p)+y(wall);
                if (h<=w || Math.abs(px-cx)>w/2+2 || Math.abs(py-cy)>h/2) continue;
                if (fixtures.size==1) return null;
                var door=factory.apply("door",0);
                var solid=door.get("fix_data");
                var trigger=door.get("trigger_fix_data");
                for (var f:new JsonValue[]{solid,trigger}) {
                    put(f,"offset_x",cx);
                    put(f,"offset_y",cy);
                    put(f,"height",h);
                }
                put(solid,"width",w);
                put(trigger,"width",w+32);
                fixtures.remove(i);
                list(node,"component_list").addChild(door);
                part=p;
                rebuild();
                return door;
            }
        }
        return null;
    }

    private void importLegacyOutline(float x,float y,float w,float h,float tip) {
        var poly = new JsonValue(JsonValue.ValueType.array);
        float l=x-w/2, r=x+w/2;
        poly.addChild(point(l,y));
        poly.addChild(point(l+tip,y-h/2));
        poly.addChild(point(r-tip,y-h/2));
        poly.addChild(point(r,y));
        poly.addChild(point(r-tip,y+h/2));
        poly.addChild(point(l+tip,y+h/2));
        node.remove("exterior");
        node.addChild("exterior",poly);
        rebuild();
    }

    static boolean valid(JsonValue poly) {
        if (poly == null || poly.size == 0) return true;
        if (poly.size < 3) return false;
        float[] p = NodeDrawing.vertices(poly);
        if (Math.abs(GeometryUtils.polygonArea(p,0,p.length)) < 1) return false;
        for (int i=0; i<p.length; i+=2) {
            int next=(i+2)%p.length;
            if (p[i]==p[next] && p[i+1]==p[next+1]) return false;
            for (int j=i+4;j<p.length;j+=2) {
                int end=(j+2)%p.length;
                if (end!=i && Intersector.intersectSegments(p[i],p[i+1],p[next],p[next+1],
                    p[j],p[j+1],p[end],p[end+1],null)) return false;
            }
        }
        return true;
    }
}
