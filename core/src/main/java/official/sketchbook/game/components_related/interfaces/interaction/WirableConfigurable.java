package official.sketchbook.game.components_related.interfaces.interaction;

public interface WirableConfigurable extends WirableObjectII{
    WiringConfig getCurrentConfiguration();
    void setCurrentConfiguration(WiringConfig newConfiguration);
}
