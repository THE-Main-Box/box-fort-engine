package official.sketchbook.game.serialization.editor;

import official.sketchbook.engine.world_gen.blueprint.room.SpawnPoint;
import official.sketchbook.engine.world_gen.blueprint.room.RoomExit;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.world_gen.serialization.survival.SurvivalMetricBlueprint;

import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** Only explicitly registered lists expose structural editing in the inspector. */
public record EditorCollection(String identifier, List<String> presets,
                               Function<String, EmbeddedSaveData> factory) {
    private static final EditorCollection METRICS = new EditorCollection("id",
        SurvivalMetricBlueprint.presets(), SurvivalMetricBlueprint::new);

    private static final EditorCollection ITEMS = new EditorCollection("id",
        List.of("Sonar", "Lanterna", "Grappling Hook"), ItemBlueprint::preset);

    static EditorCollection forType(Class<?> element) {
        if (element == SpawnPoint.class) return new EditorCollection("id", List.of("spawn"), key -> new SpawnPoint());
        if (element == RoomExit.class) return new EditorCollection("id", List.of("exit"), key -> new RoomExit());
        if (element == ItemBlueprint.class) return ITEMS;
        return element == SurvivalMetricBlueprint.class ? METRICS : null;
    }

    private String unique(JsonValue list, String base) {
        var ids = new java.util.HashSet<String>();
        if (this == ITEMS) {
            for (var container : list.parent.parent)
                if (container.has("items")) for (var entry : container.get("items"))
                    ids.add(entry.getString(identifier, ""));
        } else for (var entry : list) ids.add(entry.getString(identifier, ""));
        String id = base;
        for (int i = 2; ids.contains(id); i++) id = base + "_" + i;
        return id;
    }

    public JsonValue add(JsonValue list, String base) {
        var item = SaveDataJson.toTree(factory.apply(base).toSaveData());
        item.get(identifier).set(unique(list, base));
        list.addChild(item);
        return item;
    }

    public JsonValue duplicate(JsonValue item) {
        var copy = new JsonReader().parse(item.toJson(JsonWriter.OutputType.json));
        copy.get(identifier).set(unique(item.parent, item.getString(identifier) + "_copy"));
        if (this == ITEMS) {
            copy.get("active").set(false);
            copy.get("selected").set(false);
        }
        item.parent.addChild(copy);
        return copy;
    }

    public void move(JsonValue list, int index, int offset) {
        int target = index + offset;
        if (target < 0 || target >= list.size) return;
        var entries = new ArrayList<JsonValue>();
        for (var entry : list) entries.add(entry);
        Collections.swap(entries, index, target);
        while (list.size > 0) list.remove(0);
        for (var entry : entries) {
            entry.prev = entry.next = null;
            list.addChild(entry);
        }
    }
}
