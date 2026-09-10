package official.sketchbook;

public class PhysicsConfiguration {
    /// Pixels Per Meters, constante que determina o quantos pixels correspondem a 1 metro
    public static final float PPM = 100;

    /// Dados de configuração de física do box2d
    public static int
        POSITION_ITERATIONS,    //Iterações de posição
        VELOCITY_ITERATIONS;    //Iterações de velocidade


    static {
        VELOCITY_ITERATIONS = 12;
        POSITION_ITERATIONS = 3;

    }

    public static float toMeters(float pixels) {
        return pixels / PPM;
    }

    public static float toPixels(float meters) {
        return meters * PPM;
    }
}
