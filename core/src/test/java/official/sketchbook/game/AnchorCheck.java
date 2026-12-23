package official.sketchbook.game;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.game.components_related.inventory.InventoryComponent;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import official.sketchbook.game.items.GrapplingHook;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;

import static official.sketchbook.game.util.values.SurvivalKeys.ENERGY;

final class AnchorCheck {
    static void run() {
        var world = new World(new Vector2(), true);
        try {
            var def = new BodyDef();
            def.type = BodyDef.BodyType.DynamicBody;
            def.fixedRotation = true;
            var body = world.createBody(def);
            var circle = new CircleShape();
            circle.setRadius(.08f);
            body.createFixture(circle, 1);
            circle.dispose();
            var hull = VehicleEchoCheck.node(world, 3, null).getBody();
            // An excluded solid between the player and the anchor must not intercept the hook.
            var excluded = world.createBody(new BodyDef());
            excluded.setTransform(1, 0, 0);
            var blocker = new CircleShape();
            blocker.setRadius(.1f);
            var fixture = excluded.createFixture(blocker, 0);
            blocker.dispose();
            var filter = fixture.getFilterData();
            filter.maskBits = 0;
            fixture.setFilterData(filter);
            var bp = new PlayerBlueprint();
            var metrics = new SurvivalMetricsComponent();
            metrics.configure(bp.survivalMetrics);
            var energy = metrics.get(ENERGY);
            var inv = new InventoryComponent(metrics, () -> body, () -> false);
            inv.configure(bp.inventory);
            assert inv.select(2);
            var hook = (GrapplingHook) inv.current();
            hook.aimAt(10, 0);
            inv.use(true);
            inv.use(false);
            assert hook.active() && hook.anchor().epsilonEquals(2, 0, .001f);
            hull.setTransform(4, 1, (float) Math.PI / 2);
            assert hook.anchor().epsilonEquals(4, 0, .001f);
            inv.update(.1f);
            assert energy.value() == 100;
            hook.setCableInput(-1);
            inv.update(.5f);
            hook.setCableInput(0);
            assert hook.length() < 2 && energy.value() < 100;
            hook.setCableInput(1);
            inv.update(.5f);
            hook.setCableInput(0);
            assert Math.abs(hook.length() - 2) < .001f;
            world.step(1 / 60f, 12, 3);
            assert hull.getPosition().epsilonEquals(4, 1, .001f);
            assert body.getPosition().x > 0;
            body.setTransform(0, 0, 0);
            body.setLinearVelocity(0, 0);
            assert !inv.snapshot().utility.items.get(2).active;
            assert inv.select(0) && world.getJointCount() == 0;
            assert inv.select(2);
            hook.aimAt(hull.getPosition().x, hull.getPosition().y);
            inv.use(true);
            inv.use(false);
            assert hook.active();
            world.destroyBody(hull);
            inv.update(.1f);
            assert !hook.active();
            inv.unselect();
        } finally {
            RayCastPool.getInstance(world).dispose();
            world.dispose();
        }
    }
}
