package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction;

public interface WirableObjectII {

    default void interactByWiring(){
        if(canWireInteract())
            executeWiringInteraction();
    }

    void executeWiringInteraction();

    boolean canWireInteract();

    String getId();
}
