package official.sketchbook.game.world_gen.serialization.inventory;

import official.sketchbook.engine.dataSavingSys.SaveField;

public final class SonarProfile extends SensorProfile {
    @SaveField("interval_seconds") public float interval = 2;
    @SaveField(value = "propagation_m_per_second", required = false) public float speed = 5;
    @SaveField(value = "reveal_seconds", required = false) public float reveal = .6f;

    @Override public void validate() {
        super.validate();
        if (!(interval >= .1f && speed > 0 && reveal > 0) || !Float.isFinite(interval)
            || !Float.isFinite(speed) || !Float.isFinite(reveal) || !Float.isFinite(range / speed))
            throw new IllegalArgumentException("Invalid sonar interval, speed or reveal time");
    }
}
