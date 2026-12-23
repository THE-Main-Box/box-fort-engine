package official.sketchbook.game.world_gen.serialization.inventory;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

public class SensorProfile implements EmbeddedSaveData {
    public static final class RGB implements EmbeddedSaveData {
        @SaveField public int red, green, blue;
        public RGB() {}
        public RGB(int r, int g, int b) { red = r; green = g; blue = b; }
        public int packed() { return red << 16 | green << 8 | blue; }
        void validate() {
            if (red < 0 || green < 0 || blue < 0 || red > 255 || green > 255 || blue > 255)
                throw new IllegalArgumentException("Invalid RGB");
        }
    }

    @SaveField(value = "origin_x_m", required = false) public float originX;
    @SaveField(value = "origin_y_m", required = false) public float originY;
    @SaveField("range_m") public float range = 4;
    @SaveField("arc_degrees") public float arc = 360;
    @SaveField("offset_degrees") public float offset;
    @SaveField(value = "effect_rgb", required = false) public RGB effect = new RGB(66, 225, 255);
    @SaveField(value = "opacity", required = false) public float opacity = .65f;
    @SaveField(value = "player_rgb", required = false) public RGB player = new RGB(255, 255, 255);
    @SaveField public RGB structure = new RGB(79, 169, 255);
    @SaveField public RGB movable = new RGB(100, 240, 161);
    @SaveField public RGB entity = new RGB(255, 103, 100);

    public void validate() {
        if (!(range > 0 && range <= 1000 && arc > 0 && arc <= 360 && opacity >= 0 && opacity <= 1)
            || !Float.isFinite(offset) || !Float.isFinite(originX) || !Float.isFinite(originY))
            throw new IllegalArgumentException("Invalid sensor range, arc or opacity");
        effect.validate();
        player.validate();
        structure.validate();
        movable.validate();
        entity.validate();
    }
}
