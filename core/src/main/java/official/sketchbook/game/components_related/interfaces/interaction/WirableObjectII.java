package official.sketchbook.game.components_related.interfaces.interaction;

public interface WirableObjectII {

    default void interactByWiring(){
        if(canWireInteract())
            executeWiringInteraction();
    }

    void executeWiringInteraction();

    boolean canWireInteract();

    String getId();
}
