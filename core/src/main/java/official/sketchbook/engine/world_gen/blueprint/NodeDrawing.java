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

    /** source identifica o objeto selecionável. geometry identifica os dados que geraram os vértices. */
    public record Shape(JsonValue source, Layer layer, float[] points, short[] indices, Texture image,
                        JsonValue geometry) {
        public Shape(JsonValue source, Layer layer, float[] points, short[] indices, Texture image) {
            this(source,layer,points,indices,image,source);
        }

        public boolean matches(JsonValue selection) {
            return selection != null && (selection == source || selection == geometry
                || (source.isArray() && selection.parent == source)
                || (layer == Layer.DEVICE && geometry.parent == selection
                    && geometry == selection.get("trigger_fix_data") && !selection.has("fix_data")
                    && !selection.has("door_fix_data")));
        }
    }
    public final ArrayList<Shape> shapes = new ArrayList<>();
    public final Rectangle bounds = new Rectangle();
    private final EarClippingTriangulator triangulator = new EarClippingTriangulator();
    private final float[] quad = new float[20];
    private Texture pixel;
    public JsonValue images;
    public int imageStart;
    public SaveData colors = new SaveData();
    private final EnumMap<Layer,Color> fills = new EnumMap<>(Layer.class);
    private final java.util.IdentityHashMap<Shape,Color> tints = new java.util.IdentityHashMap<>();

    /** Apply a runtime tint to this part's shapes, interiors and images only. */
    public void tintPart(int id,Color tint) {
        for (var shape:shapes) {
            for (var node=shape.source;node!=null && node.parent!=null;node=node.parent) {
                if (!"part_list".equals(node.parent.name)) continue;
                if (node.getInt("id",-1)==id) tints.put(shape,tint);
                break;
            }
        }
    }

    private final HashMap<String,BooleanSupplier> doors = new HashMap<>();

    private final HashMap<String,BooleanSupplier> levers = new HashMap<>();
    private record Control(String id, float x, float y, float degrees, boolean lever, boolean active) {}
    private final List<Control> controls = new ArrayList<>();

    public void bindLever(String id, BooleanSupplier active) {
        levers.put(id,active);
    }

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

    private static float[] rotate(float[] vertices, float cx, float cy, float degrees) {
        if (degrees == 0) return vertices;
        float cos = MathUtils.cosDeg(degrees), sin = MathUtils.sinDeg(degrees);
        for (int i=0; i<vertices.length; i+=2) {
            float x=vertices[i]-cx, y=vertices[i+1]-cy;
            vertices[i]=cx+x*cos-y*sin;
            vertices[i+1]=cy+x*sin+y*cos;
        }
        return vertices;
    }

    private void rotateFrom(int index, JsonValue part) {
        for (int i=index; i<shapes.size(); i++)
            rotate(shapes.get(i).points,part.getFloat("offset_x",0),part.getFloat("offset_y",0),part.getFloat("rotation",0));
    }

    private void fixture(JsonValue source, JsonValue data, Layer layer, float x, float y) {
        var geometry = FixtureGeometry.read(data);
        if (geometry.width() <= 0 || geometry.height() <= 0) return;
        x += data.getFloat("offset_x",0);
        y += data.getFloat("offset_y",0);
        var points = rotate(geometry.outline(x,y),x,y,data.getFloat("rotation",0));
        var indices = geometry.kind() == FixtureGeometry.Kind.Box ? QUAD : triangulator.computeTriangles(points).toArray();
        shapes.add(new Shape(source,layer,points,indices,null,data));
    }

    public void build(JsonValue node) { build(node,false); }

    public void build(JsonValue node, boolean inspectFixtures) { build(node,inspectFixtures,null); }

    public void build(JsonValue node, boolean inspectFixtures, JsonValue selection) {
        tints.clear();
        shapes.clear();
        controls.clear();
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
            int first = shapes.size();
            for (var f : fixtures)
                if (inspectFixtures || ((f == selection || part == selection || fixtures == selection) && f.getBoolean("is_sensor",false))) fixture(f,f,Layer.DEVICE,x,y);
            Rectangle rect = null;
            for (var f : fixtures) {
                if (f.getBoolean("is_sensor",false)) continue;
                var geometry = FixtureGeometry.read(f);
                var r = geometry.bounds(x+f.getFloat("offset_x",0),y+f.getFloat("offset_y",0),f.getFloat("rotation",0));
                if (rect == null) rect = r;
                else rect.merge(r);
            }
            if (rect == null) { rotateFrom(first,part); continue; }
            if (!custom) add(part, Layer.EXTERIOR, box(rect.x+rect.width/2,rect.y+rect.height/2,rect.width,rect.height));
            var rooms = part.get("interiors");
            if (rooms != null && rooms.size > 0) {
                for (var r : rooms) {
                    float cx=x+r.getFloat("x"), cy=y+r.getFloat("y");
                    add(r,Layer.INTERIOR,rotate(box(cx,cy,r.getFloat("width"),r.getFloat("height")),
                        cx,cy,r.getFloat("rotation",0)));
                }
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
            rotateFrom(first,part);
        }
        var devices = node.get("component_list");
        if (devices != null) for (var device : devices) {
            String type = device.getString("__type","");
            boolean lever = "vehicle_lever".equals(type);
            if ((lever || "vehicle_button".equals(type)) && device.has("trigger_fix_data")) {
                var sensor = device.get("trigger_fix_data");
                controls.add(new Control(device.getString("id",""),sensor.getFloat("offset_x",0),
                    sensor.getFloat("offset_y",0),sensor.getFloat("rotation",0),lever,device.getBoolean("active",false)));
            }
            if (inspectFixtures) {
                for (var data : device) {
                    if (data.isObject() && data.name.endsWith("fix_data")) fixture(data,data,Layer.DEVICE,0,0);
                }
                continue;
            }
            if ("vehicle_ladder".equals(device.getString("__type","")) && device.has("trigger_fix_data")) {
                fixture(device,device.get("trigger_fix_data"),Layer.DEVICE,0,0);
                continue;
            }
            var door = switch (device.getString("__type","")) {
                case "vehicle_door" -> device.get("fix_data");
                case "vehicle_dock_door" -> device.get("door_fix_data");
                default -> null;
            };
            if (selection == device || selection != null && selection.parent == device) {
                for (var data : device) {
                    if (data == door || !data.isObject() || !data.name.endsWith("fix_data")) continue;
                    if (data == selection || data.getBoolean("is_sensor",false)) {
                        boolean primary = selection == device && door == null && data == device.get("trigger_fix_data");
                        fixture(primary ? device : data,data,Layer.DEVICE,0,0);
                    }
                }
            }
            if (door != null && !door.getBoolean("is_sensor",false))
                fixture(device,door,Layer.DEVICE,0,0);
        }
        shapes.sort(java.util.Comparator.comparing(Shape::layer));
        imageStart=shapes.size();
        images=node.get("images");
        addImages(images,0,0);
        if (parts != null) for (var part : parts) {
            int first = shapes.size();
            addImages(part.get("images"),part.getFloat("offset_x",0),part.getFloat("offset_y",0));
            rotateFrom(first,part);
        }
        if (!shapes.isEmpty()) {
            var start = shapes.get(0).points;
            bounds.set(start[0],start[1],0,0);
            for (var shape : shapes)
                for (int i=0;i<shape.points.length;i+=2) bounds.merge(shape.points[i],shape.points[i+1]);
        }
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
        drawLayers(batch,texture,x,y,radians,scale,filter,null,false);
    }

    public void drawPreview(Batch batch, Texture texture, float x, float y, float radians, float scale,
                            Layer focus, JsonValue selection) {
        drawLayers(batch,texture,x,y,radians,scale,focus,selection,true);
    }

    private void ladder(Batch batch, Texture pixel, float scale, float opacity) {
        float x=quad[0], y=quad[1], dx=quad[5]-x, dy=quad[6]-y;
        float width=Vector2.len(dx,dy), height=Vector2.dst(x,y,quad[15],quad[16]);
        float angle=MathUtils.atan2(dy,dx)*MathUtils.radiansToDegrees;
        float thickness=Math.min(width/3,2*scale);
        float old=batch.getPackedColor();
        batch.setColor(.92f,.73f,.38f,opacity);
        batch.draw(pixel,x,y,0,0,thickness,height,1,1,angle,0,0,1,1,false,false);
        batch.draw(pixel,x+dx,y+dy,0,0,-thickness,height,1,1,angle,0,0,1,1,false,false);
        int count=MathUtils.clamp(Math.round(height/(8*scale)),1,256);
        for (int i=0;i<count;i++) {
            float t=(i+.5f)/count;
            batch.draw(pixel,x+t*(quad[15]-x),y+t*(quad[16]-y),0,0,width,thickness,1,1,angle,0,0,1,1,false,false);
        }
        batch.setPackedColor(old);
    }

    private void drawLayers(Batch batch, Texture texture, float x, float y, float radians, float scale,
                            Layer filter, JsonValue selection, boolean preview) {
        float cos=MathUtils.cos(radians)*scale, sin=MathUtils.sin(radians)*scale;
        boolean art=!preview && filter==Layer.IMAGE;
        int end=preview || art ? shapes.size():imageStart;
        for (int n=art?imageStart:0;n<end;n++) {
            Shape shape=shapes.get(n);
            if (!preview && filter!=null && shape.layer!=filter) continue;
            if (shape.layer == Layer.DEVICE && !doors.isEmpty()) {
                var open = doors.get(shape.source.getString("id",""));
                if (open!=null && open.getAsBoolean()) continue;
            }
            if (shape.layer==Layer.IMAGE && shape.image==null) continue;
            var color = shape.image!=null ? Color.WHITE : fills.getOrDefault(shape.layer,shape.layer.fill);
            if (!preview && !tints.isEmpty()) color=tints.getOrDefault(shape,color);
            float opacity = 1;
            if (preview && filter != null && shape.layer != filter) opacity = .25f;
            else if (preview && filter == null && selection != null && selected(selection,shape)) opacity = 1;
            else if (preview && filter == null && selection != null && selection.parent != null
                && (shape.layer == Layer.IMAGE || shape.layer == Layer.INTERIOR)) opacity = .72f;
            float packed = Color.toFloatBits(color.r,color.g,color.b,color.a*opacity);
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
                if (shape.layer == Layer.DEVICE && indices == QUAD
                    && "vehicle_ladder".equals(shape.source.getString("__type",""))) {
                    ladder(batch,texture,scale,opacity);
                } else batch.draw(shape.image==null?texture:shape.image,quad,0,20);
            }
        }
        if (!art && (preview || filter == null || filter == Layer.DEVICE) && !controls.isEmpty()) {
            float opacity = filter == null || filter == Layer.DEVICE ? 1 : .25f;
            float old = batch.getPackedColor();
            for (var control : controls) {
                float cx = x + control.x*cos - control.y*sin;
                float cy = y + control.x*sin + control.y*cos;
                float angle = radians*MathUtils.radiansToDegrees + control.degrees;
                batch.setColor(.12f,.17f,.21f,opacity);
                batch.draw(texture,cx-5,cy-5,5,5,10,10,scale,scale,angle,0,0,1,1,false,false);
                if (control.lever) {
                    var state = levers.get(control.id);
                    boolean active = state == null ? control.active : state.getAsBoolean();
                    batch.setColor(active ? .25f : 1,active ? 1 : .69f,.26f,opacity);
                    batch.draw(texture,cx-1.5f,cy-1,1.5f,1,3,8,scale,scale,angle+(active ? -35 : 35),0,0,1,1,false,false);
                } else {
                    batch.setColor(1,.25f,.18f,opacity);
                    batch.draw(texture,cx-3,cy-3,3,3,6,6,scale,scale,angle,0,0,1,1,false,false);
                }
            }
            batch.setPackedColor(old);
        }
    }

    public void drawImages(Batch batch,float x,float y,float radians,float scale) {
        if (imageStart<shapes.size()) draw(batch,null,x,y,radians,scale,Layer.IMAGE);
    }

    private static boolean selected(JsonValue selected, Shape shape) {
        if (selected == null || selected.parent == null || "submarine".equals(selected.name)) return false;
        var source = shape.source;
        if (shape.matches(selected)) return true;
        for (var parent = source.parent; parent != null; parent = parent.parent)
            if (parent == selected) return true;
        return false;
    }

    public void drawOutlines(Batch batch,Texture texture,float x,float y,float radians,float scale,
                             JsonValue selected,Layer filter) {
        drawOutlines(batch,texture,x,y,radians,scale,selected,null,filter);
    }

    public void drawOutlines(Batch batch,Texture texture,float x,float y,float radians,float scale,
                             JsonValue selected,JsonValue other,Layer filter) {
        float previous=batch.getPackedColor();
        float cos=MathUtils.cos(radians)*scale, sin=MathUtils.sin(radians)*scale;
        for (int pass=0;pass<2;pass++) for (Shape shape : shapes) {
            boolean active = (filter == null || filter == shape.layer || shape.geometry.getBoolean("is_sensor",false))
                && (selected(selected,shape) || selected(other,shape));
            if (active != (pass == 1)) continue;
            boolean focused = filter != null && filter == shape.layer;
            if (!active && !focused && shape.layer==Layer.IMAGE && shape.image!=null) continue;
            float line = active || focused ? 2 : 1;
            if (active && shape.geometry != selected && shape.geometry.getBoolean("is_sensor",false))
                batch.setColor("door_trigger_fix_data".equals(shape.geometry.name) ? Color.PINK : Color.CYAN);
            else if (active) batch.setColor(Color.YELLOW);
            else if (shape.layer==Layer.IMAGE && shape.image==null) batch.setColor(Color.RED);
            else if (focused) batch.setColor(.38f,.9f,1,1);
            else batch.setColor(.45f,.8f,1f,filter == null ? .6f : .28f);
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
