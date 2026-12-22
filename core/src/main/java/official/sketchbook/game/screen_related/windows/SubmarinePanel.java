package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import official.sketchbook.game.serialization.editor.SubmarineEdits;
import official.sketchbook.game.serialization.editor.WallSplit;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import official.sketchbook.game.screen_related.utils.VisualMove;
import official.sketchbook.game.screen_related.utils.RotationHandle;
import official.sketchbook.game.screen_related.utils.ResizeHandles;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing.Layer;
import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Prévia local em pixels, sem instanciar corpos ou componentes do jogo. */
final class SubmarinePanel extends com.badlogic.gdx.scenes.scene2d.ui.Widget {
    private record Section(JsonValue node, NodeDrawing drawing, float x, float y, float radians) {}
    private final ArrayList<Section> sections = new ArrayList<>();
    private final Rectangle bounds = new Rectangle();
    private final Texture pixel;
    private float scale, originX, originY;
    private final Vector2 marker = new Vector2();
    private JsonValue sampled;
    private String sample;
    WallSplit split;
    CableTool cable;
    JsonValue selection;
    Layer filter;

    final HullTool hull = new HullTool();
    private int hullGrid = 1;
    private int objectGrid = 8;

    int grid() { return editingHull() ? hullGrid : objectGrid; }

    private boolean snapping() {
        return Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
    }

    int snapStep() { return snapping() ? grid() : 0; }

    void cycleGrid() {
        int next = switch (grid()) { case 1 -> 4; case 4 -> 8; case 8 -> 16; case 16 -> 1; default -> 1; };
        if (editingHull()) hullGrid = next;
        else objectGrid = next;
    }

    private boolean fit = true;
    private float angle, drawX, drawY;
    private ResizeHandles handles = new ResizeHandles();

    private RotationHandle rotation = new RotationHandle();

    void fit() { fit = true; }

    boolean editingHull() {
        return hull.drawing() || filter == Layer.EXTERIOR || filter == null && selection != null
            && ("exterior".equals(selection.name) || selection.parent != null && "exterior".equals(selection.parent.name));
    }

