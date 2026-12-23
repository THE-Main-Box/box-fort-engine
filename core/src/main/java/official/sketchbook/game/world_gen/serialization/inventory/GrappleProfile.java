package official.sketchbook.game.world_gen.serialization.inventory;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

public final class GrappleProfile implements EmbeddedSaveData {
    @SaveField("max_length_m") public float reach = 6;
    @SaveField("min_length_m") public float minimum = .18f;
    @SaveField("reel_speed_mps") public float speed = 1.6f;
    @SaveField("energy_per_meter") public float cost = .4f;

    public void validate() {
        if (!(minimum > 0 && reach >= minimum && speed > 0 && cost >= 0)
            || !Float.isFinite(reach) || !Float.isFinite(speed) || !Float.isFinite(cost))
            throw new IllegalArgumentException("Invalid grapple settings");
    }
}
