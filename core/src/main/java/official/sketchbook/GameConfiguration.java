package official.sketchbook;

import static official.sketchbook.game.util.constants.WorldConstants.PIXEL_CLUSTER_SIZE;

public class GameConfiguration {
    /// Escala de tempo usada nos sistemas de render e update
    public static int
        fpsTarget;

    ///Escala de atualização isolada
    public static float updateTimeScale;

    ///Escala de zoom
    public static float ZOOM;

    /// Escala de alteração de atualização de terceiros
    public static float
        animationDefaultUpdateRate,
        passengerPositionMassCalculationRate;


    ///Tamanho do viewport da tela usando clusters como referência
    public static final int
        PIXEL_CLUSTER_VIEW_WIDTH = 78,
        PIXEL_CLUSTER_VIEW_HEIGHT = 42;

    /// Dimensões do viewport da tela usando os dados básicos
    public static final float
        TOTAL_HEIGHT_PX = PIXEL_CLUSTER_SIZE * PIXEL_CLUSTER_VIEW_HEIGHT,
        TOTAL_WIDTH_PX = PIXEL_CLUSTER_SIZE * PIXEL_CLUSTER_VIEW_WIDTH;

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
