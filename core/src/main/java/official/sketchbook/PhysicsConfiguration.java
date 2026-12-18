package official.sketchbook;

public class PhysicsConfiguration {
    /// Pixels Per Meters, constante que determina o quantos pixels correspondem a 1 metro
    public static final float PPM = 100;

    /** A frequência física das ondas independe do FPS de renderização. */
    public static final class Waves {
        public static final int UPDATES_PER_SECOND = 120;
        public static final float MAX_DELTA_SECONDS = 0.1f;
        public static final float RESTORING = 24f;
        public static final float MAX_COURANT = 0.85f;
        public static final float MAX_SPEED_PER_AMPLITUDE = 16f;
        public static final float SLEEP_HEIGHT_PX = 0.01f;
        public static final float SLEEP_SPEED_PX = 0.05f;
        public static final int IMPACT_RADIUS = 3;
        public static final float MIN_WAKE_SPEED_PX = 5f;
        public static final float WAKE_STRENGTH = 12f;
    }

    /// Dados de configuração de física do box2d
    public static int
        POSITION_ITERATIONS,    //Iterações de posição
        VELOCITY_ITERATIONS;    //Iterações de velocidade


    static {
        VELOCITY_ITERATIONS = 12;
        POSITION_ITERATIONS = 3;

    }

    ///Divide pela escala de píxels
    public static float toMeters(float pixels) {
        return pixels / PPM;
    }

    ///Multiplica pela escala de pixels
    public static float toPixels(float meters) {
        return meters * PPM;
    }
}
