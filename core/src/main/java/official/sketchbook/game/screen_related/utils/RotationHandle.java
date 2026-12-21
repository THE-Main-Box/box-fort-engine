package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.game.serialization.editor.SubmarineEdits;
import official.sketchbook.engine.world_gen.blueprint.FixtureGeometry;

/** O pivô é a origem local da peça. O arraste usa a diferença angular no espaço da tela. */
public final class RotationHandle {
    private final Vector2 center = new Vector2(), knob = new Vector2();
    private JsonValue selected;
    private float initial, start;

    public static JsonValue data(JsonValue item) {
        if (item == null || item.parent == null || !item.isObject()) return null;
        String list = item.parent.name;
        if ("nodes".equals(list) || "part_list".equals(list) || "fixtures".equals(list)
            || "interiors".equals(list) || "images".equals(list)) return item;
        if ("component_list".equals(list)) {
            if ("vehicle_engine".equals(item.getString("__type",""))) return item;
            if (item.has("fix_data")) return item.get("fix_data");
            if (item.has("trigger_fix_data")) return item.get("trigger_fix_data");
        }
        if (item.name != null && item.name.endsWith("fix_data")) return item;
        return null;
    }

    public static float parentDegrees(JsonValue item) {
        var part = SubmarineEdits.ancestor(item,"part_list");
        return part == null || item == part ? 0 : part.getFloat("rotation",0);
    }

    public static float degrees(JsonValue item) {
        var target = data(item);
        if ("vehicle_engine".equals(target.getString("__type","")))
            return MathUtils.atan2Deg(target.getFloat("local_dir_y",0),target.getFloat("local_dir_x",1));
        return target.getFloat("rotation",0);
    }

    public static void set(JsonValue item, float degrees) {
        var target = data(item);
        if (target == null || !Float.isFinite(degrees)) return;
        if ("vehicle_engine".equals(target.getString("__type",""))) {
            if (!target.has("local_dir_x")) target.addChild("local_dir_x", new JsonValue(1.0));
            if (!target.has("local_dir_y")) target.addChild("local_dir_y", new JsonValue(0.0));
            target.get("local_dir_x").set(MathUtils.cosDeg(degrees),null);
            target.get("local_dir_y").set(MathUtils.sinDeg(degrees),null);
        } else if (target == item) put(target,degrees);
        else {
            float delta = degrees - degrees(item);
            float cx = target.getFloat("offset_x",0), cy = target.getFloat("offset_y",0);
            for (var f : item) if (f.isObject() && f.name.endsWith("fix_data")) {
                turn(f,"offset_x","offset_y",cx,cy,delta);
                put(f,f.getFloat("rotation",0)+delta);
            }
            if (item.has("local_orientation")) turn(item.get("local_orientation"),"x","y",0,0,delta);
            if (item.has("weld_points")) for (var weld : item.get("weld_points"))
                turn(weld,"x","y",official.sketchbook.PhysicsConfiguration.toMeters(cx),
                    official.sketchbook.PhysicsConfiguration.toMeters(cy),delta);
        }
    }

    private static void turn(JsonValue data, String x, String y, float cx, float cy, float degrees) {
        var point = new Vector2(data.getFloat(x)-cx,data.getFloat(y)-cy).rotateDeg(degrees).add(cx,cy);
        data.get(x).set(point.x,null);
        data.get(y).set(point.y,null);
    }

    private static void put(JsonValue target, float degrees) {
        if (!target.has("rotation")) target.addChild("rotation",new JsonValue((double)degrees));
        else target.get("rotation").set((double)degrees,null);
    }

    public void clear() { selected = null; }

    public void draw(Batch batch, Texture pixel, JsonValue item, JsonValue node, float x, float y, float angle, float scale) {
        var target = data(item);
        if (target == null || SubmarineEdits.ancestor(item,"nodes") != node) return;
        selected = item;
        float parent = parentDegrees(item);
        if (item == node) center.set(x,y);
        else {
            center.set(target.getFloat("offset_x",target.getFloat("x",0)),target.getFloat("offset_y",target.getFloat("y",0)));
            var part = SubmarineEdits.ancestor(item,"part_list");
            if (part != null && item != part)
                center.rotateDeg(parent).add(part.getFloat("offset_x",0),part.getFloat("offset_y",0));
            center.rotateRad(angle).scl(scale).add(x,y);
        }
        float degrees = angle*MathUtils.radiansToDegrees + parent + (item == node ? 0 : degrees(item));
        float arm = 36;
        if (target.getBoolean("is_sensor",false)) {
            float edge = FixtureGeometry.read(target).width()*scale/2 + 3;
            if (Math.abs(arm-edge) < 16) arm = edge+16;
        }
        knob.set(arm,0).rotateDeg(degrees).add(center);
        batch.setColor(.94f,.49f,1,1);
        batch.draw(pixel,center.x,center.y-1,0,1,arm,2,1,1,degrees,0,0,1,1,false,false);
        batch.draw(pixel,center.x-3,center.y-3,6,6);
        batch.draw(pixel,knob.x-5,knob.y-5,10,10);
        batch.setColor(.15f,.10f,.2f,1);
        batch.draw(pixel,knob.x-2,knob.y-2,4,4);
    }

    public JsonValue pivot(float x, float y) {
        if (selected == null || center.dst2(x,y)>49) return null;
        String parent = selected.parent.name;
        return "nodes".equals(parent) || "part_list".equals(parent) ? selected : null;
    }

    public JsonValue begin(float x, float y) {
        if (selected == null || knob.dst2(x,y)>64) return null;
        initial = degrees(selected);
        start = MathUtils.atan2Deg(y-center.y,x-center.x);
        return selected;
    }

    public void drag(float x, float y, boolean snap) {
        if (center.dst2(x,y)<4) return;
        float degrees = initial + MathUtils.atan2Deg(y-center.y,x-center.x) - start;
        float step = snap ? 15 : .1f;
        degrees = Math.round(degrees/step)*step;
        set(selected,Math.round((degrees%360+360)%360*10)/10f);
    }
}
