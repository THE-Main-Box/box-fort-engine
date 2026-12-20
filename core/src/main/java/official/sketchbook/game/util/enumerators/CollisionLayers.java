package official.sketchbook.game.util.enumerators;

import official.sketchbook.engine.dataSavingSys.SerializedEnum;

@SerializedEnum(multiple = {"category", "mask"}, bits = {"category_bit", "mask_bit"})
public enum CollisionLayers {
    ENVIRONMENT(1),
    ALLY_ENTITY(1 << 1),
    ENEMY_ENTITY(1 << 2),
    ALLY_PROJECTILE(1 << 3),
    ENEMY_PROJECTILE(1 << 4),
    SENSOR(1 << 5),
    LIQUID(1 << 6),
    LIQUID_SUBMERGEABLE(1 << 7),
    VEHICLE(1 << 8),
    VEHICLE_PASSENGER(1 << 9),
    INTERACTABLE(1 << 10),
    INTERACTABLE_TRIGGERER(1 << 11),
    DOCK(1 << 12),
    NONE(0),
    ENTITIES(
        ALLY_ENTITY.bit() |
            ENEMY_ENTITY.bit()
    ),
    PROJECTILES(
        ALLY_PROJECTILE.bit() |
            ENEMY_PROJECTILE.bit()
    ),
    ALL(
        ENTITIES.bit() |
            PROJECTILES.bit() |
            SENSOR.bit() |
            ENVIRONMENT.bit()
    );

    private final short bit;

    CollisionLayers(int bit) {
        this.bit = (short) bit;
    }

    public short bit() {
        return bit;
    }
}
