package official.sketchbook.engine.world_gen.blueprint;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.function.BooleanSupplier;
import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import static official.sketchbook.engine.world_gen.blueprint.embedded.InteriorBlueprint.DEFAULT_INSET;

/** Malha local compartilhada pela prévia e pelo jogo. Triangulação apenas quando a forma muda. */
public final class NodeDrawing {
    public enum Layer {
        EXTERIOR("245671D8","63CBE4"), INTERIOR("122A3CF5","408599"),
        WALL("73869D","D0DFEC"), DEVICE("D7924560","FFBE65");
        public final Color fill;
        final Color edge;
        Layer(String fill, String edge) {
            this.fill = Color.valueOf(fill);
            this.edge = Color.valueOf(edge);
        }
    }

    public record Shape(JsonValue source, Layer layer, float[] points, short[] indices) {}
    public final ArrayList<Shape> shapes = new ArrayList<>();
    public final Rectangle bounds = new Rectangle();
    private final EarClippingTriangulator triangulator = new EarClippingTriangulator();
    private final float[] quad = new float[20];
    private Texture pixel;
    public SaveData colors = new SaveData();
    private final EnumMap<Layer,Color> fills = new EnumMap<>(Layer.class);
    private final HashMap<String,BooleanSupplier> doors = new HashMap<>();

    public void bindDoor(String id, BooleanSupplier open) {
        doors.put(id,open);
    }

    public void applyPalette(List<PaletteColor> palette) {
        fills.clear();
        for (Layer layer : Layer.values()) {
            String ref = colors.getString(layer.name(), layer.name());
            for (PaletteColor entry : palette) {
                if (entry.id.equals(ref)) {
                    Color fill = entry.color();
                    fill.a = layer.fill.a;
                    fills.put(layer,fill);
                    break;
                }
            }
        }
    }

    public static float[] box(float x, float y, float w, float h) {
        w /= 2;
        h /= 2;
        return new float[]{x-w,y-h, x+w,y-h, x+w,y+h, x-w,y+h};
    }

    private void add(JsonValue source, Layer layer, float[] points) {
        if (shapes.isEmpty()) bounds.set(points[0], points[1], 0, 0);
        for (int i = 0; i < points.length; i += 2) bounds.merge(points[i], points[i+1]);
        shapes.add(new Shape(source, layer, points, triangulator.computeTriangles(points).toArray()));
    }

    public static float[] vertices(JsonValue polygon) {
        float[] points = new float[polygon.size * 2];
        int i = 0;
        for (var v : polygon) {
            points[i++] = v.getFloat("x");
            points[i++] = v.getFloat("y");
        }
        return points;
    }

