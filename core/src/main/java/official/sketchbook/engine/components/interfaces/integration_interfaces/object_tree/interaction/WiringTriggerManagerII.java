package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction;


import official.sketchbook.engine.components.interact.WiringTriggererManagementComponent;

public interface WiringTriggerManagerII {
    WiringTriggererManagementComponent getWiringTriggerManagerC();

    default void executeInteraction(InteractionTriggerer triggerer) {
        if (triggerer instanceof WiringTriggerer)
            getWiringTriggerManagerC().trigger((WiringTriggerer) triggerer);
    }
}
