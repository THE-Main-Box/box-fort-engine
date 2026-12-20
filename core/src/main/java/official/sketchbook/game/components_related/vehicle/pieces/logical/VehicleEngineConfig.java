package official.sketchbook.game.components_related.vehicle.pieces.logical;

import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.game.components_related.interfaces.interaction.WiringConfig;

@Editable(kind = Editable.Kind.EMBEDDED, name = "Engine config")
public record VehicleEngineConfig(float power, Boolean active) implements WiringConfig {
    public VehicleEngineConfig(float power) {
        this(power, null);
    }


    public SaveData toSaveData() {
        SaveData data = new SaveData().put("power", power);
        if (active != null) data.put("active", active);
        return data;
    }

    public static VehicleEngineConfig fromSaveData(SaveData data) {
        Boolean active = data.has("active") ? data.getBoolean("active", false) : null;
        return new VehicleEngineConfig(data.getFloat("power", 0f), active);
    }
}
