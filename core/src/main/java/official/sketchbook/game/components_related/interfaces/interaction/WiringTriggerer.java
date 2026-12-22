package official.sketchbook.game.components_related.interfaces.interaction;

import official.sketchbook.game.components_related.interact.WiringTriggererManagementComponent;

public interface WiringTriggerer {

    WiringTriggererManagementComponent getTriggerManager();

    default void shootInteractionBySelf(){
        getTriggerManager().trigger(this);
    }

    default ControlSignal signal() { return ControlSignal.PULSE; }

    String getId();

}
