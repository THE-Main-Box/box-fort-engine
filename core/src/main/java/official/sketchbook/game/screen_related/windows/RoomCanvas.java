package official.sketchbook.game.screen_related.windows;

import official.sketchbook.game.serialization.editor.tiles.TileEditor;
import com.badlogic.gdx.Gdx;
import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.scenes.scene2d.*;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;
import official.sketchbook.game.serialization.editor.RoomScene;
import java.util.*;

import static official.sketchbook.game.util.constants.WorldConstants.PlayerConstants.*;
import static official.sketchbook.game.util.path.GameAssetsPaths.EntitiesAssetsPaths.PLAYER_SHEET_PATH;

final class RoomCanvas extends com.badlogic.gdx.scenes.scene2d.ui.Widget {
    private final Texture pixel;
    private final InspectorWindow inspector;
    private final TilePreview preview;
    private final Vector2 point = new Vector2();
    private final Map<JsonValue,NodeDrawing> nodes = new IdentityHashMap<>();
    private final Map<JsonValue,Rectangle> bounds = new IdentityHashMap<>();
    private List<JsonValue> objects = List.of();
    RoomScene scene;
    JsonValue selected;
    java.util.function.IntConsumer resizeBrush;
    final TileEditor editor=new TileEditor();
    int layer;
    boolean solo;
    private int hoverX=-1,hoverY=-1;
    boolean painting;
    private float zoom, ox, oy, lastX, lastY, grabX, grabY;
    private boolean pan, drag, stroke, moved;


    private boolean resizing;
    private float initialWidth,initialHeight,initialScale,initialSpan;

    private boolean canResize(JsonValue obj) {
        return obj!=null && (obj.has("target_room") || obj.has("submarine") || obj.has("player"));
    }

    private boolean startResize(float x,float y) {
        if (!canResize(selected)) return false;
        var box=bounds.get(selected);
        if (box==null || Math.abs((box.x+box.width-x)*zoom)>5 || Math.abs((box.y+box.height-y)*zoom)>5)
            return false;
        var target=selected.has("player")?selected.get("player"):selected;
        initialScale=target.getFloat("scale",1);
        initialWidth=target.getFloat("width",0);
        initialHeight=target.getFloat("height",0);
        initialSpan=Math.max(1,Math.max(box.width,box.height));
        grabX=x;
        grabY=y;
        moved=false;
        return true;
    }

    private void resizeSelected(float x,float y) {
        float dx=x-grabX,dy=y-grabY;
        if (selected.has("submarine")) {
            float delta=Math.abs(dx)>Math.abs(dy)?dx:dy;
            selected.get("scale").set(Math.max(.01f,initialScale*(1+delta/initialSpan)),null);
        } else if (selected.has("player")) {
            var player=selected.get("player");
            player.get("width").set(Math.max(1,initialWidth+2*dx/initialScale),null);
            player.get("height").set(Math.max(1,initialHeight+2*dy/initialScale),null);
        } else {
            selected.get("width").set(MathUtils.clamp(initialWidth+dx,1,scene.width*scene.tile-px(selected)),null);
            selected.get("height").set(MathUtils.clamp(initialHeight+dy,1,scene.height*scene.tile-py(selected)),null);
        }
    }

