package official.sketchbook.game.world_gen.serialization.vehicle.submarine;

import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;

/** Bake pixel geometry on a private copy. Physical coefficients and directions stay unchanged. */
final class ScaledSubmarine {
    static SubmarineBlueprint apply(SubmarineBlueprint source, float factor) {
        if (factor == 1) return source;
        if (!(factor > 0 && Float.isFinite(factor))) throw new IllegalArgumentException("Invalid submarine scale");
        var tree = SaveDataJson.toTree(SaveMapper.document(source));
        resize(tree.get("nodes"), factor);
        return SaveMapper.document(SaveDataJson.fromTree(tree), SubmarineBlueprint.class);
    }

    private static void resize(JsonValue parent, float factor) {
        for (var v : parent) {
            if (v.isObject() || v.isArray()) resize(v, factor);
            else if (v.isNumber() && v.name != null) switch (v.name) {
                case "offset_x", "offset_y", "x", "y", "width", "height", "radius",
                     "margin_left", "margin_right", "margin_top", "margin_down", "margin_up",
                     "dock_radius", "pivot_x", "pivot_y", "local_x", "local_y" -> v.set(v.asFloat() * factor, null);
            }
        }
    }
}
