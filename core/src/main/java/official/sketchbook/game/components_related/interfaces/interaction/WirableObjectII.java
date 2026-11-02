package official.sketchbook.game.components_related.interfaces.interaction;

public interface WirableObjectII {

    default void interactByWiring(){
        if(canInteractByWire())
            executeWiringInteraction();
    }

    void executeWiringInteraction();

    boolean canInteractByWire();

    String getId();
}
