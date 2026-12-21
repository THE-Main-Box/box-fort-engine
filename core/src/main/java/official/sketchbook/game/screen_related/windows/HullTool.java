package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.game.serialization.editor.SubmarineEdits;

import java.util.ArrayList;

/** Coordenadas locais do nó. O rascunho só substitui o casco após validação. */
final class HullTool {
    private final ArrayList<Vector2> points = new ArrayList<>();
    private final Vector2 cursor = new Vector2();
    private final Vector2 screen = new Vector2();
    private String error;
    private JsonValue node;

    boolean drawing() { return node != null; }
    boolean targets(JsonValue candidate) { return node == candidate; }

    void start(JsonValue target) {
        points.clear();
        error = null;
        node = target;
    }

    void undo() {
        if (!points.isEmpty()) points.remove(points.size()-1);
        error = null;
    }

    JsonValue finish() {
        try {
            var hull = SubmarineEdits.replaceHull(node, points);
            start(null);
            return hull;
        } catch (IllegalArgumentException invalid) {
            error = points.size() < 3 ? "Add at least 3 vertices" : "Check crossings or overlapping vertices";
            return null;
        }
    }

    String hint() {
        if (error != null) return error;
        return points.size() + " points    Click to add    Enter to finish    Esc to cancel";
    }

    void add(Vector2 local, int grid) {
        error = null;
        if (grid > 0) local.set(Math.round(local.x/grid)*grid, Math.round(local.y/grid)*grid);
        if (points.isEmpty() || !points.get(points.size()-1).equals(local)) points.add(local);
    }

    private static Vector2 read(Vector2 out, JsonValue point) {
        return out.set(point.getFloat("x"), point.getFloat("y"));
    }

    // Teste em pixels de tela, inclusive na aresta entre o último e o primeiro ponto.
    static JsonValue pick(JsonValue hull, Vector2 local, float scale, boolean insert) {
        if (hull == null || hull.size < 3) return null;
        var a = new Vector2();
        var b = new Vector2();
        JsonValue best = null;
        float distance = 64 / (scale*scale);
        for (var vertex : hull) {
            float d = local.dst2(read(a, vertex));
            if (d <= distance) {
                best = vertex;
                distance = d;
            }
        }
        if (best != null || !insert) return best;
        var projection = new Vector2();
        var closest = new Vector2();
        distance = 25 / (scale*scale);
        for (var vertex : hull) {
            read(a, vertex);
            read(b, vertex.next == null ? hull.child : vertex.next);
            if (a.equals(b)) continue;
            Intersector.nearestSegmentPoint(a,b,local,projection);
            float d = projection.dst2(local);
            if (d <= distance && projection.dst2(a) >= 1 && projection.dst2(b) >= 1) {
                distance = d;
                closest.set(projection);
                best = vertex;
            }
        }
        return best == null ? null : SubmarineEdits.insertVertex(best,closest.x,closest.y);
    }

    void draw(Batch batch, Texture pixel, float x, float y, float radians, float scale) {
        batch.setColor(1,.8f,.1f,1);
        for (int i = 0; i < points.size(); i++) {
            screen.set(points.get(i)).rotateRad(radians).scl(scale).add(x,y);
            batch.draw(pixel,screen.x-4,screen.y-4,8,8);
            if (i == 0 && points.size() < 3) continue;
            cursor.set(points.get(i == 0 ? points.size()-1 : i-1)).sub(points.get(i));
            batch.draw(pixel,screen.x,screen.y-1,0,1,cursor.len()*scale,2,1,1,
                cursor.angleDeg()+radians*MathUtils.radiansToDegrees,0,0,1,1,false,false);
        }
    }
}
