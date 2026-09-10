package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction;

import official.sketchbook.engine.components.interact.WiringTriggererManagementComponent;

public interface WiringTriggerer {

    WiringTriggererManagementComponent getTriggerManager();

    default void shootInteractionBySelf(){
        getTriggerManager().trigger(this);
    }

    String getId();

}
