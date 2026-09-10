package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.liquid;


import official.sketchbook.engine.components.physics.LiquidInteractionComponent;

public interface LIOBase {
    void onLiquidExit();
    void onLiquidEnter();

    void inLiquidUpdate();

    LiquidInteractionComponent getLiquidInteractionC();
}
