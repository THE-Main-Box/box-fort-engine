package official.sketchbook.game.components_related.player;

import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import java.util.function.DoubleSupplier;

import static official.sketchbook.game.util.values.SurvivalKeys.OXYGEN;
import static official.sketchbook.game.util.values.SurvivalKeys.LIFE;

public final class BreathingComponent implements Component {
    public static final class Settings implements EmbeddedSaveData {
        @SaveField public float submersion = .85f;
        @SaveField("oxygen_per_second") public float consumption = 2;
        @SaveField("recovery_per_second") public float recovery = 8;

        @SaveField(value = "suffocation_damage_per_second", required = false) public float damage = 5;

        public void validate() {
            if (!(submersion > 0 && submersion <= 1) || !Float.isFinite(consumption)
                || !Float.isFinite(damage) || damage < 0 || !Float.isFinite(recovery) || consumption < 0 || recovery < 0)
                throw new IllegalArgumentException("Invalid breathing settings");
        }
    }

    private final SurvivalMetricsComponent metrics;
    private final DoubleSupplier immersion;
    private final Settings settings = new Settings();
    private boolean disposed;

    public BreathingComponent(SurvivalMetricsComponent metrics, DoubleSupplier immersion) {
        this.metrics = metrics;
        this.immersion = immersion;
    }

    public void configure(Settings source) {
        source.validate();
        settings.load(source.toSaveData());
    }

    public Settings snapshot() {
        var copy = new Settings();
        copy.load(settings.toSaveData());
        return copy;
    }

    @Override public void update(float delta) {
        if (!metrics.has(OXYGEN) || !(delta > 0) || !Float.isFinite(delta)) return;
        var oxygen = metrics.get(OXYGEN);
        if (!oxygen.enabled()) return;
        if (immersion.getAsDouble() < settings.submersion) {
            oxygen.add(settings.recovery * delta);
            return;
        }
        float remaining = oxygen.value() - oxygen.min();
        float airTime = remaining <= 0 ? 0 : settings.consumption == 0
            ? Float.POSITIVE_INFINITY : remaining / settings.consumption;
        oxygen.add(-settings.consumption * delta);
        if (delta > airTime && metrics.has(LIFE) && metrics.get(LIFE).enabled())
            metrics.get(LIFE).add(-settings.damage * (delta - airTime));
    }

    @Override public void initObject() {}
    @Override public void postUpdate() {}
    @Override public void nullifyReferences() {}
    @Override public void executeDispose() {}
    @Override public boolean isDisposed() { return disposed; }
    @Override public void setDisposed(boolean disposed) { this.disposed = disposed; }
}