    public void build(JsonValue node) {
        shapes.clear();
        colors = node.has("colors") ? SaveDataJson.fromTree(node.get("colors")) : new SaveData();
        bounds.set(0,0,0,0);
        JsonValue exterior = node.get("exterior");
        boolean custom = exterior != null && exterior.size >= 3;
        if (custom) add(exterior, Layer.EXTERIOR, vertices(exterior));
        var parts = node.get("part_list");
        if (parts != null) for (var part : parts) {
            float x = part.getFloat("offset_x",0), y = part.getFloat("offset_y",0);
            var fixtures = part.get("fixtures");
            if (fixtures == null) continue;
            Rectangle rect = null;
            for (var f : fixtures) {
                if (f.getBoolean("is_sensor",false)) continue;
                float w = f.getBoolean("is_circle",false) ? 2*f.getFloat("radius") : f.getFloat("width");
                float h = f.getBoolean("is_circle",false) ? w : f.getFloat("height");
                var r = new Rectangle(x + f.getFloat("offset_x") - w/2, y + f.getFloat("offset_y") - h/2, w,h);
                if (rect == null) rect = r;
                else rect.merge(r);
            }
            if (rect == null) continue;
            if (!custom) add(part, Layer.EXTERIOR, box(rect.x+rect.width/2,rect.y+rect.height/2,rect.width,rect.height));
            var rooms = part.get("interiors");
            if (rooms != null && rooms.size > 0) {
                for (var r : rooms) add(r,Layer.INTERIOR,box(x+r.getFloat("x"), y+r.getFloat("y"),
                    r.getFloat("width"),r.getFloat("height")));
            } else {
                float left = rect.x + DEFAULT_INSET + part.getFloat("margin_left",0);
                float bottom = rect.y + DEFAULT_INSET + part.getFloat("margin_down",0);
                float w = rect.x + rect.width - DEFAULT_INSET - part.getFloat("margin_right",0) - left;
                float h = rect.y + rect.height - DEFAULT_INSET - part.getFloat("margin_up",0) - bottom;
                if (w>0 && h>0) add(part,Layer.INTERIOR,box(left+w/2,bottom+h/2,w,h));
            }
            for (var f : fixtures) {
                float cx=x+f.getFloat("offset_x"), cy=y+f.getFloat("offset_y");
                if (f.getBoolean("is_circle", false)) {
                    float[] points = new float[64];
                    for (int i=0; i<points.length; i+=2) {
                        float angle = MathUtils.PI2*i/points.length;
                        points[i]=cx+MathUtils.cos(angle)*f.getFloat("radius");
                        points[i+1]=cy+MathUtils.sin(angle)*f.getFloat("radius");
                    }
                    add(f, Layer.WALL, points);
                } else add(f,Layer.WALL,box(cx,cy,f.getFloat("width"),f.getFloat("height")));
            }
        }
        var devices = node.get("component_list");
        if (devices != null) for (var device : devices) {
            if ("vehicle_door".equals(device.getString("__type",""))) {
                var door = device.get("fix_data");
                if (door!=null) add(device,Layer.DEVICE,box(door.getFloat("offset_x"),door.getFloat("offset_y"),
                    door.getFloat("width"),door.getFloat("height")));
                continue;
            }
            var trigger = device.get("trigger_fix_data");
            var pos = trigger == null ? device : trigger;
            float w=pos.getFloat("width",8), h=pos.getFloat("height",8);
            add(device,Layer.DEVICE,box(pos.getFloat("offset_x",0),pos.getFloat("offset_y",0),
                w>0?w:8,h>0?h:8));
            for (String key : new String[]{"fix_data","door_fix_data"}) {
                var fixture=device.get(key);
                if (fixture!=null && fixture.getFloat("width",0)>0 && fixture.getFloat("height",0)>0)
                    add(device,Layer.DEVICE,box(fixture.getFloat("offset_x",0),fixture.getFloat("offset_y",0),
                        fixture.getFloat("width"),fixture.getFloat("height")));
            }
            var anchors=device.get("weld_points");
            if (anchors!=null) for (var anchor : anchors)
                add(device,Layer.DEVICE,box(official.sketchbook.PhysicsConfiguration.toPixels(anchor.getFloat("x")),
                    official.sketchbook.PhysicsConfiguration.toPixels(anchor.getFloat("y")),3,3));
        }
        shapes.sort(java.util.Comparator.comparing(Shape::layer));
    }

    public void drawGame(Batch batch, float x, float y, float radians) {
        if (pixel == null) {
            Pixmap image = new Pixmap(1,1, Pixmap.Format.RGBA8888);
            image.setColor(Color.WHITE);
            image.fill();
            pixel = new Texture(image);
            image.dispose();
        }
        draw(batch, pixel, x, y, radians, 1, null, null);
    }

    public void dispose() {
        if (pixel != null) pixel.dispose();
        pixel = null;
    }

    public void draw(Batch batch, Texture texture, float x, float y, float radians, float scale,
                     JsonValue selected, Layer filter) {
        float previous = batch.getPackedColor();
        float cos=MathUtils.cos(radians)*scale, sin=MathUtils.sin(radians)*scale;
        for (int n=0;n<shapes.size();n++) {
            Shape shape=shapes.get(n);
            if (filter!=null && shape.layer!=filter) continue;
            boolean door = shape.layer == Layer.DEVICE && "vehicle_door".equals(shape.source.getString("__type",""));
            if (door) {
                var open = doors.get(shape.source.getString("id",""));
                if (open!=null && open.getAsBoolean()) continue;
            }
            float packed = fills.getOrDefault(shape.layer,shape.layer.fill).toFloatBits();
            float[] p=shape.points;
            short[] indices=shape.indices;
            for(int i=0;i<indices.length;i+=3) {
                for(int k=0;k<4;k++) {
                    int v=indices[i+Math.min(k,2)]*2;
                    quad[5*k]=x+p[v]*cos-p[v+1]*sin;
                    quad[5*k+1]=y+p[v]*sin+p[v+1]*cos;
                    quad[5*k+2]=packed;
                }
                batch.draw(texture,quad,0,20);
            }
            boolean highlight=selected==shape.source;
            batch.setColor(highlight?Color.YELLOW:shape.layer.edge);
            float line=highlight?2:1;
            for(int i=0;i<p.length;i+=2) {
                int j=(i+2)%p.length;
                float dx=p[j]-p[i],dy=p[j+1]-p[i+1];
                batch.draw(texture,x+p[i]*cos-p[i+1]*sin,y+p[i]*sin+p[i+1]*cos-line/2,0,line/2,
                    (float)Math.sqrt(dx*dx+dy*dy)*scale,line,1,1,
                    MathUtils.atan2Deg(dy,dx)+radians*MathUtils.radiansToDegrees,0,0,1,1,false,false);
            }
        }
        batch.setPackedColor(previous);
    }
}
