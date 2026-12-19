package official.sketchbook.engine.editor;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;

import java.util.function.Consumer;

import static official.sketchbook.engine.editor.BlueprintGeometry.*;

public final class EditorCanvas extends Widget {
    private static final int MIN_SPACING = 12, MAJOR_INTERVAL = 5, HANDLE = 9;
    private static final float ZOOM_STEP = 1.2f, MIN_ZOOM = 1f / 32, MAX_ZOOM = 16;
    private final EditorTheme theme;
    private final Runnable changed;
    private final Consumer<JsonValue> inspect;
    private EditorDocument document;
    private float cursorX, cursorY;
    private final Vector2 start = new Vector2(), pointer = new Vector2(), temp = new Vector2();
    private JsonValue moving;
    private float[] movingImage;
    private float originalX, originalY;
    private boolean pan, drawing;
    private String keyX, keyY;
    PolygonDraft draft;
    enum Tool { SELECT, WALL, ROOM, NODE, POLYGON, DOOR }
    Tool tool = Tool.SELECT;

    EditorCanvas(EditorTheme theme, Runnable changed, Consumer<JsonValue> inspect) {
        this.theme = theme;
        this.changed = changed;
        this.inspect = inspect;
        addListener(new InputListener() {
            @Override public boolean mouseMoved(InputEvent event, float x, float y) {
                cursorX=x;
                cursorY=y;
                if (tool==Tool.POLYGON) local(x,y,document.geometry.node,pointer);
                changed.run();
                return true;
            }

            @Override public boolean touchDown(InputEvent event, float x, float y, int pointerId, int button) {
                if (pointerId != 0) return false;
                pan = button == Input.Buttons.MIDDLE;
                if (pan) {
                    start.set(x,y);
                    return true;
                }
                if (button != Input.Buttons.LEFT || document.geometry.node == null) return false;
                return begin(x,y);
            }

            @Override public void touchDragged(InputEvent event, float x, float y, int pointerId) {
                if (pan) {
                    var camera = document.camera;
                    camera.translate((start.x-x)*camera.zoom,(start.y-y)*camera.zoom);
                    start.set(x,y);
                } else {
                    if (moving==document.geometry.node) pointer.set(worldX(x),worldY(y));
                    else local(x,y,document.geometry.node,pointer);
                    if (tool==Tool.POLYGON) draft.drag(snap(pointer.x),snap(pointer.y));
                    if (moving != null) {
                        float nx=snap(originalX+pointer.x-start.x), ny=snap(originalY+pointer.y-start.y);
                        if (nx==moving.getFloat(keyX,0) && ny==moving.getFloat(keyY,0)) return;
                        if (movingImage!=null) {
                            float dx=nx-moving.getFloat(keyX), dy=ny-moving.getFloat(keyY);
                            for (int i=0;i<movingImage.length;i+=2) {
                                movingImage[i]+=dx;
                                movingImage[i+1]+=dy;
                            }
                        }
                        put(moving,keyX,nx);
                        put(moving,keyY,ny);
                        if (movingImage==null && moving!=document.geometry.node) document.geometry.rebuild();
                    }
                }
                mouseMoved(event,x,y);
            }

            @Override public void touchUp(InputEvent event, float x, float y, int pointerId, int button) {
                var g = document.geometry;
                draft.end(event.isTouchFocusCancel());
                if (drawing && !event.isTouchFocusCancel()) {
                    float ax=snap(start.x), ay=snap(start.y), bx=snap(pointer.x), by=snap(pointer.y);
                    if (ax!=bx && ay!=by) {
                        var item = g.rectangle(tool==Tool.ROOM,(ax+bx)/2,(ay+by)/2,Math.abs(bx-ax),Math.abs(by-ay));
                        document.commit();
                        inspect.accept(item);
                    }
                    tool=Tool.SELECT;
                }
                if (moving != null) {
                    if (event.isTouchFocusCancel() || !valid(g.node.get("exterior"))) {
                        put(moving,keyX,originalX);
                        put(moving,keyY,originalY);
                        g.rebuild();
                    }
                    if (moving.getFloat(keyX,0)!=originalX || moving.getFloat(keyY,0)!=originalY) document.commit();
                    tool=Tool.SELECT;
                    inspect.accept(document.selection);
                }
                moving=null;
                movingImage=null;
                drawing=pan=false;
            }

            @Override public boolean scrolled(InputEvent event,float x,float y,float dx,float dy) {
                zoom(dy,x,y);
                return true;
            }
        });
    }

    private void local(float x,float y,JsonValue node,Vector2 result) {
        result.set(worldX(x),worldY(y));
        if (!document.geometry.isolated) result.sub(x(node),y(node)).rotateDeg(-node.getFloat("rotation",0));
    }

