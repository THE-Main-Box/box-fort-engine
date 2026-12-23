package official.sketchbook.engine.util.pools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.components.ray_cast.RayCastData;

import static official.sketchbook.DebugConfiguration.show_ray_cast;


public class RayCastPool extends CustomPool<RayCastData> implements com.badlogic.gdx.utils.Disposable {
    private static final java.util.Map<World, RayCastPool> pools = new java.util.IdentityHashMap<>();

    /// Mundo onde iremos realizar o casting
    private World world;

    /// Renderizador para debug
    private ShapeRenderer debugRenderer;

    private boolean disposed = false;

    private RayCastPool(World world) {
        super(16);
        this.world = world;

    }

    @Override
    protected RayCastData newObject() {
        return new RayCastData();
    }

    public RayCastData cast(
        float x1,
        float y1,
        float x2,
        float y2,
        boolean includeSensors
    ) {
        return cast(x1, y1, x2, y2, includeSensors, 0);
    }

    /** Com uma categoria de origem, seleciona a fixture mais próxima que colide com ela. */
    public RayCastData cast(float x1, float y1, float x2, float y2, boolean includeSensors, int sourceCategory) {
        return cast(x1, y1, x2, y2, includeSensors, sourceCategory, null, CollisionCheck.ANY, null, null, null);
    }

    private enum CollisionCheck { ANY, ACTIVE, EMITTER }

    /** Closest solid surface other than the emitter, regardless of collision mask. */
    public RayCastData nearest(float x1, float y1, float x2, float y2, Body emitter) {
        return cast(x1, y1, x2, y2, false, 0, java.util.Objects.requireNonNull(emitter), CollisionCheck.ANY, null, null, null);
    }

    public RayCastData nearestActive(float x1, float y1, float x2, float y2, Body emitter, java.util.Set<Body> ignored) {
        return cast(x1, y1, x2, y2, false, 0, java.util.Objects.requireNonNull(emitter), CollisionCheck.ACTIVE, ignored, null, null);
    }

    /** Track the nearest solid for mapping while clipping the ray only at opaque surfaces. */
    public RayCastData nearestOpaque(float x1, float y1, float x2, float y2, Body emitter,
                                     java.util.function.Predicate<Body> transparent, RayCastData observation) {
        observation.reset();
        return cast(x1, y1, x2, y2, false, 0, emitter, CollisionCheck.ANY, null, transparent, observation);
    }

    public RayCastData solidFor(Body body, float x1, float y1, float x2, float y2) {
        return cast(x1, y1, x2, y2, false, 0, body, CollisionCheck.EMITTER, null, null, null);
    }

    private static boolean collides(Body body, Fixture target) {
        var b = target.getFilterData();
        for (var own : body.getFixtureList()) {
            if (own.isSensor()) continue;
            var a = own.getFilterData();
            if (a.groupIndex != 0 && a.groupIndex == b.groupIndex) {
                if (a.groupIndex > 0) return true;
            } else if ((a.maskBits & b.categoryBits) != 0 && (b.maskBits & a.categoryBits) != 0) return true;
        }
        return false;
    }

    private RayCastData cast(float x1, float y1, float x2, float y2, boolean includeSensors,
                             int sourceCategory, Body emitter, CollisionCheck check, java.util.Set<Body> ignored,
                             java.util.function.Predicate<Body> transparent, RayCastData observation) {
        RayCastData result = obtain();
        result.reset();

        world.rayCast(
            (fixture, point, normal, fraction) -> {
                if (fixture.getBody() == emitter || (ignored != null && ignored.contains(fixture.getBody()))) return -1;
                if (!includeSensors && fixture.isSensor()) return -1;
                // Open doors keep their Box2D fixture, but disable its collision mask.
                if (check == CollisionCheck.ACTIVE && fixture.getFilterData().maskBits == 0) return -1;
                if (check == CollisionCheck.EMITTER && !collides(emitter, fixture)) return -1;
                if (sourceCategory != 0 && (fixture.getFilterData().maskBits & sourceCategory) == 0) return -1;

                if (observation != null) {
                    if (!observation.hasHit() || fraction < observation.fraction)
                        observation.set(fixture, x1, y1, x2, y2, point, normal, fraction);
                    if (transparent.test(fixture.getBody())) return -1;
                }
                result.set(
                    fixture,
                    x1, y1,
                    x2, y2,
                    point,
                    normal,
                    fraction
                );
                return sourceCategory == 0 && emitter == null ? 0 : fraction;
            },
            x1, y1,
            x2, y2
        );

        // Se não houve hit ainda armazenamos os pontos para debug
        if (!result.hasHit()) {
            result.startPoint.set(x1, y1);
            result.endPoint.set(x2, y2);
        }

        return result;
    }

    public void renderDebug(Matrix4 projectionMatrix) {

        if (!show_ray_cast || activeObjects.isEmpty()) return;

        if (debugRenderer == null) debugRenderer = new ShapeRenderer();
        debugRenderer.setProjectionMatrix(projectionMatrix);
        debugRenderer.begin(ShapeRenderer.ShapeType.Line);
        debugRenderer.setColor(Color.RED);

        for (int i = 0; i < activeObjects.size; i++) {
            RayCastData ray = activeObjects.get(i);
            debugRenderer.line(
                ray.startPoint.x,
                ray.startPoint.y,
                ray.endPoint.x,
                ray.endPoint.y
            );
        }

        debugRenderer.end();
    }

    @Override
    public void dispose() {
        if (disposed) return;

        this.clear();

        if (debugRenderer != null) debugRenderer.dispose();

        pools.remove(world);
        world = null;
        debugRenderer = null;

        disposed = true;
    }

    public static RayCastPool getInstance(World world) {
        return pools.computeIfAbsent(java.util.Objects.requireNonNull(world), RayCastPool::new);
    }
}
