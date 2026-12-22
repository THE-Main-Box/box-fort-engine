package official.sketchbook.game.items;

import official.sketchbook.game.world_gen.serialization.inventory.FlashlightProfile;
import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;

public final class Flashlight extends Sensor {
    private final FlashlightProfile config;
    private boolean on;
    private float sinceMapUpdate;
    private boolean firstReading = true;

    public Flashlight(ItemBlueprint item, Context context) {
        super(context);
        config = item.flashlight;
        on = item.active;
    }

    @Override public FlashlightProfile profile() { return config; }
    @Override public boolean active() { return on; }
    @Override public boolean visible() { return on && scan.count > 0; }
    @Override public void onUse(boolean pressed) {
        if (!pressed) return;
        on = !on;
        firstReading = true;
        sinceMapUpdate = 0;
    }
    @Override public void onUnselect() { on = false; }

    @Override public void update(float delta) {
        if (!on || delta <= 0) return;
        if (!acquire(config.drain * delta, null)) {
            on = false;
            return;
        }
        // Keep lighting and power continuous even when the map refreshes slowly.
        if (!firstReading) sinceMapUpdate += delta;
        if (!firstReading && grid().mapped() && sinceMapUpdate < config.mapInterval) return;
        firstReading = false;
        sinceMapUpdate = config.mapInterval > 0 ? sinceMapUpdate % config.mapInterval : 0;
        grid().centre(scan.vertices[0], scan.vertices[1], Math.max(grid().range(), config.range));
        grid().reveal(scan.samples, -1, Float.POSITIVE_INFINITY);
    }
}
