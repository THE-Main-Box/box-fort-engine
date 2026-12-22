package official.sketchbook.game.components_related.interfaces.liquid;

import com.badlogic.gdx.math.Vector2;

public interface ObjectMassContributor {
    float getContributionMass();
    float getMassContributionModifier();
    Vector2 getContributionPoint();
    /** Ponto fixo no referencial do veículo, em metros. Null usa o ponto mundial. */
    default Vector2 getLocalContributionPoint() { return null; }
    boolean isContributing();   // gate (ex: isOnGround, ou sempre true)

    default boolean canUseNegativeFloatEffect(){
        return false;
    }
}
