package official.sketchbook.game.components_related.physics;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.pools.RayCastPool;

import java.util.function.Supplier;

/** Small ledges only. Input is world-space walking intent. Box2D resolves the actual motion. */
public final class StepUpComponent implements Component {
    public static final class Settings implements EmbeddedSaveData {
        @SaveField public boolean enabled = true;
        @SaveField("max_height_percent") public float maxHeightPercent = 50;
        @SaveField("surface_angle_degrees") public float surfaceAngle;
        @SaveField("lift_speed_mps") public float liftSpeed = 1.5f;

        public void validate() {
            if (!(maxHeightPercent >= 0 && maxHeightPercent <= 100) || !Float.isFinite(surfaceAngle)
                || !(liftSpeed > 0) || !Float.isFinite(liftSpeed))
                throw new IllegalArgumentException("Invalid step height (0–100%), angle or lift speed");
        }
    }

    public interface User {
        StepUpComponent getStepUpC();
    }

    private Fixture hitFixture, ground, face, landing;

    public boolean liftingAgainst(Fixture fixture) {
        return addedSpeed > 0 && (fixture == ground || fixture == face || fixture == landing);
    }

    private final Settings settings = new Settings();
    private final Supplier<Body> owner;
    private final Vector2 up = new Vector2(), forward = new Vector2(), vertex = new Vector2();
    private final Vector2 input = new Vector2(), hit = new Vector2(), normal = new Vector2();
    private float supportSpeed;
    private float bottom, top, front, back, addedSpeed, remainingTime;
    private int lastDirection;
    private boolean disposed;

    public StepUpComponent(Supplier<Body> owner) { this.owner = owner; }

    public void configure(Settings source) {
        source.validate();
        settings.load(source.toSaveData());
        remainingTime = 0;
    }

    public Settings snapshot() {
        var result = new Settings();
        result.load(settings.toSaveData());
        return result;
    }

    /** Supply each frame while walking. No request means no lift. */
    public void request(float x, float y) { input.set(x, y); }

    @Override public void update(float delta) {
        Body body = owner.get();
        addedSpeed = 0;
        ground = face = landing = hitFixture = null;
        remainingTime = Math.max(0, remainingTime - delta);
        if (body == null || body.getWorld().isLocked() || body.getType() != BodyDef.BodyType.DynamicBody
            || !settings.enabled || !(delta > 0) || input.isZero() || settings.maxHeightPercent == 0) {
            input.setZero();
            remainingTime = 0;
            return;
        }
        float angle = body.getAngle() + settings.surfaceAngle * MathUtils.degreesToRadians;
        up.set(-MathUtils.sin(angle), MathUtils.cos(angle));
        forward.set(up.y, -up.x);
        float intent = input.dot(forward);
        input.setZero();
        if (Math.abs(intent) < .1f) return;
        int direction = intent > 0 ? 1 : -1;
        if (lastDirection != direction) remainingTime = 0;
        lastDirection = direction;
        forward.scl(direction);
        measure(body);
        float height = top - bottom;
        if (!(height > 0 && front > back)) return;
        float maxRise = height * settings.maxHeightPercent / 100f;
        // Box2D's polygon skin can separate the actual shapes by nearly 2 cm.
        float gap = Math.min(.023f, height * .16f);
        float supportDistance = remainingTime > 0 ? maxRise + gap : gap;
        // A vehicle can tilt under an upright body. Align the probes to its actual support.
        if (!ray(body, 0, 0, 0, (bottom - supportDistance) * 1.42f) || normal.dot(up) < .707f) return;
        if (normal.dot(up) < .99999f) {
            up.set(normal);
            forward.set(up.y, -up.x).scl(direction);
            measure(body);
            height = top - bottom;
            maxRise = height * settings.maxHeightPercent / 100f;
            gap = Math.min(.023f, height * .16f);
            supportDistance = remainingTime > 0 ? maxRise + gap : gap;
        }
        if (bottom - hit.dot(up) > supportDistance) return;
        ground = hitFixture;
        float floor = hit.dot(up);
        float relative = body.getLinearVelocity().dot(up) - supportSpeed;
        if (relative > .2f || relative < -1f) return;

        float low = floor + Math.min(.004f, maxRise * .45f);
        if (!ray(body, 0, low, front + gap, low) || normal.dot(forward) > -.75f) return;
        face = hitFixture;
        float ahead = hit.dot(forward) + gap;
        if (!ray(body, ahead, floor + maxRise + gap, ahead, floor) || normal.dot(up) < .9f) return;
        landing = hitFixture;
        float rise = hit.dot(up) - floor;
        if (rise <= 0 || rise > maxRise + .00001f) return;
        float lift = floor + rise + gap - bottom;
        if (lift <= .0001f) return;

        // Reject low ceilings and overhangs before applying a normal impulse.
        float clearance = top + lift;
        if (ray(body, back, 0, back, clearance) || ray(body, 0, 0, 0, clearance)
            || ray(body, front, 0, front, clearance) || ray(body, 0, clearance, ahead, clearance)) return;
        if (remainingTime <= 0) remainingTime = (maxRise + gap) / settings.liftSpeed + .12f;
        float gravity = body.getWorld().getGravity().dot(up) * body.getGravityScale();
        addedSpeed = Math.max(0, Math.min(settings.liftSpeed, lift / delta) - relative - gravity * delta);
        impulse(body, addedSpeed);
    }

