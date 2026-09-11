package official.sketchbook.game.components_related.interfaces.interaction;

public interface HoldInteractableObjectII extends InteractableObjectII {
    void interactOnHold();

    float getHoldTime();

    boolean isTriggerInteract();

    default boolean isHoldInteractable(){
        return getHoldTime() > 0;
    }
}
