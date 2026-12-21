package official.sketchbook.engine.world_gen.blueprint;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import official.sketchbook.engine.util.helper.body.FixtureData;
import com.badlogic.gdx.utils.JsonValue;

/** Dimensões externas em pixels, seguindo a precedência de BodyCreatorHelper. */
public record FixtureGeometry(float width, float height, Kind kind) {
    public enum Kind { Box, Circle, Capsule }

    public static FixtureGeometry read(JsonValue data) {
        float w = data.getFloat("width",0), h = data.getFloat("height",0);
        if (!data.getBoolean("is_circle",false)) return new FixtureGeometry(w,h,Kind.Box);
        if (w > 0 && h > 0) return new FixtureGeometry(w,h,Kind.Capsule);
        float diameter = data.getFloat("radius",0)*2;
        return new FixtureGeometry(diameter,diameter,Kind.Circle);
    }

    public static FixtureGeometry read(FixtureData data) {
        if (data.isCapsule()) return new FixtureGeometry(data.width,data.height,Kind.Capsule);
        if (data.isCircle()) return new FixtureGeometry(data.radius*2,data.radius*2,Kind.Circle);
        return new FixtureGeometry(data.width,data.height,Kind.Box);
    }

    public Rectangle bounds(float x, float y, float degrees) {
        float cos = Math.abs(MathUtils.cosDeg(degrees)), sin = Math.abs(MathUtils.sinDeg(degrees));
        float radius = kind == Kind.Box ? 0 : Math.min(width,height)/2;
        float hw = (width/2-radius)*cos + (height/2-radius)*sin + radius;
        float hh = (width/2-radius)*sin + (height/2-radius)*cos + radius;
        return new Rectangle(x-hw,y-hh,2*hw,2*hh);
    }

    public void write(JsonValue data, Kind type) {
        float w = Math.max(1,width), h = Math.max(1,height);
        if (type == Kind.Capsule && w == h && kind != Kind.Capsule) w *= 2;
        data.get("is_circle").set(type != Kind.Box);
        data.get("width").set(type == Kind.Circle ? 0 : w,null);
        data.get("height").set(type == Kind.Circle ? 0 : h,null);
        data.get("radius").set(type == Kind.Circle ? Math.min(w,h)/2 : 0,null);
    }

    public float[] outline(float x, float y) {
        if (kind == Kind.Box) return NodeDrawing.box(x,y,width,height);
        float r = Math.min(width,height)/2;
        boolean horizontal = width >= height;
        float d = Math.max(width,height)/2-r;
        int count = d == 0 ? 32 : 34;
        float[] points = new float[count*2];
        for (int i=0;i<count;i++) {
            boolean end = i >= count/2;
            float angle = (horizontal ? -MathUtils.HALF_PI : 0) + (end ? MathUtils.PI : 0)
                + (i % (count/2))*MathUtils.PI/16;
            float shift = end ? -d : d;
            points[2*i] = x + (horizontal ? shift : 0) + MathUtils.cos(angle)*r;
            points[2*i+1] = y + (horizontal ? 0 : shift) + MathUtils.sin(angle)*r;
        }
        return points;
    }
}
