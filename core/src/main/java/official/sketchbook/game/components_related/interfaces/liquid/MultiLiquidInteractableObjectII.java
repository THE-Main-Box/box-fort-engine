package official.sketchbook.game.components_related.interfaces.liquid;

import java.util.List;

public interface MultiLiquidInteractableObjectII {
    void onLiquidExit();
    void onLiquidEnter();

    void inLiquidUpdate();

    List<? extends LIOBase> getLiquidIObj();
}