    private boolean ray(Body body, float x, float y, float endX, float endY) {
        Vector2 origin = body.getPosition();
        var pool = RayCastPool.getInstance(body.getWorld());
        var result = pool.solidFor(body,
            origin.x + forward.x * x + up.x * y, origin.y + forward.y * x + up.y * y,
            origin.x + forward.x * endX + up.x * endY, origin.y + forward.y * endX + up.y * endY);
        boolean found = result.hasHit();
        if (found) {
            hitFixture = result.fixture;
            hit.set(result.worldPoint).sub(origin);
            normal.set(result.normal);
            if (endX == 0 && endY < 0)
                supportSpeed = result.fixture.getBody().getLinearVelocityFromWorldPoint(result.worldPoint).dot(normal);
        }
        pool.free(result);
        return found;
    }

    // Project every solid fixture, including offset capsule ends, onto the surface frame.
    private void measure(Body body) {
        top = front = Float.NEGATIVE_INFINITY;
        back = bottom = Float.POSITIVE_INFINITY;
        for (var fixture : body.getFixtureList()) {
            if (fixture.isSensor()) continue;
            var shape = fixture.getShape();
            if (shape instanceof CircleShape circle) {
                include(body, circle.getPosition(), circle.getRadius());
            } else if (shape instanceof PolygonShape polygon) {
                for (int i = 0; i < polygon.getVertexCount(); i++) {
                    polygon.getVertex(i, vertex);
                    include(body, vertex, 0);
                }
            } else if (shape instanceof EdgeShape edge) {
                edge.getVertex1(vertex);
                include(body, vertex, 0);
                edge.getVertex2(vertex);
                include(body, vertex, 0);
            }
        }
    }

    private void include(Body body, Vector2 point, float radius) {
        var v = body.getWorldVector(point);
        float x = v.dot(forward), y = v.dot(up);
        bottom = Math.min(bottom, y - radius);
        top = Math.max(top, y + radius);
        back = Math.min(back, x - radius);
        front = Math.max(front, x + radius);
    }

    private void impulse(Body body, float speed) {
        float impulse = body.getMass() * speed;
        Vector2 center = body.getWorldCenter();
        body.applyLinearImpulse(up.x * impulse, up.y * impulse, center.x, center.y, true);
    }

    @Override public void postUpdate() {
        // Remove only the remaining lift so a step cannot turn into a jump.
        if (addedSpeed <= 0) return;
        Body body = owner.get();
        float excess = body.getLinearVelocity().dot(up) - supportSpeed;
        if (excess > 0) impulse(body, -Math.min(excess, addedSpeed));
        addedSpeed = 0;
    }

    @Override public void initObject() {}
    @Override public void executeDispose() {}
    @Override public void nullifyReferences() {}
    @Override public boolean isDisposed() { return disposed; }
    @Override public void setDisposed(boolean disposed) { this.disposed = disposed; }
}
