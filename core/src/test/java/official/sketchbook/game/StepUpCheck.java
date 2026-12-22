package official.sketchbook.game;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.game.components_related.physics.StepUpComponent;

final class StepUpCheck {
    static void run() {
        for (float rotation : new float[]{0, 30, 90, 180, 270}) {
            assert climb(rotation, .05f, false, true, false, false) : rotation;
            assert climb(rotation, .05f, false, true, true, false) : "circle " + rotation;
        }
        assert climb(30, .05f, false, true, true, true);
        assert climb(90, .05f, false, true, true, true);
        assert !climb(0, .08f, false, true, false, false);
        assert !climb(0, .05f, true, true, false, false);
        assert !climb(0, .05f, false, false, false, false);
    }

    private static boolean climb(float rotation, float rise, boolean ceiling, boolean enabled,
                                 boolean round, boolean offset) {
        var up = new Vector2(0, 1).rotateDeg(rotation);
        var right = new Vector2(1, 0).rotateDeg(rotation);
        var world = new World(up.cpy().scl(-15), true);
        try {
            float angle = (float) Math.toRadians(rotation);
            box(world, 0, -.1f, 2, .1f, angle, false);
            box(world, .5f, rise / 2, .5f, rise / 2, angle, false);
            if (ceiling) box(world, 0, .30f, 2, .1f, angle, false);
            Body actor;
            if (round) {
                var def = new BodyDef();
                def.type = BodyDef.BodyType.DynamicBody;
                def.fixedRotation = true;
                def.angle = offset ? 0 : angle;
                def.position.set(-.32f, .095f).rotateRad(angle);
                actor = world.createBody(def);
                var circle = new CircleShape();
                circle.setRadius(.08f);
                actor.createFixture(circle, 1).setFriction(2);
                circle.dispose();
            } else actor = box(world, -.32f, .095f, .08f, .08f, angle, true);
            var step = new StepUpComponent(() -> actor);
            var config = new StepUpComponent.Settings();
            config.enabled = enabled;
            config.surfaceAngle = offset && rotation == 90 ? rotation : 0;
            step.configure(config);
            for (int frame = 0; frame < 65; frame++) {
                actor.setLinearVelocity(right.cpy().scl(.7f).mulAdd(up, actor.getLinearVelocity().dot(up)));
                step.request(right.x, right.y);
                step.update(1f / 60);
                world.step(1f / 60, 12, 3);
                step.postUpdate();
            }
            return actor.getPosition().dot(right) > .1f && actor.getPosition().dot(up) > rise + .07f;
        } finally {
            RayCastPool.getInstance(world).dispose();
            world.dispose();
        }
    }

    private static Body box(World world, float x, float y, float w, float h, float angle, boolean movable) {
        var def = new BodyDef();
        if (movable) def.type = BodyDef.BodyType.DynamicBody;
        def.fixedRotation = true;
        def.angle = angle;
        def.position.set(x, y).rotateRad(angle);
        var body = world.createBody(def);
        var shape = new PolygonShape();
        shape.setAsBox(w, h);
        body.createFixture(shape, 1);
        shape.dispose();
        return body;
    }
}
