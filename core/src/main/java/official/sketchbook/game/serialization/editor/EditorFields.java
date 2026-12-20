package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.game.components_related.vehicle.base.VehicleComponentTypeRegistry;
import official.sketchbook.game.world_gen.serialization.world.GenerationStyle;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;

import java.lang.reflect.ParameterizedType;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Relaciona os nós JSON aos tipos e identificadores declarados nos modelos. */
final class EditorFields {
    private final IdentityHashMap<JsonValue, Class<?>> types = new IdentityHashMap<>();

    private final Map<JsonValue, String> identifiers = new IdentityHashMap<>();
    private final Map<JsonValue, String> optionalNames = new IdentityHashMap<>();
    final Map<String, String> metadata = new TreeMap<>();

    String identifier(JsonValue node) {
        String key = identifiers.get(node);
        if (key == null) return null;
        var value = node.get(key);
        if (value == null || (!value.isString() && !value.isNumber())) return null;
        String text = value.asString().strip();
        return text.isEmpty() ? null : text;
    }

    String missingName(JsonValue node) {
        String key = optionalNames.get(node);
        return key != null && !node.has(key) ? key : null;
    }

    void index(JsonValue node, Class<?> model) {
        if (model == FixtureData.class) model = FixtureDataBlueprint.class;
        if (node.isObject()) {
            String key = node.getString("__type", "");
            var component = VehicleComponentTypeRegistry.modelFor(key);
            if (component != null) model = component;
            if (model == PlayerState.class && key.equals(SaveMapper.key(PlayerBlueprint.class))) {
                index(node, PlayerBlueprint.class);
            }
            if (key.equals(SaveMapper.key(GenerationStyle.Structure.class))) model = GenerationStyle.Structure.class;
            if (key.equals(SaveMapper.key(GenerationStyle.Liquid.class))) model = GenerationStyle.Liquid.class;
        }
        types.put(node, model);
        if (!node.isObject()) return;
        metadata.putIfAbsent(model.getName(), "");
        for (Class<?> c = model; c != null; c = c.getSuperclass()) {
            for (var field : c.getDeclaredFields()) {
                var spec = field.getAnnotation(SaveField.class);
                if (spec == null) continue;
                String name = spec.value().isEmpty() ? field.getName() : spec.value();
                if (spec.identifier()) {
                    String previous = identifiers.putIfAbsent(node, name);
                    if (previous != null && !previous.equals(name)) {
                        throw new IllegalArgumentException("Multiple identifiers in " + model.getName());
                    }
                    metadata.put(model.getName(), name);
                    if (!spec.required() && field.getType() == String.class) optionalNames.put(node, name);
                }
                var child = node.get(name);
                if (child == null) continue;
                if (child.isArray() && field.getGenericType() instanceof ParameterizedType list
                    && list.getActualTypeArguments()[0] instanceof Class<?> item) {
                    for (var entry : child) index(entry, item);
                } else index(child, field.getType());
            }
        }
    }

    boolean isBoolean(JsonValue node) {
        return node.isBoolean() || (types.get(node) == boolean.class && node.isString()
            && ("true".equalsIgnoreCase(node.asString()) || "false".equalsIgnoreCase(node.asString())));
    }

    void edit(JsonValue node, String text) {
        Class<?> type = types.get(node);
        if (node.isString()) {
            node.set(text);
        } else if (type == int.class || type == short.class || (node.isLong() && node.parent.isArray())) {
            int number = Integer.parseInt(text);
            if (type == short.class && number != (short) number) throw new NumberFormatException();
            node.set((long) number, null);
        } else if (node.isLong() && type == null && types.get(node.parent) != Vector2.class
            && text.matches("-?[0-9]+")) {
            node.set(Long.parseLong(text), null);
        } else {
            double number = Double.parseDouble(text);
            if (!Float.isFinite((float) number)) throw new NumberFormatException();
            node.set(number, null);
        }
    }
}
