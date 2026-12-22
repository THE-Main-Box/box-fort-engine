package official.sketchbook.game.components_related.detection;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.game.world_gen.serialization.inventory.SensorProfile;

/** The light polygon and map use the same wall intersections, in Box2D metres. */
public final class SensorScan {
    public static final int MAX_VERTICES = 242;
    public final float[] vertices = new float[MAX_VERTICES * 2];
    private final DetectionGrid.Contact[] contacts = new DetectionGrid.Contact[MAX_VERTICES];
    private float range;
    private long revision;
    public long revision() { return revision; }
    public int count;
    public float directionX, directionY, edgeCos;
    public final DetectionGrid samples = new DetectionGrid();

    public void capture(Body body, boolean facingLeft, SensorProfile config, VehicleEchoes echoes) {
        if (echoes != null) echoes.begin(body);
        var pool = RayCastPool.getInstance(body.getWorld());
        float x = body.getPosition().x, y = body.getPosition().y;
        boolean changed = vertices[0] != x || vertices[1] != y || range != config.range;
        range = config.range;
        vertices[0] = x;
        vertices[1] = y;
        float heading = body.getAngle() * MathUtils.radiansToDegrees + (facingLeft ? 180 : 0);
        directionX = MathUtils.cosDeg(heading + config.offset);
        directionY = MathUtils.sinDeg(heading + config.offset);
        edgeCos = MathUtils.cosDeg(config.arc / 2);
        int rays = Math.max(2, MathUtils.ceil(config.arc / 1.5f));
        changed |= count != rays + 2;
        count = rays + 2;
        for (int i = 0; i <= rays; i++) {
            float angle = heading + config.offset + config.arc * ((float) i / rays - .5f);
            float endX = x + config.range * MathUtils.cosDeg(angle);
            float endY = y + config.range * MathUtils.sinDeg(angle);
            var hit = pool.nearest(x, y, endX, endY, body);
            var contact = DetectionGrid.Contact.CLEAR;
            if (hit.hasHit()) {
                endX = hit.worldPoint.x;
                endY = hit.worldPoint.y;
                contact = DetectionGrid.classify(hit.fixture);
                if (echoes != null) echoes.include(hit.fixture.getBody());
            }
            if (vertices[2 * i + 2] != endX || vertices[2 * i + 3] != endY || contacts[i] != contact)
                changed = true;
            contacts[i] = contact;
            vertices[2 * i + 2] = endX;
            vertices[2 * i + 3] = endY;
            pool.free(hit);
        }
        if (echoes != null) echoes.finish();
        // Always cast against moving bodies, but rasterize only new observations.
        if (!changed) return;
        revision++;
        samples.begin(x, y, range);
        for (int i = 0; i <= rays; i++)
            samples.trace(vertices[2 * i + 2], vertices[2 * i + 3], contacts[i]);
    }
}
