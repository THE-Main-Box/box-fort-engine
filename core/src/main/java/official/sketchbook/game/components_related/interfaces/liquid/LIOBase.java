package official.sketchbook.game.components_related.interfaces.liquid;


import official.sketchbook.game.components_related.physics.liquid.LiquidInteractionComponent;

public interface LIOBase {
    void onLiquidExit();
    void onLiquidEnter();

    void inLiquidUpdate();

    LiquidInteractionComponent getLiquidInteractionC();
}
