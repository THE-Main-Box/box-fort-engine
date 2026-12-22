package official.sketchbook.game.components_related.interfaces.interaction;

public interface WirableObjectII {

    default void interactByWiring(){
        if(canInteractByWire())
            executeWiringInteraction();
    }

    default void receiveSignal(ControlSignal signal, WireInput input) {
        interactByWiring();
    }

    void executeWiringInteraction();

    boolean canInteractByWire();

    String getId();
}
