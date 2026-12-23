package official.sketchbook.game.items;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.Fixture;
import com.badlogic.gdx.physics.box2d.joints.RopeJoint;
import com.badlogic.gdx.physics.box2d.joints.RopeJointDef;
import official.sketchbook.engine.components.ray_cast.RayCastData;
import official.sketchbook.game.world_gen.serialization.inventory.GrappleProfile;

public final class GrapplingHook extends AnchoredTool<RopeJoint> implements Aimable {
    private final GrappleProfile profile;
    private int cableInput;
    private Body target, proxy;
    private Fixture surface;
    private final Vector2 local = new Vector2();

    public GrapplingHook(Context context, GrappleProfile profile) {
        super(context);
        this.profile = profile;
    }

    @Override protected float reach(Body body) { return profile.reach; }

    @Override protected RopeJoint attach(Body body, RayCastData hit) {
        var def = new RopeJointDef();
        surface = hit.fixture;
        target = surface.getBody();
        def.bodyA = target;
        // A fixtureless kinematic anchor receives the rope reaction instead of the target.
        if (target.getType() == BodyDef.BodyType.DynamicBody) {
            local.set(target.getLocalPoint(hit.worldPoint));
            var anchor = new BodyDef();
            anchor.type = BodyDef.BodyType.KinematicBody;
            anchor.position.set(hit.worldPoint);
            proxy = body.getWorld().createBody(anchor);
            proxy.setLinearVelocity(target.getLinearVelocityFromWorldPoint(hit.worldPoint));
            def.bodyA = proxy;
        }
        def.bodyB = body;
        def.collideConnected = true;
        def.localAnchorA.set(def.bodyA.getLocalPoint(hit.worldPoint));
        def.localAnchorB.setZero();
        def.maxLength = Math.max(profile.minimum, body.getPosition().dst(hit.worldPoint));
        return (RopeJoint) body.getWorld().createJoint(def);
    }

    public void setCableInput(int direction) { cableInput = Integer.signum(direction); }
    @Override protected void released(Body body) {
        if (proxy != null) proxy.getWorld().destroyBody(proxy);
        proxy = target = null;
        surface = null;
        cableInput = 0;
    }

    @Override protected void tick(Body body, float delta) {
        if (proxy != null) {
            if (!target.getFixtureList().contains(surface, true) || !target.isActive()) {
                detach();
                return;
            }
            var point = target.getWorldPoint(local);
            proxy.setTransform(point, 0);
            proxy.setLinearVelocity(target.getLinearVelocityFromWorldPoint(point));
            body.setAwake(true);
        }
        if (cableInput == 0) return;
        float length = joint.getMaxLength();
        float next = MathUtils.clamp(length + cableInput * profile.speed * delta,
            profile.minimum, profile.reach);
        if (next == length || !consume(Math.abs(next - length) * profile.cost)) return;
        joint.setMaxLength(next);
        body.setAwake(true);
        joint.getBodyA().setAwake(true);
    }

    public Vector2 anchor() {
        return proxy != null && target.getFixtureList().contains(surface, true)
            ? target.getWorldPoint(local) : joint.getAnchorA();
    }
    public float length() { return joint.getMaxLength(); }
}
