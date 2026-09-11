package official.sketchbook.game.gameObject_related.vehicle;

import java.util.List;

public interface Vehicle {
    default String getName(){
        return "";
    }
    List<? extends VehicleSection> getSections();
}
