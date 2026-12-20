package official.sketchbook.game.util.enumerators;

import official.sketchbook.engine.dataSavingSys.SerializedEnum;

@SerializedEnum(single = "object_type")
public enum ObjectType {
    PROJECTILE,
    ENTITY,
    ENVIRONMENT,
    VEHICLE,
    DYNAMIC_INTERNAL_AREA,
    INTERACTABLE,
    INTERACTABLE_TRIGGER,
    NONE,
    HURTBOX,
    LIQUID
}
