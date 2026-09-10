package official.sketchbook.engine.components.interfaces.update;

public interface UpdateSystem {
    /// Atualização geral do manager e screen
    void update(float delta);

    int getUpdatesMetric();
    void resetUpdateMetric();

    void dispose();
}
