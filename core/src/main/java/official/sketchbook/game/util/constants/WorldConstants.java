package official.sketchbook.game.util.constants;


import static official.sketchbook.game.util.enumerators.CollisionLayers.*;

public class WorldConstants {
    /// Tamanho das tiles em pixels
    public static final int PIXEL_CLUSTER_SIZE = 8;
    public static final int DEFAULT_ROOM_CLEANUP_TIME = 5;

    public static final class Liquid {
        public static final int WAVE_SPACING_PX = 4;
        public static final float MAX_AMPLITUDE_PX = 16f;
    }

    public static final class Docking {
        public static final float SETTLE_DISTANCE_PX = 3f;
        public static final float DEFAULT_BREAK_DISTANCE_PX = 15f;
    }

    public static class ProjectilePoolConstants {
        //        public static final int MAX_PROJECTILE_PER_POOL = 900;
        public static final int MAX_PROJECTILE_PER_POOL = 999999999;
        public static final int MAX_PROJECTILE_DESTRUCTION_PER_POOL = 900;

        public static final float POOL_CLEAN_INTERVAL_S = 8f;
        public static final float POOL_REMOVE_INTERVAL_S = 8f;
    }

    public static class ProjectileConstants {
        /// Limite de velocidade máximo para projéteis
        public static final float
            PROJECTILE_MAX_MOVE_SPEED_X = 333,
            PROJECTILE_MAX_MOVE_SPEED_Y = 333,
            PROJECTILE_MAX_MOVE_SPEED_R = 333,
            PROJECTILE_MAX_SPEED_X = 999,
            PROJECTILE_MAX_SPEED_Y = 999,
            PROJECTILE_MAX_SPEED_R = 360;

        /// Desaceleração padrão para projéteis
        public static final float
            PROJECTILE_DECELERATION_R = 10,
            PROJECTILE_DECELERATION_X = 222,
            PROJECTILE_DECELERATION_Y = 222;
    }

    public static class PlayerConstants {

        /// Dimensões do jogador
        public static final float
            WIDTH = 8,
            HEIGHT = 16;

        // World pixels, independent of sprite scale. Zero restores the original alignment.
        public static final float SPRITE_DROP_PX = 1f;

        public static final float MOVE_ACCELERATION = 100f;

        /// Valores de componente de salto
        public static final float
            JUMP_FORCE = 40,
            FALL_SPEED_AFTER_JUMP_CANCEL = 100,
            COYOTE_T = 0.1f,
            JUMP_BUFF_T = 0.2f;

        public static final float
            MAX_MOVE_SPEED_X = 100,
            MAX_MOVE_SPEED_Y = 200,
            MAX_MOVE_SPEED_R = 50,
            MAX_SPEED_X = 400,
            MAX_SPEED_Y = 900,
            MAX_SPEED_R = 50,
            X_DECELERATION = 999,
            Y_DECELERATION = 0,
            R_DECELERATION = 50;

        public static final int categoryBit =
            ALLY_ENTITY.bit() |
                LIQUID_SUBMERGEABLE.bit() |
                VEHICLE_PASSENGER.bit() |
                INTERACTABLE_TRIGGERER.bit();

        public static final int maskBit =
            SENSOR.bit() |
                ENVIRONMENT.bit() |
                PROJECTILES.bit() |
                LIQUID.bit() |
                VEHICLE.bit() |
                INTERACTABLE.bit();
    }

    public static class SubmarineConstants {

        public static final float
            DEF_MAX_MOVE_SPEED_X = 333,
            DEF_MAX_MOVE_SPEED_Y = 333,
            DEF_MAX_MOVE_SPEED_R = 333,
            DEF_MAX_SPEED_X = PlayerConstants.MAX_SPEED_X,
            DEF_MAX_SPEED_Y = PlayerConstants.MAX_SPEED_Y,
            DEF_MAX_SPEED_R = 3,
            X_DEACCELERATION = 90,
            Y_DEACCELERATION = 90,
            R_DEACCELERATION = 90;
    }

}
