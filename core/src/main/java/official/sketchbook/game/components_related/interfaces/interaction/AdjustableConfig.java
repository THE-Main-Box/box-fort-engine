package official.sketchbook.game.components_related.interfaces.interaction;

/** Valor que o terminal pode preparar sem acionar o alvo. */
public interface AdjustableConfig extends WiringConfig {
    AdjustableConfig adjusted(int direction);
    String displayValue();
}
