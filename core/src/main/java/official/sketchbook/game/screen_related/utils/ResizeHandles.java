package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.FixtureGeometry;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;

/** Mede todo o gesto a partir da geometria inicial, no referencial local da peça. */
public final class ResizeHandles {
    private final Vector2 center = new Vector2(), local = new Vector2();
    private static final int[] X = {-1,-1,1,1,-1,1,0,0};
    private static final int[] Y = {-1,1,-1,1,0,0,-1,1};
    private final Vector2[] handles = new Vector2[X.length];
    private int count;

    private float width, height, rotation, scale, localAngle;
    private final Vector2 origin = new Vector2();
    private String xKey, yKey;
    private JsonValue target;
    private float[] vertices;
    private int signX, signY;

    public ResizeHandles() {
        for (int i=0;i<handles.length;i++) handles[i]=new Vector2();
    }

    public void clear() { target = null; }

    public void draw(Batch batch, Texture pixel, NodeDrawing.Shape shape, float x, float y, float angle, float zoom) {
        JsonValue data = shape.geometry();
        if (!data.isArray() && !data.has("width") && !data.has("radius")) return;
        target = data;
        scale = zoom;
        localAngle = data.getFloat("rotation",0)*MathUtils.degreesToRadians;
        rotation = angle + localAngle + RotationHandle.parentDegrees(data)*MathUtils.degreesToRadians;
        xKey = data.has("x") ? "x" : "offset_x";
        yKey = data.has("y") ? "y" : "offset_y";
        origin.set(data.getFloat(xKey,0),data.getFloat(yKey,0));
        vertices = data.isArray() ? shape.points() : null;
        if (vertices != null) {
            float left=vertices[0], right=left, bottom=vertices[1], top=bottom;
            for (int i=2;i<vertices.length;i+=2) {
                left=Math.min(left,vertices[i]);
                right=Math.max(right,vertices[i]);
                bottom=Math.min(bottom,vertices[i+1]);
                top=Math.max(top,vertices[i+1]);
            }
            width=right-left;
            height=top-bottom;
            center.set((left+right)/2,(bottom+top)/2);
        } else {
            var size = FixtureGeometry.read(data);
            width=size.width();
            height=size.height();
            var points=shape.points();
            int opposite=points.length/2;
            center.set((points[0]+points[opposite])/2,(points[1]+points[opposite+1])/2);
        }
        if (width<=0 || height<=0) { clear(); return; }
        local.set(center).rotateRad(angle).scl(zoom).add(x,y);
        float pad = vertices == null ? 3 : 9;
        count = handles.length;
        for (int i=0;i<count;i++) {
            var point=handles[i].set(X[i]*(width*zoom/2+pad),Y[i]*(height*zoom/2+pad))
                .rotateRad(rotation).add(local);
            batch.setColor(.04f,.1f,.15f,1);
            batch.draw(pixel,point.x-5,point.y-5,10,10);
            batch.setColor(.3f,1,.74f,1);
            batch.draw(pixel,point.x-3,point.y-3,6,6);
        }
    }

    public ResizeHandles begin(float x, float y) {
        if (target == null) return null;
        int nearest = -1;
        float distance = 49;
        for (int i=0;i<count;i++) {
            float d = handles[i].dst2(x,y);
            if (d <= distance) {
                nearest = i;
                distance = d;
            }
        }
        if (nearest < 0) return null;
        signX=X[nearest];
        signY=Y[nearest];
        return this;
    }

    public JsonValue target() { return target; }

    private static float size(float start,float change,int snap) {
        if (Math.abs(change)<.001f) return start;
        float value=start+change;
        return snap==0 ? Math.max(1,value) : Math.max(snap,Math.round(value/snap)*snap);
    }

    private void coordinate(String key,float value) {
        if (!target.has(key)) target.addChild(key,new JsonValue(value));
        else target.get(key).set(value,null);
    }

    public void apply(float dx,float dy,int snap,boolean centered) {
        local.set(dx,dy).rotateRad(-rotation).scl((centered ? 2 : 1)/scale);
        float w=size(width,local.x*signX,snap), h=size(height,local.y*signY,snap);
        boolean circle = vertices == null && FixtureGeometry.read(target).kind()==FixtureGeometry.Kind.Circle;
        if (circle) w = h = Math.abs(local.x*signX)>Math.abs(local.y*signY) ? w : h;
        float shiftX = centered ? 0 : (w-width)*signX/2;
        float shiftY = centered ? 0 : (h-height)*signY/2;
        if (vertices != null) {
            int i=0;
            for (var vertex : target) {
                vertex.get("x").set(center.x+shiftX+(vertices[i++]-center.x)*w/width,null);
                vertex.get("y").set(center.y+shiftY+(vertices[i++]-center.y)*h/height,null);
            }
            return;
        }
        local.set(shiftX,shiftY).rotateRad(localAngle).add(origin);
        coordinate(xKey,local.x);
        coordinate(yKey,local.y);
        if (circle) target.get("radius").set(w/2,null);
        else {
            target.get("width").set(w,null);
            target.get("height").set(h,null);
        }
    }
}