    void addImage(String asset,int width,int height) {
        var g=document.geometry;
        local(getWidth()/2,getHeight()/2,g.node,temp);
        var item=new JsonValue(JsonValue.ValueType.object);
        item.addChild("asset",new JsonValue(asset));
        put(item,"offset_x",snap(temp.x));
        put(item,"offset_y",snap(temp.y));
        put(item,"width",width);
        put(item,"height",height);
        put(item,"rotation",0);
        list(g.node,"images").addChild(item);
        g.layer=null;
        g.rebuild();
        tool=Tool.SELECT;
        document.commit();
        inspect.accept(item);
    }

    private boolean editingHull(JsonValue hull) {
        var selected=document.selection;
        return tool==Tool.SELECT && hull!=null && selected!=null && (selected==hull || selected.parent==hull);
    }

    private boolean begin(float mx,float my) {
        var g=document.geometry;
        local(mx,my,g.node,start);
        pointer.set(start);
        if (tool==Tool.DOOR) {
            var door=g.doorAt(start.x,start.y);
            if (door!=null) {
                tool=Tool.SELECT;
                document.commit();
                inspect.accept(door);
            }
            return true;
        }
        if (tool==Tool.POLYGON) {
            draft.begin(start,HANDLE*document.camera.zoom,snap(start.x),snap(start.y));
            return true;
        }
        if (tool==Tool.WALL || tool==Tool.ROOM) {
            drawing=true;
            return true;
        }
        var exterior=g.node.get("exterior");
        if (editingHull(exterior) && (g.layer==null || g.layer==NodeDrawing.Layer.EXTERIOR)) {
            for (var vertex : exterior) {
                if (start.dst(vertex.getFloat("x"),vertex.getFloat("y")) < HANDLE*document.camera.zoom)
                    return move(vertex,"x","y");
            }
        }
        if (pick(mx,my,true) || pick(mx,my,false)) return true;
        inspect.accept(g.node);
        return true;
    }

    private boolean pick(float mx,float my,boolean images) {
        var g=document.geometry;
        for (int n=g.drawings.size()-1;n>=0;n--) {
            if (g.isolated && n!=g.index) continue;
            local(mx,my,g.nodes.get(n),start);
            var drawing=g.drawings.get(n);
            var shapes=drawing.shapes;
            int end=images?shapes.size():drawing.imageStart;
            for (int i=end-1;i>=(images?drawing.imageStart:0);i--) {
                var shape=shapes.get(i);
                if (g.layer!=null && g.layer!=shape.layer()) continue;
                if (!Intersector.isPointInPolygon(shape.points(),0,shape.points().length,start.x,start.y)) continue;
                if (n!=g.index) g.activate(n);
                if (tool==Tool.NODE) {
                    start.set(worldX(mx),worldY(my));
                    return move(g.node,"offset_x","offset_y");
                }
                var source=shape.source();
                if (images) movingImage=shape.points();
                if (source.has("trigger_fix_data")) {
                    inspect.accept(source);
                    return true;
                }
                if (source.has("x")) return move(source,"x","y");
                if (source.has("offset_x")) return move(source,"offset_x","offset_y");
                inspect.accept(source);
                return true;
            }
        }
        return false;
    }

    private boolean move(JsonValue item,String kx,String ky) {
        moving=item;
        keyX=kx;
        keyY=ky;
        originalX=item.getFloat(kx,0);
        originalY=item.getFloat(ky,0);
        inspect.accept(item);
        return true;
    }

    void startPolygon() {
        if (tool!=Tool.POLYGON) draft.clear();
        tool=Tool.POLYGON;
    }

    boolean mirror(boolean horizontal) {
        if (tool==Tool.POLYGON) {
            draft.mirror(horizontal);
            return !draft.points.isEmpty();
        }
        var g = document.geometry;
        if (g.node == null) return false;
        var hull = g.node.get("exterior");
        if (hull==null || hull.size==0) return false;
        String axis = horizontal ? "x" : "y";
        for (var vertex : hull) put(vertex,axis,-vertex.getFloat(axis));
        g.rebuild();
        document.commit();
        inspect.accept(hull);
        return true;
    }

    boolean finishPolygon() {
        var polygon=new JsonValue(JsonValue.ValueType.array);
        for (var v:draft.points) polygon.addChild(point(v.x,v.y));
        if (polygon.size<3 || !valid(polygon)) return false;
        var g=document.geometry;
        g.node.remove("exterior");
        g.node.addChild("exterior",polygon);
        g.rebuild();
        document.commit();
        tool=Tool.SELECT;
        inspect.accept(polygon);
        return true;
    }

