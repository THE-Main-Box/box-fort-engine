package official.sketchbook.game.components_related.interfaces.dock;

import official.sketchbook.game.util.constants.WorldConstants.Docking;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;

import java.util.List;

public interface DockingPart {

    String TYPE_KEY = "docking_part";

    float DIMENSION_EPSILON = 0.001f;
    float ALIGNMENT_TOLERANCE_RAD = 15f * MathUtils.degreesToRadians;

    // Saves antigos só têm limite de distância.
    default float getMaxForce() { return Float.POSITIVE_INFINITY; }
    default float getMaxTorque() { return Float.POSITIVE_INFINITY; }
    default float getBreakDistancePx() { return Docking.DEFAULT_BREAK_DISTANCE_PX; }

    Dockable getOwner();

    List<Vector2> getWeldPoints();

    Vector2 getDimensions();

    Vector2 getRotation();

    void updateDimensions();

    void updateRotation();

    default void onDocked(DockingPart other) {
    }

    default void onUndocked(DockingPart other) {
    }

    default void onJointBreak(JointBreakData event){

    }

    default boolean isDockEnabled() { return true; }

    default boolean isDockOnContact() { return true; }

    default boolean acceptsContactFrom(DockingPart other) {
        return isDockEnabled() && isDockOnContact();
    }

    default boolean canDockOnContactWith(DockingPart other) {
        return other != null && other != this
            && acceptsContactFrom(other) && other.acceptsContactFrom(this);
    }

    default boolean isCompatibleWith(DockingPart other) {
        if (other == null || other == this || !isDockEnabled() || !other.isDockEnabled())
            return false;

        Vector2 dimsA = getDimensions();
        Vector2 dimsB = other.getDimensions();

        boolean sameDimensions =
            Math.abs(dimsA.x - dimsB.x) <= DIMENSION_EPSILON &&
                Math.abs(dimsA.y - dimsB.y) <= DIMENSION_EPSILON;

        if (!sameDimensions)
            return false;

        float dot = getRotation().dot(other.getRotation());

        return dot <= -MathUtils.cos(ALIGNMENT_TOLERANCE_RAD);
    }
}
