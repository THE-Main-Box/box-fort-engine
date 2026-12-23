package official.sketchbook.game.items;

import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.game.components_related.detection.DetectionGrid;
import official.sketchbook.game.components_related.detection.SensorScan;
import official.sketchbook.game.components_related.detection.VehicleEchoes;
import official.sketchbook.game.components_related.interfaces.inventory.InventoryItem;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import official.sketchbook.game.world_gen.serialization.inventory.SensorProfile;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import static official.sketchbook.game.util.values.SurvivalKeys.ENERGY;

public abstract class Sensor implements InventoryItem {
    public record Context(SurvivalMetricsComponent metrics, Supplier<Body> emitter,
                          BooleanSupplier facingLeft, DetectionGrid grid) {}
    protected final Context context;
    protected final SensorScan scan = new SensorScan();
    private boolean blocked;

    protected Sensor(Context context) { this.context = context; }
    public abstract SensorProfile profile();
    public abstract boolean visible();
    public SensorScan scan() { return scan; }
    public DetectionGrid grid() { return context.grid(); }
    public int playerX() { return grid().column(context.emitter().get().getPosition().x); }
    public int playerY() { return grid().row(context.emitter().get().getPosition().y); }
    public boolean blocked() { return blocked; }
    @Override public boolean persistent() { return active(); }

    protected void capture(Body body, VehicleEchoes echoes) {
        scan.capture(body, context.facingLeft().getAsBoolean(), profile(), echoes);
    }

    protected boolean acquire(float cost, VehicleEchoes echoes) {
        var body = context.emitter().get();
        if (body.getWorld().isLocked()) return false;
        blocked = cost > 0 && !context.metrics().tryConsume(ENERGY, cost);
        if (blocked) return false;
        grid().checkWorld(body.getWorld());
        capture(body, echoes);
        return true;
    }
}
