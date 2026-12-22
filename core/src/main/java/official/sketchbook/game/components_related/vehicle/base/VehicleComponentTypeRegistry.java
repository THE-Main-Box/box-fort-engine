package official.sketchbook.game.components_related.vehicle.base;

import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleControllerComponent;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleBallastTankComponent;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDockComponent;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDockDoorComponent;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDoor;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleEngineComponent;

import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleButton;
import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleLever;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleLadder;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Somente tipos conhecidos podem ser construídos a partir de __type. */
public final class VehicleComponentTypeRegistry {
    private VehicleComponentTypeRegistry() {}

    private static final Map<String, Class<? extends VehicleBaseComponent>> TYPES =
        List.<Class<? extends VehicleBaseComponent>>of(
            VehicleButton.class, VehicleLever.class, VehicleLadder.class, VehicleDoor.class, VehicleDockComponent.class, VehicleDockDoorComponent.class,
            VehicleEngineComponent.class, VehicleControllerComponent.class, VehicleBallastTankComponent.class
        ).stream().collect(Collectors.toUnmodifiableMap(SaveMapper::key, Function.identity()));

    public static Map<String, Class<? extends VehicleBaseComponent>> models() { return TYPES; }

    public static Class<? extends VehicleBaseComponent> modelFor(String key) {
        return key == null ? null : TYPES.get(key);
    }

    public static VehicleBaseComponent load(SaveData data) {
        String key = data.getTypeKey();
        var type = modelFor(key);
        if (type == null) throw new IllegalArgumentException("Componente desconhecido: " + key);
        return SaveMapper.document(data, type);
    }
}
