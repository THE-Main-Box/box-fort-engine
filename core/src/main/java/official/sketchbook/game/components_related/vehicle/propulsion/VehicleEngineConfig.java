package official.sketchbook.game.components_related.vehicle.propulsion;

import official.sketchbook.game.components_related.interfaces.interaction.WiringConfig;

public record VehicleEngineConfig(float power, Boolean active) implements WiringConfig {
    public VehicleEngineConfig(float power) {
        this(power, null);
    }

}
