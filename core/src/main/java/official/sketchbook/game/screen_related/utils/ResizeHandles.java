package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.FixtureGeometry;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;

/** O arraste preserva o centro local e usa a geometria original durante todo o gesto. */
public final class ResizeHandles {
    private final Vector2 center = new Vector2(), local = new Vector2();
    private static final int[] X = {-1,-1,1,1,-1,1,0,0};
    private static final int[] Y = {-1,1,-1,1,0,0,-1,1};
    private final Vector2[] handles = new Vector2[X.length];
    private int count;

    private float width, height, rotation, scale;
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
        rotation = angle + (data.getFloat("rotation",0)+RotationHandle.parentDegrees(data))*MathUtils.degreesToRadians;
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
        count = data.getBoolean("is_sensor",false) ? handles.length : 4;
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

    public void apply(float dx,float dy,int snap) {
        local.set(dx,dy).rotateRad(-rotation).scl(2/scale);
        float w=size(width,local.x*signX,snap), h=size(height,local.y*signY,snap);
        if (vertices != null) {
            int i=0;
            for (var vertex : target) {
                vertex.get("x").set(center.x+(vertices[i++]-center.x)*w/width,null);
                vertex.get("y").set(center.y+(vertices[i++]-center.y)*h/height,null);
            }
        } else if (FixtureGeometry.read(target).kind()==FixtureGeometry.Kind.Circle) {
            target.get("radius").set((Math.abs(local.x*signX)>Math.abs(local.y*signY)?w:h)/2,null);
        } else {
            target.get("width").set(w,null);
            target.get("height").set(h,null);
        }
    }
}
