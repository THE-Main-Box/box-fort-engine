package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.vehicle;


import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.PhysicalObjectII;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.physics.VehiclePassengerPhysicsComponent;
import official.sketchbook.engine.obj_tree.vehicle_related.VehicleSection;

public interface VehiclePassenger extends PhysicalObjectII {
    VehiclePassengerPhysicsComponent getVehiclePassengerPhysicsC();

    void onSectionChanged(VehicleSection oldSection, VehicleSection newSection);

    void onVehicleEnter(VehicleSection newSection);

    void onVehicleExit(VehicleSection newSection);

    MovementComponent getMoveC();

}
