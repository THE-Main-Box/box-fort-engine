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
        EXTERIOR("245671D8"), INTERIOR("122A3CF5"), WALL("73869D"), DEVICE("D7924560"), IMAGE("FFFFFF");
        public final Color fill;
        Layer(String fill) { this.fill = Color.valueOf(fill); }
    }

    public record Shape(JsonValue source, Layer layer, float[] points, short[] indices, Texture image) {}
    public final ArrayList<Shape> shapes = new ArrayList<>();
    public final Rectangle bounds = new Rectangle();
    private final EarClippingTriangulator triangulator = new EarClippingTriangulator();
    private final float[] quad = new float[20];
    private Texture pixel;
    public JsonValue images;
    public int imageStart;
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

    private static final short[] QUAD = {0,1,2,3};

    private void polygon(JsonValue source, Layer layer, float[] points) {
        add(source,layer,points,triangulator.computeTriangles(points).toArray());
    }

    private void add(JsonValue source, Layer layer, float[] points) {
        add(source,layer,points,QUAD);
    }

    private void add(JsonValue source, Layer layer, float[] points, short[] indices) {
        if (shapes.isEmpty()) bounds.set(points[0], points[1], 0, 0);
        for (int i = 0; i < points.length; i += 2) bounds.merge(points[i], points[i+1]);
        shapes.add(new Shape(source, layer, points, indices, null));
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

    private void fixture(JsonValue source, JsonValue data, Layer layer, float x, float y) {
        var geometry = FixtureGeometry.read(data);
        if (geometry.width() <= 0 || geometry.height() <= 0) return;
        var points = geometry.outline(x+data.getFloat("offset_x",0),y+data.getFloat("offset_y",0));
        if (geometry.kind() == FixtureGeometry.Kind.Box) add(source, layer, points);
        else polygon(source, layer, points);
    }

    public void build(JsonValue node) { build(node,false); }

    public void build(JsonValue node, boolean inspectFixtures) {
        shapes.clear();
        colors = node.has("colors") ? SaveDataJson.fromTree(node.get("colors")) : new SaveData();
        bounds.set(0,0,0,0);
        JsonValue exterior = node.get("exterior");
        boolean custom = exterior != null && exterior.size >= 3;
        if (custom) polygon(exterior, Layer.EXTERIOR, vertices(exterior));
        var parts = node.get("part_list");
        if (parts != null) for (var part : parts) {
            float x = part.getFloat("offset_x",0), y = part.getFloat("offset_y",0);
            var fixtures = part.get("fixtures");
            if (fixtures == null) continue;
            if (inspectFixtures) for (var f : fixtures) fixture(f,f,Layer.DEVICE,x,y);
            Rectangle rect = null;
            for (var f : fixtures) {
                if (f.getBoolean("is_sensor",false)) continue;
                var geometry = FixtureGeometry.read(f);
                float w = geometry.width(), h = geometry.height();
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
                if (f.getBoolean("is_sensor",false)) continue;
                fixture(f, f, Layer.WALL, x, y);
            }
        }
        var devices = node.get("component_list");
        if (devices != null) for (var device : devices) {
            if (inspectFixtures) {
                for (var data : device) {
                    if (data.isObject() && data.name.endsWith("fix_data")) fixture(data,data,Layer.DEVICE,0,0);
                }
                continue;
            }
            var door = switch (device.getString("__type","")) {
                case "vehicle_door" -> device.get("fix_data");
                case "vehicle_dock_door" -> device.get("door_fix_data");
                default -> null;
            };
            if (door != null && !door.getBoolean("is_sensor",false))
                fixture(device,door,Layer.DEVICE,0,0);
        }
        shapes.sort(java.util.Comparator.comparing(Shape::layer));
        imageStart=shapes.size();
        images=node.get("images");
        addImages(images,0,0);
        if (parts != null) for (var part : parts)
            addImages(part.get("images"),part.getFloat("offset_x",0),part.getFloat("offset_y",0));
    }

    private void addImages(JsonValue list, float offsetX, float offsetY) {
        if (list == null) return;
        for (var image : list) {
            float cx=offsetX+image.getFloat("offset_x",0), cy=offsetY+image.getFloat("offset_y",0);
            float[] corners=box(0,0,image.getFloat("width"),image.getFloat("height"));
            float angle=image.getFloat("rotation",0);
            float cos=MathUtils.cosDeg(angle), sin=MathUtils.sinDeg(angle);
            for (int i=0;i<8;i+=2) {
                float x=corners[i], y=corners[i+1];
                corners[i]=cx+x*cos-y*sin;
                corners[i+1]=cy+x*sin+y*cos;
            }
            shapes.add(new Shape(image,Layer.IMAGE,corners,QUAD,BlueprintImages.get(image.getString("asset",""))));
        }
    }

    public void drawGame(Batch batch, float x, float y, float radians) {
        if (pixel == null) {
            Pixmap image = new Pixmap(1,1, Pixmap.Format.RGBA8888);
            image.setColor(Color.WHITE);
            image.fill();
            pixel = new Texture(image);
            image.dispose();
        }
        draw(batch, pixel, x, y, radians, 1, null);
    }

    public void dispose() {
        if (pixel != null) pixel.dispose();
        pixel = null;
    }

    public void draw(Batch batch, Texture texture, float x, float y, float radians, float scale,
                     Layer filter) {
        float cos=MathUtils.cos(radians)*scale, sin=MathUtils.sin(radians)*scale;
        boolean art=filter==Layer.IMAGE;
        int end=art?shapes.size():imageStart;
        for (int n=art?imageStart:0;n<end;n++) {
            Shape shape=shapes.get(n);
            if (filter!=null && shape.layer!=filter) continue;
            if (shape.layer == Layer.DEVICE && !doors.isEmpty()) {
                var open = doors.get(shape.source.getString("id",""));
                if (open!=null && open.getAsBoolean()) continue;
            }
            if (shape.layer==Layer.IMAGE && shape.image==null) continue;
            float packed = shape.image!=null ? Color.WHITE_FLOAT_BITS : fills.getOrDefault(shape.layer,shape.layer.fill).toFloatBits();
            float[] p=shape.points;
            short[] indices=shape.indices;
            int stride=indices==QUAD ? 4 : 3;
            for(int i=0;i<indices.length;i+=stride) {
                for(int k=0;k<4;k++) {
                    int v=indices[i+Math.min(k,stride-1)]*2;
                    quad[5*k]=x+p[v]*cos-p[v+1]*sin;
                    quad[5*k+1]=y+p[v]*sin+p[v+1]*cos;
                    quad[5*k+2]=packed;
                    quad[5*k+3]=(k==1 || k==2)?1:0;
                    quad[5*k+4]=k<2?1:0;
                    if (shape.image != null && shape.source.has("src_width")) {
                        var src = shape.source;
                        quad[5*k+3]=(src.getFloat("src_x",0)+quad[5*k+3]*src.getFloat("src_width"))/shape.image.getWidth();
                        quad[5*k+4]=(src.getFloat("src_y",0)+quad[5*k+4]*src.getFloat("src_height"))/shape.image.getHeight();
                    }
                }
                batch.draw(shape.image==null?texture:shape.image,quad,0,20);
            }
        }
    }

    public void drawImages(Batch batch,float x,float y,float radians,float scale) {
        if (imageStart<shapes.size()) draw(batch,null,x,y,radians,scale,Layer.IMAGE);
    }

    public void drawOutlines(Batch batch,Texture texture,float x,float y,float radians,float scale,
                             JsonValue selected,Layer filter) {
        float previous=batch.getPackedColor();
        float cos=MathUtils.cos(radians)*scale, sin=MathUtils.sin(radians)*scale;
        for (Shape shape : shapes) {
            if (filter!=null && shape.layer!=filter) continue;
            boolean active=shape.source==selected || (selected!=null && shape.source.isArray() && shape.source==selected.parent);
            if (!active && shape.layer==Layer.IMAGE && shape.image!=null) continue;
            float line=active?2:1;
            if (active) batch.setColor(Color.YELLOW);
            else if (shape.layer==Layer.IMAGE) batch.setColor(Color.RED);
            else batch.setColor(.45f,.8f,1f,.65f);
            float[] p=shape.points;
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
