package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.GdxRuntimeException;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;

import java.util.HashMap;
import java.util.Map;

/** Apenas modelos registrados e marcados podem ser abertos pelo editor. */
public final class ProjectFileTypes {
    private final Map<String, Editable> types = new HashMap<>();
    private final Map<Editable, Class<?>> models = new HashMap<>();

    public ProjectFileTypes(Class<?>... models) {
        for (var model : models) {
            var editable = model.getAnnotation(Editable.class);
            if (editable == null || editable.kind() == Editable.Kind.EMBEDDED) continue;
            types.put(SaveMapper.key(model), editable);
            this.models.put(editable, model);
        }
    }

    public Class<?> model(Editable type) { return models.get(type); }

    public java.util.List<Editable> blueprints() {
        return models.keySet().stream().filter(t -> t.kind() == Editable.Kind.BLUEPRINT)
            .sorted(java.util.Comparator.comparing(Editable::name)).toList();
    }

    public static ProjectFileTypes defaults() {
        return new ProjectFileTypes(PlayerBlueprint.class, PlayerState.class, RoomBlueprint.class,
            WorldSave.class, SubmarineBlueprint.class, SubmarineState.class);
    }

    public Editable identify(FileHandle file) {
        try {
            var root = new JsonReader().parse(file);
            if (!root.isObject() || !root.has("__type") || !root.get("__type").isString()) return null;
            String key = root.getString("__type");
            // O formato antigo do jogador tinha posição e BP no mesmo nível.
            if (SaveMapper.key(PlayerBlueprint.class).equals(key)
                && root.has("x") && root.has("y") && root.has("z")) {
                key = SaveMapper.key(PlayerState.class);
            }
            return types.get(key);
        } catch (GdxRuntimeException | SecurityException error) {
            return null;
        }
    }
}
