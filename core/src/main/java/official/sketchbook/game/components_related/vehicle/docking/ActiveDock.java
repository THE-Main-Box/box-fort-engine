package official.sketchbook.game.components_related.vehicle.docking;

import com.badlogic.gdx.physics.box2d.Joint;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;

import java.util.List;

public record ActiveDock(DockingPart local, DockingPart remote, List<Joint> joints) {

}