    SubmarinePanel(Texture pixel, Consumer<JsonValue> select, InspectorWindow inspector) {
        this.pixel = pixel;
        addListener(new InputListener() {
            private JsonValue hit;
            private VisualMove move;
            private ResizeHandles resize;
            private RotationHandle rotating;
            private float startX, startY;
            private boolean dragged, panning;
            private float panX, panY;

            @Override public boolean mouseMoved(InputEvent event, float x, float y) {
                getStage().setScrollFocus(SubmarinePanel.this);
                return true;
            }

            @Override public void exit(InputEvent event, float x, float y, int pointer, Actor to) {
                if (pointer == -1 && getStage() != null && getStage().getScrollFocus() == SubmarinePanel.this)
                    getStage().setScrollFocus(null);
            }

            @Override public boolean scrolled(InputEvent event, float x, float y, float dx, float dy) {
                if (hit != null || panning || scale <= 0) return false;
                float zoom = MathUtils.clamp(scale * (float)Math.pow(1.2,-dy), .01f, 128f);
                originX = x + (originX-x)*zoom/scale;
                originY = y + (originY-y)*zoom/scale;
                scale = zoom;
                return true;
            }

            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (pointer != 0 || scale <= 0 || panning || hit != null) return false;
                if (button == Input.Buttons.MIDDLE ||
                    (button == Input.Buttons.LEFT && Gdx.input.isKeyPressed(Input.Keys.SPACE))) {
                    panning = true;
                    panX = originX-x;
                    panY = originY-y;
                    return true;
                }
                if (!inspector.canEdit()) return false;
                boolean right = button == Input.Buttons.RIGHT;
                if (!right && button != Input.Buttons.LEFT) return false;
                if (cable != null) {
                    if (right) return false;
                    cable.begin(x,y);
                    return true;
                }
                if (split != null) {
                    if (right) return false;
                    moveCut(x,y);
                    return true;
                }
                if (hull.drawing()) {
                    if (right) hull.undo();
                    else for (var section : sections)
                        if (hull.targets(section.node)) hull.add(local(section,x,y),snapStep());
                    return true;
                }
                if (right && !editingHull()) return false;
                resize = right ? null : handles.begin(x+drawX,y+drawY);
                if (!right && resize == null && (hit = rotation.begin(x+drawX,y+drawY)) != null) {
                    rotating = rotation;
                    rotation = new RotationHandle();
                    dragged = true;
                    return true;
                }
                if (resize != null) handles = new ResizeHandles();
                if (resize != null) hit = resize.target();
                else if (!right && (hit = rotation.pivot(x+drawX,y+drawY)) != null) {
                    var node = SubmarineEdits.ancestor(hit,"nodes");
                    angle = hit == node ? 0 : node.getFloat("rotation",0)*MathUtils.degreesToRadians;
                } else hit = pick(x,y,right,inspector);
                if (right) {
                    if (hit != null && hit.parent.size > 3) inspector.edited(SubmarineEdits.removeVertex(hit));
                    hit = null;
                    return true;
                }
                if (hit == null) return false;
                move = resize == null ? new VisualMove(hit, angle, scale) : null;
                startX = x;
                startY = y;
                dragged = false;
                return true;
            }

            @Override public void touchDragged(InputEvent event, float x, float y, int pointer) {
                if (panning) {
                    originX = panX+x;
                    originY = panY+y;
                    return;
                }
                if (cable != null) { cable.drag(x,y); return; }
                if (split != null) { moveCut(x,y); return; }
                if (hit == null || event.isTouchFocusCancel()) return;
                if (rotating != null) {
                    rotating.drag(x+drawX,y+drawY,snapping());
                    inspector.edited(hit);
                    return;
                }
                if (!dragged && Vector2.dst2(x,y,startX,startY) < 9) return;
                dragged = true;
                if (resize != null) resize.apply(x-startX,y-startY,snapStep(),
                    Gdx.input.isKeyPressed(Input.Keys.ALT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.ALT_RIGHT));
                else move.apply(x-startX,y-startY,snapStep());
                inspector.edited(hit);
            }

            @Override public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                if (panning) { panning = false; return; }
                if (cable != null) {
                    cable.release(x,y,event.isTouchFocusCancel() || !inspector.canEdit() ||
                        x < 0 || y < 0 || x > getWidth() || y > getHeight());
                    return;
                }
                if (!dragged && !event.isTouchFocusCancel() && hit != null) {
                    if (filter == Layer.EXTERIOR) inspector.inspect("Hull", hit);
                    else select.accept(hit);
                }
                hit = null;
                move = null;
                rotating = null;
            }
        });
    }

    @Override protected void sizeChanged() {
        super.sizeChanged();
        fit();
    }

    private void moveCut(float x,float y) {
        for (var section : sections)
            if (section.node == split.node) split.point(local(section,x,y),snapStep());
    }

    void build(JsonValue submarine, List<PaletteColor> palette) {
        sampled = null;
        sections.clear();
        if (submarine == null) scale = 0;
        bounds.set(0,0,0,0);
        if (submarine == null || !submarine.has("nodes")) return;
        boolean first = true;
        var point = new Vector2();
        for (var node : submarine.get("nodes")) {
            var drawing = new NodeDrawing();
            drawing.build(split != null && split.node == node ? split.preview : node,filter == Layer.DEVICE,selection);
            drawing.applyPalette(palette);
            var section = new Section(node, drawing, node.getFloat("offset_x", 0), node.getFloat("offset_y", 0),
                node.getFloat("rotation", 0) * MathUtils.degreesToRadians);
            sections.add(section);
            if (node.has("component_list")) for (var device : node.get("component_list")) {
                var data = device.has("trigger_fix_data") ? device.get("trigger_fix_data") : device;
                if (!data.has("offset_x")) continue;
                point.set(data.getFloat("offset_x"),data.getFloat("offset_y",0)).rotateRad(section.radians).add(section.x,section.y);
                if (first) bounds.set(point.x,point.y,0,0);
                else bounds.merge(point);
                first=false;
                if (device.has("weld_points") && device.has("local_orientation")) {
                    var direction = device.get("local_orientation");
                    marker.set(direction.getFloat("x"),direction.getFloat("y")).nor().scl(device.getFloat("dock_radius",20));
                    for (var weld : device.get("weld_points")) {
                        point.set(weld.getFloat("x"),weld.getFloat("y")).scl(official.sketchbook.PhysicsConfiguration.PPM)
                            .add(marker).rotateRad(section.radians).add(section.x,section.y);
                        bounds.merge(point);
                    }
                }
            }
            for (var shape : drawing.shapes) {
                var points = shape.points();
                for (int i = 0; i < points.length; i += 2) {
                    point.set(points[i], points[i+1]).rotateRad(section.radians).add(section.x, section.y);
                    if (first) bounds.set(point.x, point.y, 0, 0);
                    else bounds.merge(point);
                    first = false;
                }
            }
        }
    }

    boolean matchesFilter(JsonValue source) {
        if (filter == null) return true;
        for (var section : sections) for (var shape : section.drawing.shapes) {
            if (shape.layer() == filter && shape.matches(source)) return true;
        }
        return false;
    }

    private Vector2 local(Section section, float x, float y) {
        return new Vector2((x-originX)/scale-section.x, (y-originY)/scale-section.y).rotateRad(-section.radians);
    }

    private JsonValue pick(float x, float y, boolean right, InspectorWindow inspector) {
        if (editingHull()) {
            for (int i = sections.size()-1; i >= 0; i--) {
                var section = sections.get(i);
                var polygon = section.node.get("exterior");
                if (polygon == null) continue;
                int size = polygon.size;
                var vertex = HullTool.pick(polygon,local(section,x,y),scale,!right);
                if (vertex == null) continue;
                angle = section.radians;
                if (size != polygon.size) inspector.edited(vertex);
                return vertex;
            }
            if (right) return null;
        }
        for (int i = sections.size()-1; i >= 0; i--) {
            var section = sections.get(i);
            var point = local(section,x,y);
            angle = section.radians;
            if (filter == null && section.node.has("component_list")) {
                if (selection != null && selection.parent == section.node.get("component_list")
                    && locateSelection(section.node) && point.dst2(marker)*scale*scale <= 49) return selection;
                for (var device : section.node.get("component_list")) {
                    var origin = device.has("trigger_fix_data") ? device.get("trigger_fix_data") : device;
                    if (origin.has("offset_x") && point.dst2(origin.getFloat("offset_x"), origin.getFloat("offset_y",0))
                        * scale * scale <= 49) return device;
                }
            }
            var shapes = section.drawing.shapes;
            for (int j = shapes.size()-1; j >= 0; j--) {
                var shape = shapes.get(j);
                if (filter != null && filter != shape.layer()) continue;
                if (shape.layer() == Layer.IMAGE && shape.image() == null && filter == null) continue;
                if (!Intersector.isPointInPolygon(shape.points(), 0, shape.points().length, point.x, point.y)) continue;
                if (shape.image() != null) sample(shape.source(), point);
                angle += RotationHandle.parentDegrees(shape.source()) * MathUtils.degreesToRadians;
                return shape.source();
            }
        }
        return null;
    }

    private static JsonValue dock(JsonValue selection) {
        var device = SubmarineEdits.ancestor(selection,"component_list");
        return device != null && device.has("weld_points") && device.has("local_orientation") ? device : null;
    }

    String heading(JsonValue selected) {
        if (cable != null) return cable.hint();
        if (hull.drawing()) return hull.hint();
        var port = dock(selected);
        if (port != null) return "Dock radius   " + port.getFloat("dock_radius",20) + " px";
        if (editingHull() && selected != null && selected.parent != null) {
            if ("exterior".equals(selected.parent.name))
                return "Arrows: move    Del: remove";
            if ("exterior".equals(selected.name))
                return "Green: resize   Blue: edit   Edge: add";
        }
        if (RotationHandle.data(selected) != null)
            return "Shift snap   Alt center   " + Math.round(RotationHandle.degrees(selected)*10)/10f + " deg";
        if (editingHull()) return "Drag point   Edge: add   RMB: delete";
        return sampled != null && sampled == selected ? sample : "Pan: middle drag or Space + drag";
    }

    // A imagem é lida apenas no clique. A textura compartilhada continua sob controle do jogo.
    private void sample(JsonValue image, Vector2 local) {
        sampled = image;
        var part = official.sketchbook.game.serialization.editor.SubmarineEdits.ancestor(image,"part_list");
        if (part != null) local.sub(part.getFloat("offset_x",0), part.getFloat("offset_y",0))
            .rotateDeg(-part.getFloat("rotation",0));
        local.sub(image.getFloat("offset_x", 0), image.getFloat("offset_y", 0))
            .rotateDeg(-image.getFloat("rotation", 0));
        float u = .5f + local.x/image.getFloat("width");
        float v = .5f - local.y/image.getFloat("height");
        try {
            var pixels = new Pixmap(BlueprintImages.resolve(image.getString("asset")));
            try {
                int w = image.getInt("src_width", pixels.getWidth()), h = image.getInt("src_height", pixels.getHeight());
                int x = image.getInt("src_x",0) + MathUtils.clamp((int)(u*w),0,w-1);
                int y = image.getInt("src_y",0) + MathUtils.clamp((int)(v*h),0,h-1);
                int rgba = pixels.getPixel(x, y);
                sample = "Outline    (" + x + ", " + y + ")    RGB  " + (rgba >>> 24) + ", "
                    + (rgba >>> 16 & 255) + ", " + (rgba >>> 8 & 255) + "    A  " + (rgba & 255);
            } finally {
                pixels.dispose();
            }
        } catch (RuntimeException error) {
            sample = "Outline    Image unavailable";
        }
    }

    @Override public void draw(Batch batch, float alpha) {
        handles.clear();
        rotation.clear();
        // Tables sem transformação deslocam o ator apenas durante o desenho.
        drawX = getX();
        drawY = getY();
        if (getWidth() < 32 || getHeight() < 32 || sections.isEmpty()) return;
        if (fit || scale <= 0) {
            fit = false;
            scale = Math.min((getWidth()-32)/Math.max(1, bounds.width), (getHeight()-32)/Math.max(1, bounds.height));
            originX = getWidth()/2 - (bounds.x + bounds.width/2)*scale;
            originY = getHeight()/2 - (bounds.y + bounds.height/2)*scale;
        }
        if (scale <= 0 || !Float.isFinite(originX) || !Float.isFinite(originY)) return;
        batch.flush();
        if (!clipBegin()) return;
        float old = batch.getPackedColor();
        batch.setColor(.10f, .115f, .135f, 1);
        batch.draw(pixel, getX(), getY(), getWidth(), getHeight());
        batch.setColor(.16f, .18f, .21f, 1);
        float step = grid()*scale;
        while (step < 6) step *= 2;
        for (float x = (originX%step+step)%step; x < getWidth(); x += step)
            batch.draw(pixel, getX()+x, getY(), 1, getHeight());
        for (float y = (originY%step+step)%step; y < getHeight(); y += step)
            batch.draw(pixel, getX(), getY()+y, getWidth(), 1);
        for (var section : sections) {
            float x = getX()+originX+section.x*scale, y = getY()+originY+section.y*scale;
            var drawing = section.drawing;
            drawing.drawPreview(batch,pixel,x,y,section.radians,scale,filter,selection);
            if (split != null) {
                if (section.node == split.node) {
                    drawing.drawOutlines(batch,pixel,x,y,section.radians,scale,split.first,split.second,filter);
                }
                continue;
            }
            drawing.drawOutlines(batch, pixel, x, y, section.radians, scale, selection, filter);
            var port = dock(selection);
            if (port != null && port.parent == section.node.get("component_list"))
                dockRays(batch,port,x,y,section.radians);
            if (editingHull() && section.node.has("exterior")) {
                batch.setColor(.6f,.85f,1,1);
                for (var vertex : section.node.get("exterior")) {
                    marker.set(vertex.getFloat("x"),vertex.getFloat("y")).rotateRad(section.radians).scl(scale).add(x,y);
                    batch.draw(pixel,marker.x-3,marker.y-3,6,6);
                }
            }
            if (section.node.has("component_list")) {
                batch.setColor(1,.63f,.3f,filter == null || filter == Layer.DEVICE ? 1 : .35f);
                for (var device : section.node.get("component_list")) {
                    var origin = device.has("trigger_fix_data") ? device.get("trigger_fix_data") : device;
                    if (!origin.has("offset_x")) continue;
                    String type = device.getString("__type","");
                    if ("vehicle_button".equals(type) || "vehicle_lever".equals(type)) continue;
                    marker.set(origin.getFloat("offset_x"),origin.getFloat("offset_y",0)).rotateRad(section.radians).scl(scale).add(x,y);
                    batch.draw(pixel,marker.x-3,marker.y-3,6,6);
                }
            }
            if (cable != null) {
                cable.layout(section.node,x-getX(),y-getY(),section.radians,scale);
                continue;
            }
            if (hull.targets(section.node)) hull.draw(batch,pixel,x,y,section.radians,scale);
            for (var shape : drawing.shapes) {
                if (editingHull() && (hull.drawing() || selection != shape.source())) continue;
                if (filter != null && filter != shape.layer()) continue;
                if (shape.matches(selection)) {
                    handles.draw(batch,pixel,shape,x,y,section.radians,scale);
                }
            }
            if (!hull.drawing() && (filter == null || selection != null && matchesFilter(selection))) rotation.draw(batch,pixel,selection,section.node,x,y,section.radians,scale);
            if (locateSelection(section.node)) {
                marker.rotateRad(section.radians).scl(scale).add(x, y);
                if (marker.x < getX() || marker.x > getX()+getWidth()
                    || marker.y < getY() || marker.y > getY()+getHeight()) continue;
                batch.setColor(1, .8f, 0, 1);
                batch.draw(pixel, marker.x-5, marker.y-5, 10, 10);
                batch.setColor(.1f,.12f,.15f,1);
                batch.draw(pixel, marker.x-2, marker.y-2, 4, 4);
            }
        }
        if (cable != null) cable.draw(batch,pixel,getX(),getY());
        batch.setPackedColor(old);
        batch.flush();
        clipEnd();
    }

    private void dockRays(Batch batch,JsonValue port,float x,float y,float angle) {
        var direction = port.get("local_orientation");
        float degrees = angle*MathUtils.radiansToDegrees + MathUtils.atan2Deg(direction.getFloat("y"),direction.getFloat("x"));
        float length = port.getFloat("dock_radius",20)*scale;
        for (var point : port.get("weld_points")) {
            marker.set(point.getFloat("x"),point.getFloat("y")).scl(official.sketchbook.PhysicsConfiguration.PPM)
                .rotateRad(angle).scl(scale).add(x,y);
            batch.setColor(1,.84f,.22f,1);
            batch.draw(pixel,marker.x,marker.y-1,0,1,length,2,1,1,degrees,0,0,1,1,false,false);
            batch.draw(pixel,marker.x-3,marker.y-3,6,6);
            batch.draw(pixel,marker.x+MathUtils.cosDeg(degrees)*length-2,
                marker.y+MathUtils.sinDeg(degrees)*length-2,4,4);
        }
    }

    private boolean locateSelection(JsonValue node) {
        if (selection == null || selection.parent == null || selection.parent.parent != node) return false;
        if (selection.parent == node.get("exterior") && (filter == null || filter == Layer.EXTERIOR)) {
            marker.set(selection.getFloat("x"), selection.getFloat("y"));
            return true;
        }
        if (selection.parent != node.get("component_list") || filter != null) return false;
        var origin = selection.has("trigger_fix_data") ? selection.get("trigger_fix_data") : selection;
        if (!origin.has("offset_x") || !origin.has("offset_y")) return false;
        marker.set(origin.getFloat("offset_x"), origin.getFloat("offset_y"));
        return true;
    }
}
