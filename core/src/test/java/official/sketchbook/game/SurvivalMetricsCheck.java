package official.sketchbook.game;

import com.badlogic.gdx.files.FileHandle;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import official.sketchbook.game.serialization.editor.EditorDocument;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;

import java.nio.file.Files;

import static official.sketchbook.game.util.values.SurvivalKeys.*;

public final class SurvivalMetricsCheck {
    public static void main(String[] args) throws Exception {
        InventoryCheck.run();
        var legacy = SaveMapper.document(new PlayerBlueprint());
        legacy.raw().remove("survival_metrics");
        var bp = SaveMapper.document(legacy, PlayerBlueprint.class);
        var metrics = new SurvivalMetricsComponent();
        metrics.configure(bp.survivalMetrics);
        var energy = metrics.get(ENERGY);
        assert metrics.has(OXYGEN) && metrics.has(LIFE);
        assert !metrics.tryConsume("missing", 1);
        assert !metrics.tryConsume(ENERGY, -3);
        assert !metrics.tryConsume(ENERGY, Float.NaN);
        assert !metrics.tryConsume(ENERGY, 101);
        assert energy.value() == 100;
        assert metrics.tryConsume(ENERGY, 20);
        energy.setRate(-5);
        metrics.update(0.5f);
        assert energy.value() == 77.5f;
        energy.setEnabled(false);
        metrics.update(2);
        assert !metrics.tryConsume(ENERGY, 1) && energy.value() == 77.5f;
        var state = new PlayerState();
        state.player = new PlayerBlueprint();
        state.player.survivalMetrics = metrics.snapshot();
        energy.setEnabled(true);
        energy.add(-500);
        assert energy.value() == 0;
        energy.setRate(10);
        metrics.update(12);
        assert energy.fraction() == 1;
        assert bp.survivalMetrics.get(2).ratePerSecond == 0;
        var json = SaveDataJson.toJson(SaveMapper.document(state));
        metrics.configure(PlayerState.fromSave(SaveDataJson.fromJson(json)).player.survivalMetrics);
        assert metrics.get(ENERGY).value() == 77.5f && !metrics.get(ENERGY).enabled();

        var path = Files.createTempFile("player", ".json");
        try {
            var file = new FileHandle(path.toFile());
            Files.writeString(path, SaveDataJson.toJson(legacy));
            var editor = new EditorDocument(file, PlayerBlueprint.class);
            var list = editor.root.get("survival_metrics");
            var collection = editor.collection(list);
            var custom = collection.add(list, "heat");
            editor.indexChanges();
            editor.edit(custom.get("rate_per_second"), "-2.25");
            editor.edit(custom.get("red"), "42");
            collection.duplicate(custom);
            collection.move(list, 4, -1);
            editor.indexChanges();
            assert editor.identifier(list.get(3)).equals("heat_copy");
            editor.save();
            var saved = Files.readString(path);
            var loaded = SaveMapper.document(SaveDataJson.fromJson(saved), PlayerBlueprint.class);
            assert loaded.survivalMetrics.get(3).red == 42;
            assert loaded.survivalMetrics.get(4).ratePerSecond == -2.25f;
            editor.edit(custom.get("id"), LIFE);
            try {
                editor.save();
                throw new AssertionError("Duplicate ID accepted");
            } catch (IllegalArgumentException expected) {
                assert Files.readString(path).equals(saved);
            }
            while (list.size > 0) list.remove(0);
            editor.save();
            assert new EditorDocument(file, PlayerBlueprint.class).root.get("survival_metrics").size == 0;
        } finally {
            Files.deleteIfExists(path);
        }
    }
}
