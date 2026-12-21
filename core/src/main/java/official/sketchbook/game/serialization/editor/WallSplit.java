package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.math.MathUtils;

/** Rascunho separado do documento até a confirmação do corte. */
public final class WallSplit {
    public static boolean supports(JsonValue wall) {
        return wall != null && wall.parent != null && "fixtures".equals(wall.parent.name)
            && !wall.getBoolean("is_sensor",false) && !wall.getBoolean("is_circle",false)
            && wall.getFloat("width",0)>0 && wall.getFloat("height",0)>0
            && Math.max(wall.getFloat("width"),wall.getFloat("height")) >= 2;
    }

    public final JsonValue node, preview, first, second;
    private final JsonValue wall, part;
    private final float length;
    private final Vector2 axis;
    private final String dimension;
    private float center, gap;
    private boolean dirty;
    private String hint;

    public WallSplit(JsonValue wall) {
        this.wall = wall;
        part = wall.parent.parent;
        node = part.parent.parent;
        preview = copy(node);
        first = preview.get("part_list").get(index(part)).get("fixtures").get(index(wall));
        second = copy(wall);
        first.parent.addChild(second);
        boolean horizontal = wall.getFloat("width") >= wall.getFloat("height");
        dimension = horizontal ? "width" : "height";
        length = wall.getFloat(dimension);
        axis = new Vector2(1,0).rotateDeg(wall.getFloat("rotation",0) + (horizontal ? 0 : 90));
        adjust(0, Math.min(8,length-2));
    }

    private static int index(JsonValue value) {
        int i = 0;
        while ((value=value.prev) != null) i++;
        return i;
    }

    private static JsonValue copy(JsonValue value) {
        return new JsonReader().parse(value.toJson(JsonWriter.OutputType.json));
    }

    public void point(Vector2 local, int grid) {
        float pos = local.sub(part.getFloat("offset_x",0),part.getFloat("offset_y",0))
            .rotateDeg(-part.getFloat("rotation",0))
            .sub(wall.getFloat("offset_x",0),wall.getFloat("offset_y",0)).dot(axis);
        adjust((grid > 0 ? Math.round(pos/grid)*grid : pos)-center,0);
    }

    public void adjust(float shift, float change) {
        gap = MathUtils.clamp(gap+change,0,length-2);
        float limit = (length-gap)/2-1;
        center = MathUtils.clamp(center+shift,-limit,limit);
        segment(first,-length/2,center-gap/2);
        segment(second,center+gap/2,length/2);
        hint = String.format(java.util.Locale.ROOT,"Drag cut   /   %.1f  |  Gap %.1f  |  %.1f px",
            first.getFloat(dimension),gap,second.getFloat(dimension));
        dirty = true;
    }

    public boolean consumeChanges() {
        boolean result = dirty;
        dirty = false;
        return result;
    }

    private void segment(JsonValue target, float start, float end) {
        float middle = (start+end)/2;
        target.get(dimension).set(end-start,null);
        set(target,"offset_x",wall.getFloat("offset_x",0)+middle*axis.x);
        set(target,"offset_y",wall.getFloat("offset_y",0)+middle*axis.y);
    }

    private static void set(JsonValue data,String key,float value) {
        if (!data.has(key)) data.addChild(key,new JsonValue(value));
        else data.get(key).set(value,null);
    }

    public String hint() { return hint; }

    public JsonValue apply() {
        for (String key : new String[]{dimension,"offset_x","offset_y"}) set(wall,key,first.getFloat(key));
        return SubmarineEdits.append(part,"fixtures",copy(second));
    }
}
