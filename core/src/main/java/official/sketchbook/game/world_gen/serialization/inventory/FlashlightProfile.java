package official.sketchbook.game.world_gen.serialization.inventory;

import official.sketchbook.engine.dataSavingSys.SaveField;

public final class FlashlightProfile extends SensorProfile {
    @SaveField(value = "mouse_aim", required = false) public boolean mouseAim;
    @SaveField("energy_per_second") public float drain = .5f;

    @SaveField(value = "map_interval_seconds", required = false) public float mapInterval = .1f;

    public FlashlightProfile() {
        range = 2;
        arc = 65;
        effect = new RGB(255, 239, 192);
        opacity = .45f;
    }

    @Override public void validate() {
        super.validate();
        if (!Float.isFinite(mapInterval) || mapInterval < 0) throw new IllegalArgumentException("Invalid map interval");
        if (!Float.isFinite(drain) || drain < 0) throw new IllegalArgumentException("Invalid flashlight drain");
    }
}
