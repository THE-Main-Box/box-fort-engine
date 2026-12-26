package official.sketchbook.game.components_related.physics;

import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.PhysicalObjectII;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.ray_cast.RayCastData;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.engine.util.helper.body.BodyTagHelper;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.engine.util.pools.RayCastPool;

import static official.sketchbook.DebugConfiguration.show_ray_cast;
import static official.sketchbook.PhysicsConfiguration.toMeters;

public class RayCastGroundDetectionComponent implements Component {

    private PhysicalObjectII object;
    private RayCastPool pool;

    public void bindWorld(RayCastPool pool) {
        this.pool = pool;
        onGround = false;
    }
    private ObjectType[] validGroundType;

    public float footOffsetY = 1f;
    public float rayLength = 4f;
    public float footMargin = 1f;

    private boolean
        disposed = false,
        onGround = false;

    public RayCastGroundDetectionComponent(
        PhysicalObjectII object,
        RayCastPool pool,
        ObjectType... validGroundTypes
    ) {
        this.object = object;
        this.validGroundType = validGroundTypes;
        this.pool = pool;
    }

    @Override
    public void update(float delta) {

    }

    @Override
    public void postUpdate() {
        detectGround();
    }

    @Override
    public void initObject() {

    }

    private void detectGround() {
        Transform transform = object.getTransform();

        float
            halfWidth = transform.dimensions.x / 2,
            halfHeight = transform.dimensions.y / 2;

        float centerX = transform.pos.x + halfWidth;
        float centerY = transform.pos.y + halfHeight;
        float footY = centerY - halfHeight + footOffsetY;

        float footYM = toMeters(footY);
        float rayLengthM = toMeters(rayLength);
        float margin = footMargin;

        float[] xOffsets = {
            toMeters(-halfWidth + margin),
            0f,
            toMeters(halfWidth - margin)
        };

        onGround = false;

        for (float dx : xOffsets) {
            float startX = toMeters(centerX) + dx;

            RayCastData result = pool.cast(
                startX, footYM,
                startX, footYM - rayLengthM,
                false
            );

            boolean hit = result.hasHit() && isValidGround(result.fixture);

            if (!show_ray_cast)
                pool.free(result);

            if (hit) {
                onGround = true;
                return;
            }
        }
    }

    private boolean isValidGround(Fixture fixture) {
        GameObjectTag tag = BodyTagHelper.getFromFixtureTag(fixture);
        if (tag == null) return false;

        for (ObjectType type : validGroundType) {
            if (tag.type == type) return true;
        }

        return false;
    }


    @Override
    public void executeDispose() {

    }

    public void nullifyReferences() {
        validGroundType = null;
        object = null;
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    public boolean isOnGround() {
        return onGround;
    }
}
