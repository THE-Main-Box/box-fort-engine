package official.sketchbook.game.components_related.survival;

import official.sketchbook.game.world_gen.serialization.survival.SurvivalMetricBlueprint;

public final class SurvivalMetric {
    private final SurvivalMetricBlueprint settings;
    // Preserve small changes across frames even when the displayed float rounds them away.
    private double value;

    public SurvivalMetric(SurvivalMetricBlueprint source) {
        source.validate();
        settings = copy(source);
        value = source.value;
    }

    private static SurvivalMetricBlueprint copy(SurvivalMetricBlueprint source) {
        var result = new SurvivalMetricBlueprint();
        result.load(source.toSaveData());
        return result;
    }

    public SurvivalMetricBlueprint snapshot() {
        var result = copy(settings);
        result.value = value();
        return result;
    }

    public String name() { return settings.name; }
    public boolean visible() { return settings.showOnHud && enabled(); }
    public int rgb() { return settings.red << 16 | settings.green << 8 | settings.blue; }
    public String id() { return settings.id; }
    public float value() { return (float) value; }
    public float min() { return settings.min; }
    public float max() { return settings.max; }
    public float rate() { return settings.ratePerSecond; }
    public boolean enabled() { return settings.enabled; }
    public void setEnabled(boolean enabled) { settings.enabled = enabled; }
    public float fraction() { return (float) ((value - min()) / ((double) max() - min())); }

    public void setRate(float rate) {
        if (!Float.isFinite(rate)) throw new IllegalArgumentException("Invalid rate");
        settings.ratePerSecond = rate;
    }

    public void set(double next) {
        if (!Double.isFinite(next)) throw new IllegalArgumentException("Invalid value");
        value = Math.max(min(), Math.min(max(), next));
    }

    public void add(float amount) { set(value + amount); }

    public boolean canConsume(float cost) {
        return enabled() && Float.isFinite(cost) && cost >= 0 && value - min() >= cost;
    }

    public boolean tryConsume(float cost) {
        if (!canConsume(cost)) return false;
        value -= cost;
        return true;
    }

    void update(float delta) {
        if (enabled() && rate() != 0) set(value + (double) rate() * delta);
    }
}
