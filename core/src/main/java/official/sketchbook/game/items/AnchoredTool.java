package official.sketchbook.game.items;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Joint;
import official.sketchbook.engine.components.ray_cast.RayCastData;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.game.components_related.interfaces.inventory.InventoryItem;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;

import java.util.function.Consumer;
import java.util.function.Supplier;
import static official.sketchbook.game.util.values.SurvivalKeys.ENERGY;

/** A joint belongs to the current physics world and is never serialized. */
public abstract class AnchoredTool<J extends Joint> implements InventoryItem {
    public record Context(Supplier<Body> owner, SurvivalMetricsComponent metrics, Consumer<String> notice) {}
    protected final Context context;
    protected J joint;
    private Body wearer;
    private final Vector2 aim = new Vector2(), direction = new Vector2();

    protected AnchoredTool(Context context) { this.context = context; }
    public void aimAt(float x, float y) { aim.set(x, y); }
    protected abstract float reach(Body body);
    protected abstract J attach(Body body, RayCastData hit);
    protected abstract void tick(Body body, float delta);
    protected void released(Body body) {}

    // Box2D destroys joints automatically when either body disappears.
    private boolean linked() {
        if (joint == null) return false;
        for (var edge : wearer.getJointList()) if (edge.joint == joint) return true;
        return false;
    }

    @Override public boolean active() { return linked(); }
    @Override public void onUnselect() { detach(); }

    @Override public void onUse(boolean pressed) {
        if (!pressed) return;
        if (joint != null) {
            detach();
            return;
        }
        var body = context.owner.get();
        if (body == null || body.getWorld().isLocked()) return;
        var pool = RayCastPool.getInstance(body.getWorld());
        var hit = findSurface(body, pool);
        if (hit == null) return;
        try {
            if (hit.hasHit()) joint = attach(body, hit);
            if (joint == null) context.notice.accept("Sem superfície compatível");
            else {
                wearer = body;
                body.setAwake(true);
                context.notice.accept("");
            }
        } finally {
            pool.free(hit);
        }
    }

    protected RayCastData findSurface(Body body, RayCastPool pool) {
        var origin = body.getPosition();
        direction.set(aim).sub(origin);
        if (direction.isZero(.001f)) return null;
        direction.setLength(reach(body)).add(origin);
        return pool.solidFor(body, origin.x, origin.y, direction.x, direction.y);
    }

    protected boolean consume(float cost) {
        if (cost <= 0 || context.metrics.tryConsume(ENERGY, cost)) return true;
        context.notice.accept("Sem energia");
        return false;
    }

    @Override public void update(float delta) {
        if (joint == null || wearer.getWorld().isLocked()) return;
        if (!linked() || context.owner.get() != wearer || !wearer.isActive() || !joint.getBodyA().isActive()) {
            detach();
        } else if (delta > 0) tick(wearer, delta);
    }

    public void detach() {
        if (joint == null) return;
        if (linked()) wearer.getWorld().destroyJoint(joint);
        joint = null;
        released(wearer);
        wearer = null;
    }
}
