package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing.Layer;
import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Prévia local em pixels, sem instanciar corpos ou componentes do jogo. */
final class SubmarinePanel extends Actor {
    private record Section(JsonValue node, NodeDrawing drawing, float x, float y, float radians) {}
    private final ArrayList<Section> sections = new ArrayList<>();
    private final Rectangle bounds = new Rectangle();
    private final Texture pixel;
    private float scale, originX, originY;
    private final Vector2 marker = new Vector2();
    private JsonValue sampled;
    private String sample;
    JsonValue selection;
    Layer filter;

    SubmarinePanel(Texture pixel, Consumer<JsonValue> select) {
        this.pixel = pixel;
        addListener(new ClickListener() {
            @Override public void clicked(InputEvent event, float x, float y) {
                var hit = pick(x, y);
                if (hit != null) select.accept(hit);
            }
        });
    }

    void build(JsonValue submarine, List<PaletteColor> palette) {
        sampled = null;
        sections.clear();
        scale = 0;
        if (submarine == null || !submarine.has("nodes")) return;
        boolean first = true;
        var point = new Vector2();
        for (var node : submarine.get("nodes")) {
            var drawing = new NodeDrawing();
            drawing.build(node);
            drawing.applyPalette(palette);
            var section = new Section(node, drawing, node.getFloat("offset_x", 0), node.getFloat("offset_y", 0),
                node.getFloat("rotation", 0) * MathUtils.degreesToRadians);
            sections.add(section);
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

    private JsonValue pick(float x, float y) {
        if (scale <= 0) return null;
        var point = new Vector2();
        for (int i = sections.size()-1; i >= 0; i--) {
            var section = sections.get(i);
            point.set((x-originX)/scale - section.x, (y-originY)/scale - section.y).rotateRad(-section.radians);
            var shapes = section.drawing.shapes;
            for (int j = shapes.size()-1; j >= 0; j--) {
                var shape = shapes.get(j);
                if (filter != null && filter != shape.layer()) continue;
                if (shape.layer() == Layer.IMAGE && shape.image() == null && filter == null) continue;
                if (!Intersector.isPointInPolygon(shape.points(), 0, shape.points().length, point.x, point.y)) continue;
                if (shape.image() != null) sample(shape.source(), point);
                return shape.source();
            }
        }
        return null;
    }

    String heading(JsonValue selected) {
        return sampled != null && sampled == selected ? sample : "Outline";
    }

    // A imagem é lida apenas no clique. A textura compartilhada continua sob controle do jogo.
    private void sample(JsonValue image, Vector2 local) {
        sampled = image;
        local.sub(image.getFloat("offset_x", 0), image.getFloat("offset_y", 0))
            .rotateDeg(-image.getFloat("rotation", 0));
        float u = .5f + local.x/image.getFloat("width");
        float v = .5f - local.y/image.getFloat("height");
        try {
            var pixels = new Pixmap(BlueprintImages.resolve(image.getString("asset")));
            try {
                int x = MathUtils.clamp((int)(u*pixels.getWidth()), 0, pixels.getWidth()-1);
                int y = MathUtils.clamp((int)(v*pixels.getHeight()), 0, pixels.getHeight()-1);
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
        if (getWidth() < 32 || getHeight() < 32 || sections.isEmpty()) return;
        scale = Math.min((getWidth()-32)/Math.max(1, bounds.width), (getHeight()-32)/Math.max(1, bounds.height));
        originX = getWidth()/2 - (bounds.x + bounds.width/2)*scale;
        originY = getHeight()/2 - (bounds.y + bounds.height/2)*scale;
        if (scale <= 0 || !Float.isFinite(originX) || !Float.isFinite(originY)) return;
        float old = batch.getPackedColor();
        batch.setColor(.10f, .115f, .135f, 1);
        batch.draw(pixel, getX(), getY(), getWidth(), getHeight());
        batch.setColor(.16f, .18f, .21f, 1);
        float step = 16*scale;
        while (step < 18) step *= 2;
        for (float x = (originX%step+step)%step; x < getWidth(); x += step)
            batch.draw(pixel, getX()+x, getY(), 1, getHeight());
        for (float y = (originY%step+step)%step; y < getHeight(); y += step)
            batch.draw(pixel, getX(), getY()+y, getWidth(), 1);
        for (var section : sections) {
            float x = getX()+originX+section.x*scale, y = getY()+originY+section.y*scale;
            var drawing = section.drawing;
            if (filter != Layer.IMAGE) drawing.draw(batch, pixel, x, y, section.radians, scale, filter);
            if (filter == null || filter == Layer.IMAGE) drawing.drawImages(batch, x, y, section.radians, scale);
            drawing.drawOutlines(batch, pixel, x, y, section.radians, scale, selection, filter);
            if (locateSelection(section.node)) {
                marker.rotateRad(section.radians).scl(scale).add(x, y);
                if (marker.x < getX() || marker.x > getX()+getWidth()
                    || marker.y < getY() || marker.y > getY()+getHeight()) continue;
                batch.setColor(1, .8f, 0, 1);
                batch.draw(pixel, marker.x-4, marker.y-4, 8, 8);
            }
        }
        batch.setPackedColor(old);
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
