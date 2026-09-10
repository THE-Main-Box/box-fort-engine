package official.sketchbook;

import static official.sketchbook.game.util.constants.WorldConstants.TILE_SIZE_PX;

public class GameConfiguration {
    /// Escala de tempo usada nos sistemas de render e update
    public static int
        fpsTarget;

    /// Escala de alteração de atualização de terceiros
    public static float
        animationDefaultUpdateRate,
        passengerPositionMassCalculationRate,
        updateTimeScale;


    public static final int
        TILES_VIEW_WIDTH = 78,
        TILES_VIEW_HEIGHT = 42;

    /// Dimensões da tela
    public static final float
        VIRTUAL_HEIGHT_PX = TILE_SIZE_PX * TILES_VIEW_HEIGHT,
        VIRTUAL_WIDTH_PX = TILE_SIZE_PX * TILES_VIEW_WIDTH;


    public static float ZOOM;

    static {
        updateTimeScale = 1f;
        UPDATE_TARGET_FPS(60);

        updateZoom(1);
    }

    ///Como o zoom é o único valor que será alterado de fato, junto da escala, podemos fazer isso daqui
    public static void updateZoom(float newZoom){
        if(newZoom < 0) return;
        ZOOM = newZoom;
    }

    public static void UPDATE_TARGET_FPS(int newFPS) {
        fpsTarget = newFPS;

        passengerPositionMassCalculationRate = fpsTarget / 2f;
        animationDefaultUpdateRate = fpsTarget / 2f;
    }
}
