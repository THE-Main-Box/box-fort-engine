package official.sketchbook.game.components_related.interfaces.interaction;

/** Valor que o terminal pode preparar sem acionar o alvo. */
public interface AdjustableConfig extends WiringConfig {
    AdjustableConfig adjusted(int direction);
    /** Posição no controle deslizante, de 0 a 1. */
    float fraction();
    AdjustableConfig atFraction(float fraction);
    String displayValue();
}
