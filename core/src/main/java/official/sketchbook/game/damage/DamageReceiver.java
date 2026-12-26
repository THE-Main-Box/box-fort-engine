package official.sketchbook.game.damage;

import official.sketchbook.game.components_related.interfaces.survival.SurvivalMetrics;
import official.sketchbook.game.components_related.survival.SurvivalMetric;
import static official.sketchbook.game.util.values.SurvivalKeys.LIFE;

public interface DamageReceiver extends SurvivalMetrics {
    default SurvivalMetric life() {
        var metrics=getSurvivalMetricsC();
        return metrics.has(LIFE) ? metrics.get(LIFE) : null;
    }

    default void onDamageReceive(Damage.Hit hit) {}
}
