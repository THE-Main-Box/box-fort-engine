package official.sketchbook.game.components_related.interfaces.interaction;


import official.sketchbook.engine.util.serialization.instantiation.SaveData;

public interface SerializableWirableConfigurable extends WirableConfigurable{
    // VehicleBaseComponent (ou uma interface WirableConfigurable-adjacent)
    default SaveData saveWiringConfig(WiringConfig config) { return null; } // sem config por padrão
    default void loadWiringConfig(SaveData data) { } // no-op por padrão
}
