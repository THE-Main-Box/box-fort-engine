package official.sketchbook.engine.obj_tree.vehicle_related;

import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.PhysicalObjectII;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.vehicle.VehiclePassenger;

public interface VehicleSection extends PhysicalObjectII {

    Vehicle getVehicle();

    void onPassengerEnter(VehiclePassenger passenger);
    void onPassengerExit(VehiclePassenger passenger);

    Body getInternalBody();
    Body getTriggerBody();

    float getVelX();
    float getVelY();

    boolean hasInternalArea();
}
