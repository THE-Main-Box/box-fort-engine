package official.sketchbook.game.components_related.vehicle.base;

import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.game.components_related.vehicle.VehicleControllerComponent;
import official.sketchbook.game.components_related.vehicle.VehicleBallastTankComponent;
import official.sketchbook.game.components_related.vehicle.VehicleDockComponent;
import official.sketchbook.game.components_related.vehicle.VehicleDockDoorComponent;
import official.sketchbook.game.components_related.vehicle.VehicleDoor;
import official.sketchbook.game.components_related.vehicle.propulsion.VehicleEngineComponent;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Somente tipos conhecidos podem ser construídos a partir de __type. */
public final class VehicleComponentTypeRegistry {
    private VehicleComponentTypeRegistry() {}

    private static final Map<String, Class<? extends VehicleBaseComponent>> TYPES =
        List.<Class<? extends VehicleBaseComponent>>of(
            VehicleDoor.class, VehicleDockComponent.class, VehicleDockDoorComponent.class,
            VehicleEngineComponent.class, VehicleControllerComponent.class, VehicleBallastTankComponent.class
        ).stream().collect(Collectors.toUnmodifiableMap(SaveMapper::key, Function.identity()));

    public static VehicleBaseComponent load(SaveData data) {
        String key = data.getTypeKey();
        var type = key == null ? null : TYPES.get(key);
        if (type == null) throw new IllegalArgumentException("Componente desconhecido: " + key);
        return SaveMapper.document(data, type);
    }
}