    public void show(EditorDocument next) {
        moving=null;
        movingImage=null;
        drawing=pan=false;
        if (document!=null) document.drawingHull = tool==Tool.POLYGON;
        document=next;
        draft=next.draft;
        tool=next.drawingHull ? Tool.POLYGON : Tool.SELECT;
        sizeChanged();
    }

    @Override protected void sizeChanged() {
        if (document==null) return;
        if (!document.framed && getWidth()>0 && getHeight()>0) reset();
        changed.run();
    }

    public void reset() {
        var g=document.geometry;
        var camera=document.camera;
        document.framed=true;
        camera.position.setZero();
        camera.zoom=1;
        Rectangle box=document.blocks.isEmpty()?null:new Rectangle(document.terrainBounds);
        for (int i=0;i<g.drawings.size();i++) {
            if (g.isolated && i!=g.index) continue;
            var node=g.nodes.get(i);
            for (var s:g.drawings.get(i).shapes) {
                var p=s.points();
                for(int j=0;j<p.length;j+=2) {
                    temp.set(p[j],p[j+1]);
                    if (!g.isolated) temp.rotateDeg(node.getFloat("rotation",0)).add(x(node),y(node));
                    if (box==null) box=new Rectangle(temp.x,temp.y,0,0);
                    box.merge(temp);
                }
            }
        }
        if (box!=null && getWidth()>0 && getHeight()>0) {
            camera.position.set(box.x+box.width/2,box.y+box.height/2,0);
            camera.zoom=MathUtils.clamp(1.3f*Math.max(box.width/getWidth(),box.height/getHeight()),MIN_ZOOM,MAX_ZOOM);
        }
        changed.run();
    }

    public void toggleGrid() {
        document.showGrid = !document.showGrid;
        changed.run();
    }

    public void cycleGrid() {
        document.grid = document.grid >= 32 ? 1 : document.grid * 2;
        changed.run();
    }

    public void zoom(float steps) {
        zoom(steps, getWidth() / 2, getHeight() / 2);
    }

    private void zoom(float steps, float x, float y) {
        var camera = document.camera;
        float old = camera.zoom;
        camera.zoom = MathUtils.clamp(old * (float)Math.pow(ZOOM_STEP, steps), MIN_ZOOM, MAX_ZOOM);
        camera.translate((x - getWidth() / 2) * (old - camera.zoom),
            (y - getHeight() / 2) * (old - camera.zoom));
        changed.run();
    }

    public String status() {
        var camera = document.camera;
        int x = Math.round(camera.position.x + (cursorX - getWidth() / 2) * camera.zoom);
        int y = Math.round(camera.position.y + (cursorY - getHeight() / 2) * camera.zoom);
        return (document.dirty?"*   ":"")+"X " + x + "    Y " + y + "      Grid " + (document.showGrid ? document.grid + " px" : "off")
            + "      " + Math.round(100 / camera.zoom) + "%";
    }

    @Override public void draw(Batch batch, float alpha) {
        var camera = document.camera;
        float previous = batch.getPackedColor();
        theme.surface.draw(batch, getX(), getY(), getWidth(), getHeight());
        float spacing = document.grid / camera.zoom;
        while (spacing < MIN_SPACING) spacing *= 2;
        lines(batch, true, getWidth() / 2 - camera.position.x / camera.zoom, spacing);
        lines(batch, false, getHeight() / 2 - camera.position.y / camera.zoom, spacing);
        batch.flush();
        if (!clipBegin()) {
            batch.setPackedColor(previous);
            return;
        }
        if (document.geometry.terrain && document.geometry.layer==null) {
            batch.setColor(.33f,.42f,.51f,1);
            for (int i=0;i<document.blocks.size();i++) {
                var block=document.blocks.get(i);
                batch.draw(theme.pixel,screenX(block.x),screenY(block.y),block.width/camera.zoom,block.height/camera.zoom);
            }
        }
        renderNodes(batch);
        batch.flush();
        clipEnd();
        batch.setPackedColor(previous);
    }

    private void lines(Batch batch, boolean vertical, float origin, float spacing) {
        float limit = vertical ? getWidth() : getHeight();
        int first = (int)Math.ceil(-origin / spacing);
        int last = (int)Math.floor((limit - 1 - origin) / spacing);
        for (int i = first; i <= last; i++) {
            if (i == 0) batch.setColor(vertical ? EditorTheme.Y_AXIS : EditorTheme.X_AXIS);
            else if (!document.showGrid) continue;
            else batch.setColor(i % MAJOR_INTERVAL == 0 ? EditorTheme.MAJOR : EditorTheme.GRID);
            int pixel = Math.round(origin + i * spacing);
            if (vertical) batch.draw(theme.pixel, getX() + pixel, getY(), 1, getHeight());
            else batch.draw(theme.pixel, getX(), getY() + pixel, getWidth(), 1);
        }
    }
    private float worldX(float x) {
        return document.camera.position.x + (x - getWidth() / 2) * document.camera.zoom;
    }

