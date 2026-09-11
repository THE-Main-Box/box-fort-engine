package official.sketchbook.game.components_related.interfaces.vehicle;


import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.PhysicalObjectII;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.game.components_related.vehicle.passenger.VehiclePassengerPhysicsComponent;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;

public interface VehiclePassenger extends PhysicalObjectII {
    VehiclePassengerPhysicsComponent getVehiclePassengerPhysicsC();

    void onSectionChanged(VehicleSection oldSection, VehicleSection newSection);

    void onVehicleEnter(VehicleSection newSection);

    void onVehicleExit(VehicleSection newSection);

    MovementComponent getMoveC();

}
