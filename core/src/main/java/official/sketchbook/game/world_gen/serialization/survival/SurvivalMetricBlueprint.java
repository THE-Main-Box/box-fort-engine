package official.sketchbook.game.world_gen.serialization.survival;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.game.util.values.SurvivalKeys;

import java.util.ArrayList;
import java.util.List;

public final class SurvivalMetricBlueprint implements EmbeddedSaveData {
    @SaveField(identifier = true) public String id;
    @SaveField public String name;
    @SaveField public float value = 100;
    @SaveField public float min;
    @SaveField public float max = 100;
    @SaveField("rate_per_second") public float ratePerSecond;
    @SaveField public boolean enabled = true;
    @SaveField("show_on_hud") public boolean showOnHud = true;
    @SaveField public int red = 255;
    @SaveField public int green = 255;
    @SaveField public int blue = 255;

    public SurvivalMetricBlueprint() {}

    public SurvivalMetricBlueprint(String id) {
        this.id = id;
        name = id;
        int rgb = switch (id) {
            case SurvivalKeys.LIFE -> 0xFF867B;
            case SurvivalKeys.OXYGEN -> 0x69CBFF;
            case SurvivalKeys.ENERGY -> 0x66E3DC;
            default -> 0xFFFFFF;
        };
        red = rgb >> 16;
        green = (rgb >> 8) & 255;
        blue = rgb & 255;
    }

    public static List<String> presets() {
        return List.of(SurvivalKeys.LIFE, SurvivalKeys.OXYGEN, SurvivalKeys.ENERGY,
            SurvivalKeys.INTEGRITY, SurvivalKeys.TEMPERATURE, SurvivalKeys.PRESSURE, SurvivalKeys.FUEL);
    }

    public static List<SurvivalMetricBlueprint> playerDefaults() {
        var metrics = new ArrayList<SurvivalMetricBlueprint>();
        for (var id : List.of(SurvivalKeys.LIFE, SurvivalKeys.OXYGEN, SurvivalKeys.ENERGY))
            metrics.add(new SurvivalMetricBlueprint(id));
        return metrics;
    }

    public void validate() {
        if (id == null || id.isBlank() || !id.equals(id.strip()))
            throw new IllegalArgumentException("Invalid metric ID");
        if (!Float.isFinite(value) || !Float.isFinite(min) || !Float.isFinite(max)
            || !Float.isFinite(ratePerSecond) || min >= max || value < min || value > max)
            throw new IllegalArgumentException(id + ": check value, range and rate");
        if (red < 0 || red > 255 || green < 0 || green > 255 || blue < 0 || blue > 255)
            throw new IllegalArgumentException(id + ": RGB must be 0–255");
    }

    public static void validateAll(List<SurvivalMetricBlueprint> metrics) {
        var ids = new java.util.HashSet<String>();
        for (var metric : metrics) {
            metric.validate();
            if (!ids.add(metric.id)) throw new IllegalArgumentException("Duplicate metric: " + metric.id);
        }
    }
}