    private float worldY(float y) {
        return document.camera.position.y + (y - getHeight() / 2) * document.camera.zoom;
    }

    private float snap(float value) {
        return document.showGrid ? Math.round(value / document.grid) * document.grid : Math.round(value);
    }

    private float screenX(float x) {
        return getX() + getWidth() / 2 + (x - document.camera.position.x) / document.camera.zoom;
    }

    private float screenY(float y) {
        return getY() + getHeight() / 2 + (y - document.camera.position.y) / document.camera.zoom;
    }

    private enum Pass { BACKGROUND, IMAGES, OUTLINES }

    private void renderNodes(Batch batch) {
        var layer=document.geometry.layer;
        if (layer!=NodeDrawing.Layer.IMAGE) renderPass(batch,Pass.BACKGROUND);
        if (layer==null || layer==NodeDrawing.Layer.IMAGE) renderPass(batch,Pass.IMAGES);
        renderPass(batch,Pass.OUTLINES);
    }

    private void renderPass(Batch batch,Pass pass) {
        var g=document.geometry;
        float scale=1/document.camera.zoom;
        for(int i=0;i<g.drawings.size();i++) {
            if (g.isolated && i!=g.index) continue;
            var node=g.nodes.get(i);
            float angle=g.isolated?0:node.getFloat("rotation",0)*MathUtils.degreesToRadians;
            float cx=screenX(g.isolated?0:x(node)), cy=screenY(g.isolated?0:y(node));
            var drawingData=g.drawings.get(i);
            if (pass==Pass.BACKGROUND) {
                drawingData.draw(batch,theme.pixel,cx,cy,angle,scale,g.layer);
                continue;
            }
            if (pass==Pass.IMAGES) {
                drawingData.drawImages(batch,cx,cy,angle,scale);
                continue;
            }
            drawingData.drawOutlines(batch,theme.pixel,cx,cy,angle,scale,document.selection,g.layer);
            if (i!=g.index) continue;
            var poly=node.get("exterior");
            if (editingHull(poly) && (g.layer==null || g.layer==NodeDrawing.Layer.EXTERIOR)) {
                batch.setColor(EditorTheme.ACCENT);
                for(JsonValue v=poly.child; v!=null; v=v.next) {
                    temp.set(v.getFloat("x"),v.getFloat("y")).rotateRad(angle).scl(scale);
                    batch.draw(theme.pixel,cx+temp.x-HANDLE/2f,cy+temp.y-HANDLE/2f,HANDLE,HANDLE);
                }
            }
            if (tool==Tool.POLYGON) {
                batch.setColor(EditorTheme.ACCENT);
                for(int j=0;j<draft.points.size();j++) {
                    var a=draft.points.get(j);
                    var b=j+1<draft.points.size()?draft.points.get(j+1):pointer;
                    temp.set(a).rotateRad(angle).scl(scale);
                    float x=cx+temp.x, y=cy+temp.y;
                    batch.setColor(j==draft.selected ? com.badlogic.gdx.graphics.Color.YELLOW : EditorTheme.ACCENT);
                    batch.draw(theme.pixel,x-HANDLE/2f,y-HANDLE/2f,HANDLE,HANDLE);
                    batch.setColor(EditorTheme.ACCENT);
                    float dx=b==pointer?snap(b.x)-a.x:b.x-a.x,dy=b==pointer?snap(b.y)-a.y:b.y-a.y;
                    if (dx==0 && dy==0) continue;
                    batch.draw(theme.pixel,x,y-1,0,1,Vector2.len(dx,dy)*scale,2,1,1,
                        MathUtils.atan2Deg(dy,dx)+angle*MathUtils.radiansToDegrees,0,0,1,1,false,false);
                }
            }
            if (drawing) {
                float ax=snap(start.x), ay=snap(start.y), bx=snap(pointer.x), by=snap(pointer.y);
                temp.set(Math.min(ax,bx),Math.min(ay,by)).rotateRad(angle).scl(scale);
                batch.setColor(.3f,.8f,1,.55f);
                batch.draw(theme.pixel,cx+temp.x,cy+temp.y,0,0,Math.abs(ax-bx)*scale,Math.abs(ay-by)*scale,
                    1,1,angle*MathUtils.radiansToDegrees,0,0,1,1,false,false);
            }
            batch.setColor(com.badlogic.gdx.graphics.Color.WHITE);
        }
    }
}
