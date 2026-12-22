package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.game.serialization.editor.SubmarineEdits;

import java.util.ArrayList;
import java.util.function.BiConsumer;

/** Coordenadas locais do painel. O cabo só altera os dados após a escolha da entrada. */
final class CableTool {
    private static final class Pin {
        final JsonValue device;
        final boolean output, input;
        final Vector2 point = new Vector2();

        Pin(JsonValue device) {
            this.device = device;
            output = SubmarinePartsWindow.isTrigger(device);
            input = !SubmarineEdits.inputs(device).isEmpty();
        }
    }

    private record Wire(Pin from, Pin to) {}
    private final ArrayList<Wire> wires = new ArrayList<>();
    private final ArrayList<Pin> pins = new ArrayList<>();
    private final Vector2 cursor = new Vector2();
    private final BiConsumer<JsonValue,JsonValue> choose;
    private Pin preferred, source, target;

    CableTool(JsonValue submarine, JsonValue selected, BiConsumer<JsonValue,JsonValue> choose) {
        this.choose = choose;
        var component = SubmarineEdits.ancestor(selected,"component_list");
        for (var node : submarine.get("nodes")) {
            if (!node.has("component_list")) continue;
            var byId = new java.util.HashMap<String,Pin>();
            for (var device : node.get("component_list")) {
                var pin = new Pin(device);
                if (!pin.input && !pin.output) continue;
                pins.add(pin);
                byId.put(device.getString("id"),pin);
                if (device == component && pin.output) preferred = pin;
            }
            if (!node.has("wiring") || !node.get("wiring").has("wirings")) continue;
            for (var link : node.get("wiring").get("wirings")) {
                var from = byId.get(link.getString("triggerer_id",""));
                if (from == null || !link.has("target_ids")) continue;
                for (var id : link.get("target_ids")) {
                    var to = byId.get(id.asString());
                    if (to != null) wires.add(new Wire(from,to));
                }
            }
        }
    }

    void layout(JsonValue node, float x, float y, float radians, float scale) {
        for (var pin : pins) if (pin.device.parent.parent == node) {
            var origin = SubmarineEdits.origin(pin.device);
            pin.point.set(origin.getFloat("offset_x",0),origin.getFloat("offset_y",0))
                .rotateRad(radians).scl(scale).add(x,y);
        }
    }

    private boolean accepts(Pin pin) {
        return pin.input && pin != source && source.device.parent == pin.device.parent;
    }

    private Pin nearest(float x, float y) {
        Pin result = null;
        float best = 16*16;
        for (var pin : pins) {
            if (source == null ? !pin.output : !accepts(pin)) continue;
            float distance = pin.point.dst2(x,y);
            if (distance < best || distance == best && pin == preferred) {
                best = distance;
                result = pin;
            }
        }
        return result;
    }

    void begin(float x, float y) {
        source = nearest(x,y);
        cursor.set(x,y);
    }

    void drag(float x, float y) {
        if (source == null) return;
        cursor.set(x,y);
        target = nearest(x,y);
    }

    void release(float x, float y, boolean cancel) {
        if (source == null) return;
        var from = source;
        var to = cancel ? null : nearest(x,y);
        source = target = null;
        if (to != null) choose.accept(from.device,to.device);
    }

    String hint() {
        if (source == null) return "Drag from orange to cyan";
        return target == null ? "Drop on a cyan input" : target.device.getString("id");
    }

    void draw(Batch batch, Texture pixel, float x, float y) {
        batch.setColor(.24f,.68f,.8f,.85f);
        for (var wire : wires)
            if (source == null || source == wire.from) line(batch,pixel,x,y,wire.from.point,wire.to.point,2);
        if (source != null) {
            batch.setColor(target == null ? Color.ORANGE : Color.GREEN);
            line(batch,pixel,x,y,source.point,target == null ? cursor : target.point,3);
        }
        for (var pin : pins) {
            if (source != null && pin != source && !accepts(pin)) continue;
            float px = x + pin.point.x, py = y + pin.point.y;
            batch.setColor(pin == target || pin == source || source == null && pin == preferred ? Color.WHITE : Color.BLACK);
            batch.draw(pixel,px-8,py-8,16,16);
            batch.setColor(pin.input ? Color.CYAN : Color.ORANGE);
            batch.draw(pixel,px-6,py-6,12,12);
            if (pin.output && (source == null || source == pin)) {
                batch.setColor(Color.ORANGE);
                batch.draw(pixel,px-4,py-4,8,8);
            }
        }
    }

    private void line(Batch batch, Texture pixel, float x, float y, Vector2 a, Vector2 b, float width) {
        batch.draw(pixel,x+a.x,y+a.y-width/2,0,width/2,a.dst(b),width,1,1,
            MathUtils.atan2Deg(b.y-a.y,b.x-a.x),0,0,1,1,false,false);
    }
}
