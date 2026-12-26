package official.sketchbook.game.serialization.editor;

import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;
import official.sketchbook.game.util.constants.WorldConstants.PlayerConstants;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.world_gen.serialization.inventory.LegacyInventory;
import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;
import official.sketchbook.game.world_gen.serialization.inventory.SonarProfile;
import official.sketchbook.game.world_gen.serialization.inventory.GrappleProfile;
import official.sketchbook.game.world_gen.serialization.inventory.FlashlightProfile;
import official.sketchbook.game.components_related.player.BreathingComponent;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.game.components_related.vehicle.base.VehicleComponentTypeRegistry;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleBallastTankComponent;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;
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

    final Map<JsonValue, EditorCollection> collections = new IdentityHashMap<>();

    private final java.util.Set<JsonValue> requiredLabels =
        java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<JsonValue, String> identifiers = new IdentityHashMap<>();
    private final Map<JsonValue, String> optionalNames = new IdentityHashMap<>();
    final Map<String, String> metadata = new TreeMap<>();

    Class<?> model(JsonValue node) { return types.get(node); }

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

    // As opções novas ficam disponíveis também nos documentos anteriores ao gradiente.
    void prepareLiquid(JsonValue node) {
        if (types.get(node) != GenerationStyle.Liquid.class) return;
        if (!node.has("red")) node.addChild("red", new JsonValue(30));
        if (!node.has("green")) node.addChild("green", new JsonValue(128));
        if (!node.has("blue")) node.addChild("blue", new JsonValue(195));
        if (!node.has("opacity")) node.addChild("opacity", new JsonValue(1.0));
        if (!node.has("gradient")) {
            var gradient = new JsonValue(JsonValue.ValueType.object);
            for (String key : new String[]{"red", "green", "blue"}) gradient.addChild(key, new JsonValue(node.getInt(key)));
            gradient.addChild("surface_opacity", new JsonValue(120.0 / 255));
            gradient.addChild("bottom_opacity", new JsonValue(75.0 / 255));
            node.addChild("gradient", gradient);
        }
        var gradient = node.get("gradient");
        if (!gradient.has("same_color_gradient_shadow")) gradient.addChild("same_color_gradient_shadow", new JsonValue(false));
        if (!gradient.has("gradient_shadow_scale")) gradient.addChild("gradient_shadow_scale", new JsonValue(1.0));
        index(node, GenerationStyle.Liquid.class);
    }

    void index(JsonValue node, Class<?> model) {
        if (model == FixtureData.class) model = FixtureDataBlueprint.class;
        if (node.isObject()) {
            String key = node.getString("__type", "");
            if (key.equals(SaveMapper.key(PlayerState.class))) model = PlayerState.class;
            if (key.equals(SaveMapper.key(SubmarineState.class))) model = SubmarineState.class;
            if (model == PlayerBlueprint.class) {
                if (!node.has("sprite_drop_px"))
                    node.addChild("sprite_drop_px",new JsonValue(PlayerConstants.SPRITE_DROP_PX));
                if (!node.has("step_up")) node.addChild("step_up",SaveDataJson.toTree(
                    new official.sketchbook.game.components_related.physics.StepUpComponent.Settings().toSaveData()));
                if (!node.has("width")) node.addChild("width",new JsonValue(PlayerConstants.WIDTH));
                if (!node.has("height")) node.addChild("height",new JsonValue(PlayerConstants.HEIGHT));
            }
            if ((model == PlayerBlueprint.class || model == SubmarineState.class) && !node.has("scale"))
                node.addChild("scale", new JsonValue(1f));
            if (model == GenerationStyle.Tile.class) {
                if (!node.has("red")) node.addChild("red", new JsonValue(82));
                if (!node.has("green")) node.addChild("green", new JsonValue(110));
                if (!node.has("blue")) node.addChild("blue", new JsonValue(132));
            }
            if ((model == PlayerState.class || model == SubmarineState.class) && !node.has("spawn_point"))
                node.addChild("spawn_point", new JsonValue(""));
            if (model == official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint.class
                || model == official.sketchbook.game.world_gen.serialization.world.RoomState.class) {
                for (String field : java.util.List.of("spawn_points", "exits", "placements"))
                    if (!node.has(field)) node.addChild(field, new JsonValue(JsonValue.ValueType.array));
            }
            if (!node.has("room_scope") && (model == PlayerBlueprint.class
                || model == official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint.class))
                node.addChild("room_scope", new JsonValue("GLOBAL"));
            var component = VehicleComponentTypeRegistry.modelFor(key);
            if (component != null) model = component;
            if (node.has("weld_points") && node.has("local_orientation") && !node.has("dock_radius"))
                node.addChild("dock_radius",new JsonValue(20.0));
            if (component == VehicleBallastTankComponent.class && !node.has("flow_kg_s"))
                node.addChild("flow_kg_s",new JsonValue(VehicleBallastTankComponent.DEFAULT_FLOW_KG_S));
            if ("vehicle_button".equals(key)) node.remove("pulse_seconds");
            if ("base_vehicle_docking_part".equals(key) || "vehicle_dock_door".equals(key)) {
                node.remove("disable_remaining");
                node.remove("open_remaining");
                if (node.has("forced_open")) {
                    if (!node.has("door_open")) node.addChild("door_open",new JsonValue(node.getBoolean("forced_open")));
                    node.remove("forced_open");
                }
            }
            if (model == PlayerState.class && key.equals(SaveMapper.key(PlayerBlueprint.class))) {
                index(node, PlayerBlueprint.class);
            }
            if (model == PlayerBlueprint.class && (!node.has("survival_metrics") || !node.has("inventory") || !node.has("breathing"))) {
                var defaults = official.sketchbook.engine.util.serialization.persistance.SaveDataJson
                    .toTree(new PlayerBlueprint().toSaveData());
                for (String field : java.util.List.of("survival_metrics", "inventory", "breathing"))
                    if (!node.has(field)) node.addChild(field, defaults.remove(field));
            }
            if (model == PlayerBlueprint.class) {
                var inventory = SaveDataJson.fromTree(node.get("inventory"));
                if (LegacyInventory.upgrade(inventory)) {
                    node.remove("inventory");
                    node.addChild("inventory", SaveDataJson.toTree(inventory));
                }
            }
            if (model == ItemBlueprint.class) {
                if (!node.has("mass_kg")) node.addChild("mass_kg", new JsonValue(ItemBlueprint.DEFAULT_MASS));
                String behavior = node.getString("item_behavior", "");
                if (behavior.equals("GRAPPLING_HOOK") && !node.has("grapple"))
                    node.addChild("grapple", SaveDataJson.toTree(new GrappleProfile().toSaveData()));
                if (behavior.equals("SONAR") && !node.has("sonar"))
                    node.addChild("sonar", SaveDataJson.toTree(new SonarProfile().toSaveData()));
                if (behavior.equals("FLASHLIGHT") && !node.has("flashlight"))
                    node.addChild("flashlight", SaveDataJson.toTree(new FlashlightProfile().toSaveData()));
            }
            if (model == SonarProfile.class || model == FlashlightProfile.class) {
                if (!node.has("origin_x_m")) node.addChild("origin_x_m", new JsonValue(0f));
                if (!node.has("origin_y_m")) node.addChild("origin_y_m", new JsonValue(0f));
            }
            if ((model == SonarProfile.class || model == FlashlightProfile.class) && !node.has("player_rgb"))
                node.addChild("player_rgb", SaveDataJson.toTree(new SonarProfile().player.toSaveData()));
            if (model == FlashlightProfile.class && !node.has("mouse_aim"))
                node.addChild("mouse_aim", new JsonValue(false));
            if (model == FlashlightProfile.class && !node.has("map_interval_seconds"))
                node.addChild("map_interval_seconds", new JsonValue(new FlashlightProfile().mapInterval));
            if (model == SonarProfile.class && !node.has("propagation_m_per_second")) {
                var defaults = SaveDataJson.toTree(new SonarProfile().toSaveData());
                for (String field : java.util.List.of("propagation_m_per_second", "reveal_seconds", "effect_rgb", "opacity"))
                    if (!node.has(field)) node.addChild(field, defaults.remove(field));
            }
            if (model == BreathingComponent.Settings.class && !node.has("suffocation_damage_per_second"))
                node.addChild("suffocation_damage_per_second",new JsonValue(new BreathingComponent.Settings().damage));
            if (key.equals(SaveMapper.key(GenerationStyle.Structure.class))) model = GenerationStyle.Structure.class;
            if (key.equals(SaveMapper.key(GenerationStyle.Liquid.class))) {
                model = GenerationStyle.Liquid.class;
                if (!node.has("room_scope")) node.addChild("room_scope", new JsonValue("LOCAL"));
                if (!node.has("viscosity")) node.addChild("viscosity",new JsonValue(LiquidData.WATER_VISCOSITY));
            }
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
                if (spec.required() && (spec.identifier() || name.equals("name")) && child.isString())
                    requiredLabels.add(child);
                if (child.isArray() && field.getGenericType() instanceof ParameterizedType list
                    && list.getActualTypeArguments()[0] instanceof Class<?> item) {
                    var collection = EditorCollection.forType(item);
                    if (collection != null) collections.put(child, collection);
                    for (var entry : child) index(entry, item);
                } else index(child, field.getType());
            }
        }
    }

    String display(JsonValue node) {
        if (types.get(node) == float.class && node.isNumber()) return Float.toString(node.asFloat());
        if (types.get(node) == int.class && node.isNumber()) return Integer.toString(node.asInt());
        return node.asString();
    }

    boolean isBoolean(JsonValue node) {
        return node.isBoolean() || (types.get(node) == boolean.class && node.isString()
            && ("true".equalsIgnoreCase(node.asString()) || "false".equalsIgnoreCase(node.asString())));
    }

    void edit(JsonValue node, String text) {
        Class<?> type = types.get(node);
        if (node.isString()) {
            if (text.isBlank() && requiredLabels.contains(node))
                throw new IllegalArgumentException("Required identifier");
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
