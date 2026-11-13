package official.sketchbook.game.components_related.interfaces.liquid;

import com.badlogic.gdx.math.Vector2;

public interface ObjectMassContributor {
    float getContributionMass();
    float getMassContributionModifier();
    Vector2 getContributionPoint();
    boolean isContributing();   // gate (ex: isOnGround, ou sempre true)

    default boolean canUseNegativeFloatEffect(){
        return false;
    }
}