    RoomCanvas(Texture pixel, InspectorWindow inspector) {
        preview=new TilePreview(this,pixel);
        this.pixel = pixel;
        this.inspector = inspector;
        addListener(new InputListener() {
            @Override public boolean mouseMoved(InputEvent e,float x,float y) {
                hover(x,y);
                getStage().setScrollFocus(RoomCanvas.this);
                return true;
            }
            @Override public void exit(InputEvent e,float x,float y,int pointer,Actor to) {
                hoverX=-1;
                if (getStage()!=null && getStage().getScrollFocus()==RoomCanvas.this) getStage().setScrollFocus(null);
            }
            @Override public boolean scrolled(InputEvent e,float x,float y,float dx,float dy) {
                if (painting && editor.usesSize() && (Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
                    || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT))) {
                    resizeBrush.accept(-(int)Math.signum(dy));
                    hover(x,y);
                    return true;
                }
                float wx = worldX(x), wy = worldY(y);
                zoom = MathUtils.clamp(zoom * (float)Math.pow(1.2,-dy),.015f,64);
                ox = x-wx*zoom;
                oy = y-wy*zoom;
                hover(x,y);
                return true;
            }
            @Override public boolean touchDown(InputEvent e,float x,float y,int pointer,int button) {
                if (zoom <= 0 || stroke || drag || pan || !inspector.canEdit()) return false;
                lastX=x; lastY=y;
                pan = button == Input.Buttons.MIDDLE || button == Input.Buttons.RIGHT;
                if (pan) return true;
                if (painting) {
                    stroke = true;
                    hover(x,y);
                    editor.begin(hoverX,hoverY);
                } else {
                    if (startResize(worldX(x),worldY(y))) { resizing=drag=true; return true; }
                    selected = hitObject(worldX(x),worldY(y));
                    if (selected != null) {
                        if (selected.has("submarine") && (Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT)
                            || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT))) {
                            inspector.inspect("Component",pickComponent(selected,worldX(x),worldY(y)));
                            return true;
                        }
                        moved=false;
                        grabX=worldX(x)-px(selected);
                        grabY=worldY(y)-py(selected);
                        drag=true;
                    }
                    inspector.inspect(selected==null ? "Room" : "Transform", selected==null ? scene.room : selected);
                }
                return true;
            }
            @Override public void touchDragged(InputEvent e,float x,float y,int pointer) {
                if (pan) { ox+=x-lastX; oy+=y-lastY; hover(x,y); }
                else if (stroke) { hover(x,y); editor.drag(hoverX,hoverY); }
                else if (drag) {
                    moved=true;
                    if (resizing) resizeSelected(worldX(x),worldY(y));
                    else position(selected,worldX(x)-grabX,worldY(y)-grabY);
                }
                lastX=x; lastY=y;
            }
            @Override public void touchUp(InputEvent e,float x,float y,int pointer,int button) {
                if (stroke && editor.end()) tilesChanged();
                if (drag && moved) inspector.edited(selected);
                stroke=pan=drag=resizing=false;
            }
        });
    }

    void tilesChanged() {
        preview.bind(scene);
        inspector.markDirty();
    }

    void bind(RoomScene next) {
        if (scene != next) {
            scene = next;
            selected = null;
            painting = false;
            layer=0;
            solo=false;
            editor.reset();
            fit();
        }
        nodes.values().forEach(NodeDrawing::dispose);
        nodes.clear();
        bounds.clear();
        preview.bind(scene);
        objects = scene == null ? List.of() : scene.objects();
        for (var obj : objects) if (obj.has("submarine")) {
            var palette=new ArrayList<PaletteColor>();
            if (obj.get("submarine").has("palette")) for (var raw:obj.get("submarine").get("palette")) {
                var entry=new PaletteColor();
                entry.load(SaveDataJson.fromTree(raw));
                palette.add(entry);
            }
            for (var node : obj.get("submarine").get("nodes")) {
                var drawing = new NodeDrawing();
                drawing.build(node);
                drawing.applyPalette(palette);
                nodes.put(node,drawing);
            }
        }
        if (selected!=null && !objects.contains(selected)) selected = null;
    }

    private JsonValue pendingFocus;

    void focus(JsonValue obj) {
        var box=bounds.get(obj);
        if (box==null || getWidth()<2 || getHeight()<2) {
            pendingFocus=obj;
            return;
        }
        pendingFocus=null;
        zoom=MathUtils.clamp(.55f*Math.min(getWidth()/box.width,getHeight()/box.height),.015f,8);
        ox=getWidth()/2-(box.x+box.width/2)*zoom;
        oy=getHeight()/2-(box.y+box.height/2)*zoom;
    }

    @Override protected void sizeChanged() {
        super.sizeChanged();
        fit();
    }

    void fit() { zoom=0; }
    private float worldX(float x) { return (x-ox)/zoom; }
    private float worldY(float y) { return (y-oy)/zoom; }
    float centerX() { return zoom>0 ? worldX(getWidth()/2) : scene.width*scene.tile*.5f; }
    float centerY() { return zoom>0 ? worldY(getHeight()/2) : scene.height*scene.tile*.5f; }
    private float px(JsonValue v) { return v.getFloat(v.has("submarine") ? "spawn_x":"x"); }
    private float py(JsonValue v) { return v.getFloat(v.has("submarine") ? "spawn_y":"y"); }

    void position(JsonValue v,float x,float y) {
        float w=v.getFloat("width",0), h=v.getFloat("height",0);
        v.get(v.has("submarine") ? "spawn_x":"x").set(MathUtils.clamp(x,0,scene.width*scene.tile-Math.max(.01f,w)),null);
        v.get(v.has("submarine") ? "spawn_y":"y").set(MathUtils.clamp(y,0,scene.height*scene.tile-Math.max(.01f,h)),null);
        if (v.has("spawn_point")) v.get("spawn_point").set("");
    }

    private JsonValue pickComponent(JsonValue obj,float x,float y) {
        float scale=obj.getFloat("scale",1);
        for (var node:obj.get("submarine").get("nodes")) {
            point.set((x-px(obj))/scale-node.getFloat("offset_x",0),
                (y-py(obj))/scale-node.getFloat("offset_y",0)).rotateDeg(-node.getFloat("rotation",0));
            if (node.has("component_list")) for (var component:node.get("component_list")) {
                var origin=component.has("trigger_fix_data") ? component.get("trigger_fix_data") : component;
                if (origin.has("offset_x") && point.dst(origin.getFloat("offset_x"),origin.getFloat("offset_y",0))*zoom*scale<=6)
                    return component;
            }
            var shapes=nodes.get(node).shapes;
            for (int i=shapes.size()-1;i>=0;i--) {
                var shape=shapes.get(i);
                var vertices=shape.points();
                if (Intersector.isPointInPolygon(vertices,0,vertices.length,point.x,point.y)) return shape.source();
            }
        }
        return obj.get("submarine");
    }

    private JsonValue hitObject(float x,float y) {
        JsonValue best=null;
        float area=Float.MAX_VALUE;
        for (var obj : objects) {
            var b=bounds.get(obj);
            if (b!=null && b.contains(x,y) && b.area()<=area) { best=obj; area=b.area(); }
        }
        return best;
    }

    private void hover(float x,float y) {
        if (scene==null || zoom<=0) return;
        hoverX=MathUtils.floor(worldX(x)*scene.cells[layer][0].length/(scene.tile*scene.width));
        hoverY=MathUtils.floor(worldY(y)/scene.tile);
    }

    private void outline(Batch batch, TileEditor.Area area,float x,float y,float w,float h, Color color) {
        if (area==null) return;
        float l=x+area.x()*w,b=y+area.y()*h;
        float width=area.width()*w,height=area.height()*h;
        batch.setColor(color.r,color.g,color.b,.18f);
        batch.draw(pixel,l,b,width,height);
        batch.setColor(color);
        batch.draw(pixel,l,b,width,1);
        batch.draw(pixel,l,b+height,width,1);
        batch.draw(pixel,l,b,1,height);
        batch.draw(pixel,l+width,b,1,height);
    }

    @Override public void draw(Batch batch,float alpha) {
        if (scene==null || getWidth()<2 || getHeight()<2) return;
        if (zoom==0) {
            zoom=.94f*Math.min(getWidth()/(scene.width*scene.tile),getHeight()/(scene.height*scene.tile));
            ox=(getWidth()-scene.width*scene.tile*zoom)/2;
            oy=(getHeight()-scene.height*scene.tile*zoom)/2;
        }
        batch.flush();
        if (!clipBegin()) return;
        float old=batch.getPackedColor();
        float x=getX()+ox,y=getY()+oy,unit=scene.tile*zoom;
        batch.setColor(.048f,.087f,.127f,1);
        batch.draw(pixel,x,y,scene.width*unit,scene.height*unit);
        for (int z=0;z<scene.cells.length;z++) if (!solo || z==layer) preview.drawLayer(batch,z,x,y,unit,ox,oy);
        float step=unit*scene.width/scene.cells[layer][0].length;
        if (unit>=9) {
            batch.setColor(.64f,.82f,1,.12f);
            for (int i=Math.max(0,(int)(-ox/step));i<=scene.cells[layer][0].length && i*step<getWidth()-ox;i++)
                batch.draw(pixel,x+i*step,y,1,scene.height*unit);
            for (int i=Math.max(0,(int)(-oy/unit));i<=scene.height && i*unit<getHeight()-oy;i++)
                batch.draw(pixel,x,y+i*unit,scene.width*unit,1);
        }
        for (var obj : objects) drawObject(batch,obj,x,y);
        if (painting) {
            outline(batch,editor.selection(),x,y,step,unit,Color.GOLD);
            if (stroke && editor.tool()==TileEditor.Tool.LINE && hoverX>=0) {
                float dx=(hoverX-editor.lineStartX())*step,dy=(hoverY-editor.lineStartY())*unit;
                batch.setColor(Color.CYAN);
                batch.draw(pixel,x+(editor.lineStartX()+.5f)*step,y+(editor.lineStartY()+.5f)*unit,
                    0,0,Vector2.len(dx,dy),2,1,1,MathUtils.atan2Deg(dy,dx),0,0,1,1,false,false);
            }
            if (hoverX>=0 && hoverX<scene.cells[layer][0].length && hoverY>=0 && hoverY<scene.height)
                outline(batch,editor.preview(hoverX,hoverY),x,y,step,unit,Color.CYAN);
        }
        batch.setPackedColor(old);
        batch.flush();
        clipEnd();
        if (pendingFocus!=null && pendingFocus==selected) focus(selected);
        else pendingFocus=null;
    }

    private void drawObject(Batch batch,JsonValue v,float x,float y) {
        float cx=px(v),cy=py(v);
        if (!v.getString("spawn_point","").isBlank()) for (var p:scene.room.get("spawn_points"))
            if (p.getString("id").equals(v.getString("spawn_point"))) {cx=px(p); cy=py(p);}
        var box=bounds.computeIfAbsent(v,k->new Rectangle());
        float min=6/zoom;
        box.set(cx-min,cy-min,2*min,2*min);
        if (v.has("submarine")) {
            float scale=v.getFloat("scale",1);
            for (var n:v.get("submarine").get("nodes")) {
                var drawing=nodes.get(n);
                if (drawing==null) continue;
                float nx=cx+n.getFloat("offset_x",0)*scale,ny=cy+n.getFloat("offset_y",0)*scale;
                float angle=n.getFloat("rotation",0)*MathUtils.degreesToRadians;
                drawing.drawPreview(batch,pixel,x+nx*zoom,y+ny*zoom,angle,zoom*scale,null,inspector.selection());
                var b=drawing.bounds;
                for (int i=0;i<4;i++) box.merge(point.set(b.x+(i%2)*b.width,b.y+(i/2)*b.height).scl(scale).rotateRad(angle).add(nx,ny));
            }
        } else if (v.has("player")) {
            float scale=v.get("player").getFloat("scale",1);
            float width=v.get("player").getFloat("width",WIDTH)*scale;
            float height=v.get("player").getFloat("height",HEIGHT)*scale;
            var tex=BlueprintImages.get(PLAYER_SHEET_PATH);
            batch.setColor(Color.WHITE);
            if (tex!=null) {
                int w=tex.getWidth()/5,h=tex.getHeight()/4;
                float spriteWidth=w*scale, spriteHeight=h*scale;
                float drop=v.get("player").getFloat("sprite_drop_px",SPRITE_DROP_PX);
                batch.draw(tex,x+(cx-spriteWidth/2)*zoom,y+(cy-height/2-drop)*zoom,spriteWidth*zoom,spriteHeight*zoom,
                    0,0,w,h,v.get("player").getBoolean("mirror_x",false),v.get("player").getBoolean("mirror_y",false));
            }
            box.merge(cx-width/2,cy-height/2).merge(cx+width/2,cy+height/2);
        } else {
            boolean exit=v.has("target_room");
            if (exit) box.set(cx,cy,v.getFloat("width"),v.getFloat("height"));
            batch.setColor(exit ? Color.CYAN : Color.GOLD);
            batch.draw(pixel,x+cx*zoom-3,y+cy*zoom-3,6,6);
        }
        if (selected==v || !v.has("player") && !v.has("submarine")) {
            batch.setColor(selected==v ? Color.GOLD:Color.CYAN);
            float l=x+box.x*zoom,b=y+box.y*zoom,w=box.width*zoom,h=box.height*zoom;
            batch.draw(pixel,l,b,w,1); batch.draw(pixel,l,b+h,w,1);
            batch.draw(pixel,l,b,1,h); batch.draw(pixel,l+w,b,1,h);
            if (!painting && v==selected && canResize(v)) {
                batch.setColor(Color.BLACK);
                batch.draw(pixel,l+w-5,b+h-5,10,10);
                batch.setColor(Color.CYAN);
                batch.draw(pixel,l+w-3,b+h-3,6,6);
            }
        }
    }
}
