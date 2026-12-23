package official.sketchbook.game.components_related.detection;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.engine.components.ray_cast.RayCastData;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.world_gen.serialization.inventory.FlashlightProfile;
import official.sketchbook.game.world_gen.serialization.inventory.SensorProfile;

/** Light and map endpoints share one Box2D ray per direction. */
public final class SensorScan {
    public static final int MAX_VERTICES = 242;
    public final float[] vertices = new float[MAX_VERTICES * 2];
    private final float[] readings = new float[MAX_VERTICES * 2];
    private final RayCastData observation = new RayCastData();
    private final DetectionGrid.Contact[] contacts = new DetectionGrid.Contact[MAX_VERTICES];
    private final Vector2 origin = new Vector2();
    private float range;
    private long revision;
    public long revision() { return revision; }
    public int count;
    public float directionX, directionY, edgeCos;
    public final DetectionGrid samples = new DetectionGrid();

    public void capture(Body body, boolean facingLeft, SensorProfile config, VehicleEchoes echoes) {
        capture(body, facingLeft, config, echoes, null);
    }

    public void capture(Body body, boolean facingLeft, SensorProfile config, VehicleEchoes echoes, Vector2 target) {
        origin.set(facingLeft ? -config.originX : config.originX, config.originY);
        origin.set(body.getWorldPoint(origin));
        float x = origin.x, y = origin.y;
        float heading = body.getAngle() * MathUtils.radiansToDegrees + (facingLeft ? 180 : 0);
        if (target != null && target.dst2(origin) > .000001f)
            heading = MathUtils.atan2Deg(target.y - y, target.x - x);
        boolean light = config instanceof FlashlightProfile;
        if (echoes != null) echoes.begin(body, x, y);
        var pool = RayCastPool.getInstance(body.getWorld());
        boolean changed = vertices[0] != x || vertices[1] != y || range != config.range;
        range = config.range;
        vertices[0] = x;
        vertices[1] = y;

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
            var hit = light ? pool.nearestOpaque(x, y, endX, endY, body,
                obstacle -> obstacle.getUserData() instanceof GameObjectTag tag && tag.owner instanceof SubmarineNode,
                observation) : pool.nearestActive(x, y, endX, endY, body, echoes == null ? null : echoes.connectedHulls());
            if (echoes != null && hit.hasHit() && echoes.crossesConnection(hit.fixture.getBody())) {
                pool.free(hit);
                hit = pool.nearestActive(x, y, endX, endY, body, echoes.connectedHulls());
            }
            var reading = light ? observation : hit;
            var contact = reading.hasHit() ? DetectionGrid.classify(reading.fixture) : DetectionGrid.Contact.CLEAR;
            if (echoes != null && hit.hasHit()) echoes.observe(hit.fixture.getBody());
            int at = 2 * i + 2;
            float mapX = reading.hasHit() ? reading.worldPoint.x : endX;
            float mapY = reading.hasHit() ? reading.worldPoint.y : endY;
            if (hit.hasHit()) {
                endX = hit.worldPoint.x;
                endY = hit.worldPoint.y;
            }
            if (vertices[at] != endX || vertices[at + 1] != endY || contacts[i] != contact
                || readings[at] != mapX || readings[at + 1] != mapY) changed = true;
            readings[at] = mapX;
            readings[at + 1] = mapY;
            contacts[i] = contact;
            vertices[2 * i + 2] = endX;
            vertices[2 * i + 3] = endY;
            pool.free(hit);
        }
        if (light) observation.reset();
        if (echoes != null) echoes.finish();
        // Always cast against moving bodies, but rasterize only new observations.
        if (!changed) return;
        revision++;
        samples.begin(x, y, range);
        for (int i = 0; i <= rays; i++)
            samples.trace(readings[2 * i + 2], readings[2 * i + 3], contacts[i]);
    }
}
