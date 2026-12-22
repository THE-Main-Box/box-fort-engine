package official.sketchbook.game.components_related.survival;

import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.game.world_gen.serialization.survival.SurvivalMetricBlueprint;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SurvivalMetricsComponent implements Component {
    private final Map<String, SurvivalMetric> metrics = new LinkedHashMap<>();
    private final java.util.Collection<SurvivalMetric> view =
        java.util.Collections.unmodifiableCollection(metrics.values());
    public java.util.Collection<SurvivalMetric> values() { return view; }
    private boolean disposed;

    public void configure(List<SurvivalMetricBlueprint> definitions) {
        SurvivalMetricBlueprint.validateAll(definitions);
        metrics.clear();
        definitions.forEach(this::add);
    }

    public SurvivalMetric add(SurvivalMetricBlueprint definition) {
        var metric = new SurvivalMetric(definition);
        if (metrics.putIfAbsent(metric.id(), metric) != null)
            throw new IllegalArgumentException("Duplicate metric: " + metric.id());
        return metric;
    }

    public List<SurvivalMetricBlueprint> snapshot() {
        return metrics.values().stream().map(SurvivalMetric::snapshot).toList();
    }

    public boolean depleted(String id) {
        var metric = metrics.get(id);
        return metric != null && metric.enabled() && metric.value() <= metric.min();
    }

    public boolean has(String id) { return metrics.containsKey(id); }

    public SurvivalMetric get(String id) {
        var metric = metrics.get(id);
        if (metric == null) throw new IllegalArgumentException("Unknown metric: " + id);
        return metric;
    }

    public boolean canConsume(String id, float cost) {
        var metric = metrics.get(id);
        return metric != null && metric.canConsume(cost);
    }

    public boolean tryConsume(String id, float cost) {
        var metric = metrics.get(id);
        return metric != null && metric.tryConsume(cost);
    }

    @Override public void update(float delta) {
        if (delta <= 0 || !Float.isFinite(delta)) return;
        for (var metric : metrics.values()) metric.update(delta);
    }

    @Override public void initObject() {}
    @Override public void postUpdate() {}
    @Override public void nullifyReferences() {}
    @Override public void executeDispose() { metrics.clear(); }
    @Override public boolean isDisposed() { return disposed; }
    @Override public void setDisposed(boolean disposed) { this.disposed = disposed; }
}
