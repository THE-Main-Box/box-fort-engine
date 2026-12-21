package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;

import java.util.ArrayList;

/** Um gesto usa posições iniciais imutáveis para evitar acúmulo de erros e deformação ao encaixar. */
public final class VisualMove {
    private record Point(JsonValue object, String x, String y, float startX, float startY, float units) {
        void move(float dx, float dy) {
            set(x, startX+dx*units);
            set(y, startY+dy*units);
        }
        private void set(String key, float value) {
            if (object.has(key)) object.get(key).set((double)value, null);
            else object.addChild(key, new JsonValue((double)value));
        }
    }
    private final ArrayList<Point> points = new ArrayList<>();
    private final Vector2 delta = new Vector2();
    private final float radians;
    private final float scale;

    public VisualMove(JsonValue target, float radians, float scale) {
        this.radians = radians;
        this.scale = scale;
        if (target.isArray()) {
            for (var vertex : target) add(vertex, "x", "y");
        } else if (target.has("x") && target.has("y")) add(target, "x", "y");
        else if (target.has("trigger_fix_data")) {
            for (var child : target) if (child.name.endsWith("fix_data") && child.isObject()) add(child,"offset_x","offset_y");
            if (target.has("weld_points")) for (var point : target.get("weld_points")) add(point,"x","y",official.sketchbook.PhysicsConfiguration.toMeters(1));
        } else add(target, "offset_x", "offset_y");
    }

    private void add(JsonValue object, String x, String y) {
        add(object,x,y,1);
    }

    private void add(JsonValue object, String x, String y, float units) {
        points.add(new Point(object,x,y,object.getFloat(x,0),object.getFloat(y,0),units));
    }

    public void apply(float dx, float dy, int grid) {
        delta.set(dx,dy).scl(1/scale).rotateRad(-radians);
        if (grid > 0) {
            var origin = points.get(0);
            delta.x = Math.round((origin.startX+delta.x)/grid)*grid-origin.startX;
            delta.y = Math.round((origin.startY+delta.y)/grid)*grid-origin.startY;
        }
        for (var point : points) point.move(delta.x,delta.y);
    }
}
