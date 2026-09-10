package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.vehicle;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.components.interfaces.integration_interfaces.util_related.ObjectMassContributor;
import official.sketchbook.engine.components.physics.LiquidInteractionComponent;
import official.sketchbook.engine.obj_tree.vehicle_related.SubmarineNode;
import official.sketchbook.engine.obj_tree.vehicle_related.VehicleSection;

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
        return getLiquidInteractionC().getMass();
    }

    default Vector2 getContributionPoint(){
        return getVehiclePassengerPhysicsC().getObject().getBody().getPosition();
    }

    default boolean isContributing(){
        return true;
    }
}
