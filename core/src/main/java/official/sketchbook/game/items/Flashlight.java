package official.sketchbook.game.items;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.game.components_related.detection.VehicleEchoes;
import official.sketchbook.game.world_gen.serialization.inventory.FlashlightProfile;
import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;

public final class Flashlight extends Sensor implements Aimable {
    private final Vector2 target = new Vector2();
    private boolean hasTarget;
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
    @Override public void aimAt(float x, float y) {
        target.set(x, y);
        hasTarget = true;
    }

    @Override public void onSecondaryUse(boolean pressed) {
        if (!pressed) return;
        config.mouseAim = !config.mouseAim;
        firstReading = true;
        sinceMapUpdate = 0;
    }

    @Override protected void capture(Body body, VehicleEchoes echoes) {
        scan.capture(body, context.facingLeft().getAsBoolean(), config, echoes,
            config.mouseAim && hasTarget ? target : null);
    }

    @Override public void onUnselect() { on = hasTarget = false; }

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
        grid().replaceWith(scan.samples);
    }
}
