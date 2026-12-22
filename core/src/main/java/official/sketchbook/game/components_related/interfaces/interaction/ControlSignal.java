package official.sketchbook.game.components_related.interfaces.interaction;

/** O pulso usa o estado atual do receptor. A alavanca fornece o estado desejado. */
public enum ControlSignal {
    PULSE, ON, OFF;

    public boolean apply(boolean current) {
        return this == PULSE ? !current : this == ON;
    }
}
