package official.sketchbook.game.components_related.interfaces.vehicle;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.game.components_related.interfaces.liquid.ObjectMassContributor;
import official.sketchbook.game.components_related.physics.liquid.LiquidInteractionComponent;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;

public interface SubmarinePassenger extends VehiclePassenger, ObjectMassContributor {
    LiquidInteractionComponent getLiquidInteractionC();

    @Override
    default void onSectionChanged(VehicleSection oldSection, VehicleSection newSection) {
        if (oldSection instanceof SubmarineNode) {
            SubmarineNode oldNode = (SubmarineNode) oldSection;
            oldNode.onPassengerExit(this);
        }

        if (newSection instanceof SubmarineNode) {
            SubmarineNode newNode = (SubmarineNode) newSection;
            newNode.onPassengerEnter(this);
        }
    }

    @Override
    default void onVehicleExit(VehicleSection section) {
        if (section instanceof SubmarineNode) {
            getVehiclePassengerPhysicsC().setCurrentSection(null);
            getLiquidInteractionC().setCanInteract(true);
        }
    }

    @Override
    default void onVehicleEnter(VehicleSection newSection) {
        if (newSection instanceof SubmarineNode) {
            getVehiclePassengerPhysicsC().setCurrentSection(newSection);
            getLiquidInteractionC().setCanInteract(false);
        }
    }

    default float getContributionMass(){
        return getLiquidInteractionC().getMass() * getMassContributionModifier();
    }

    default float getMassContributionModifier(){
        return 0.1f;
    }


    default Vector2 getContributionPoint(){
        return getVehiclePassengerPhysicsC().getObject().getBody().getPosition();
    }

    default boolean isContributing(){
        return true;
    }
}
