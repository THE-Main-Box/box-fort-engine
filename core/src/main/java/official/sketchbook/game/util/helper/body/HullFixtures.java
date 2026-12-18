package official.sketchbook.game.util.helper.body;

import com.badlogic.gdx.math.EarClippingTriangulator;
import com.badlogic.gdx.math.GeometryUtils;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;

import java.util.List;
import static official.sketchbook.PhysicsConfiguration.toMeters;

/** Converte um contorno simples local em polígonos convexos aceitos pelo Box2D. */
public final class HullFixtures {
    private HullFixtures() {}

    public static float[][] polygons(List<Vector2> vertices) {
        int count = vertices.size();
        if (count < 3) throw invalid();
        float[] points = new float[count * 2];
        int direction = 0;
        boolean convex = count <= 8;
        for (int i = 0; i < count; i++) {
            var a = vertices.get(i);
            var b = vertices.get((i + 1) % count);
            var c = vertices.get((i + 2) % count);
            points[2*i] = toMeters(a.x);
            points[2*i+1] = toMeters(a.y);
            if (!Float.isFinite(a.x) || !Float.isFinite(a.y) || a.dst2(b) < 1) throw invalid();
            float cross = (b.x-a.x)*(c.y-b.y) - (b.y-a.y)*(c.x-b.x);
            if (cross == 0) {
                if ((b.x-a.x)*(c.x-b.x) + (b.y-a.y)*(c.y-b.y) < 0) throw invalid();
            } else {
                int turn = cross > 0 ? 1 : -1;
                if (direction != 0 && direction != turn) convex = false;
                direction = turn;
            }
            for (int j = i+2; j < count; j++) {
                if ((j+1)%count == i) continue;
                if (Intersector.intersectSegments(a,b,vertices.get(j),vertices.get((j+1)%count),null))
                    throw invalid();
            }
        }
        float area = Math.abs(GeometryUtils.polygonArea(points,0,points.length));
        if (!Float.isFinite(area) || area < 0.0001f) throw invalid();
        if (convex) return new float[][]{points};
        var indices = new EarClippingTriangulator().computeTriangles(points);
        var result = new java.util.ArrayList<float[]>();
        float covered = 0;
        for (int i=0; i<indices.size; i+=3) {
            float[] triangle = new float[6];
            for (int j=0; j<3; j++) {
                int at = indices.get(i+j)*2;
                triangle[2*j] = points[at];
                triangle[2*j+1] = points[at+1];
            }
            float piece = Math.abs(GeometryUtils.polygonArea(triangle,0,6));
            if (piece < 0.000001f) continue;
            result.add(triangle);
            covered += piece;
        }
        if (Math.abs(area-covered) > area*0.001f) throw invalid();
        return result.toArray(float[][]::new);
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Casco inválido. Confira vértices repetidos ou cruzamentos.");
    }
}
