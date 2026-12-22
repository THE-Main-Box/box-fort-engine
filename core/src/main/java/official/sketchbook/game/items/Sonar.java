package official.sketchbook.game.items;

import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;
import official.sketchbook.game.components_related.detection.VehicleEchoes;
import official.sketchbook.game.world_gen.serialization.inventory.SonarProfile;

public final class Sonar extends Sensor {
    private final ItemBlueprint item;
    private final VehicleEchoes echoes = new VehicleEchoes();
    public VehicleEchoes echoes() { return echoes; }
    public float waveRadius() { return elapsed * profile().speed; }
    private float cooldown, elapsed, revealed;
    private boolean automatic, scanned;
    private com.badlogic.gdx.physics.box2d.World lastWorld;

    public Sonar(ItemBlueprint item, Context context) {
        super(context);
        this.item = item;
        automatic = item.active;
    }

    @Override public SonarProfile profile() { return item.sonar; }
    public boolean scanned() { return scanned; }
    public float cooldown() { return cooldown; }
    public float elapsed() { return elapsed; }
    @Override public boolean visible() { return scanned && elapsed < profile().range / profile().speed + profile().reveal; }
    @Override public boolean active() { return automatic; }
    @Override public void onUse(boolean pressed) { if (pressed) pulse(); }
    @Override public void onSecondaryUse(boolean pressed) {
        if (!pressed) return;
        automatic = !automatic;
        if (automatic) pulse();
    }

    @Override public void onUnselect() {
        automatic = false;
        scanned = false;
        lastWorld = null;
    }

    @Override public void update(float delta) {
        if (scanned && lastWorld != context.emitter().get().getWorld()) {
            scanned = false;
            grid().clear();
        }
        if (scanned) {
            elapsed += delta;
            if (revealed < profile().range) {
                float front = waveRadius();
                grid().reveal(scan.samples, revealed, front >= profile().range ? Float.POSITIVE_INFINITY : front);
                revealed = front;
            }
        }
        cooldown = Math.max(0, cooldown - delta);
        if (automatic && cooldown == 0) pulse();
    }

    private void pulse() {
        if (cooldown > 0) return;
        if (!acquire(item.pulseCost, echoes)) {
            automatic = false;
            return;
        }
        grid().centre(scan.vertices[0], scan.vertices[1], profile().range);
        lastWorld = context.emitter().get().getWorld();
        scanned = true;
        elapsed = 0;
        revealed = -1;
        cooldown = Math.max(profile().interval, profile().range / profile().speed);
    }
}
