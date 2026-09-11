package official.sketchbook.game.components_related.interfaces.interaction;


import official.sketchbook.game.components_related.interact.WiringTriggererManagementComponent;

public interface WiringTriggerManagerII {
    WiringTriggererManagementComponent getWiringTriggerManagerC();

    default void executeInteraction(InteractionTriggerer triggerer) {
        if (triggerer instanceof WiringTriggerer)
            getWiringTriggerManagerC().trigger((WiringTriggerer) triggerer);
    }
}
