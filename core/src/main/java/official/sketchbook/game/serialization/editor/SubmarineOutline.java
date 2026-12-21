package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Os itens referenciam o JSON do Inspector. As configurações usam o ID do alvo em todo o submarino. */
public final class SubmarineOutline {
    public record Item(String title, JsonValue source, PaletteColor color, List<Item> children) {}
    private final EditorDocument document;
    private final Map<String, Editable> configs = new HashMap<>();
    public final List<PaletteColor> palette = new ArrayList<>();
    public final List<Item> roots = new ArrayList<>();

    public SubmarineOutline(EditorDocument document) {
        this.document = document;
        var sub = document.submarine();
        var colors = sub.get("palette");
        if (colors != null) {
            var entries = new ArrayList<Item>();
            for (var raw : colors) {
                var color = new PaletteColor();
                color.load(SaveDataJson.fromTree(raw));
                palette.add(color);
                entries.add(new Item(color.name + "    RGB  " + color.r + ", " + color.g + ", " + color.b,
                    raw, color, List.of()));
            }
            roots.add(new Item("Palette (" + colors.size + ")", colors, null, entries));
        }
        if (!sub.has("nodes")) return;
        for (var node : sub.get("nodes")) {
            if (node.has("component_list")) for (var component : node.get("component_list")) {
                var spec = document.editable(component);
                if (spec != null && component.has("id") && spec.config() != Void.class)
                    configs.put(component.getString("id"), spec.config().getAnnotation(Editable.class));
            }
        }
        int index = 0;
        for (var node : sub.get("nodes")) {
            var children = new ArrayList<Item>();
            for (String key : List.of("exterior", "part_list", "component_list", "images", "colors", "wiring")) {
                var data = node.get(key);
                if (data != null) children.add(item(data, 0));
                else if (key.equals("images") || key.equals("exterior")) {
                    String text = key.equals("images") ? "Images (0)" : "Outer hull (from parts)";
                    children.add(new Item(text, null, null, List.of()));
                }
            }
            roots.add(index, new Item(title(node, index+1), node, null, children));
            index++;
        }
    }

    private Item item(JsonValue value, int index) {
        var children = new ArrayList<Item>();
        int number = 0;
        for (var child : value) {
            if (child.isObject() || child.isArray()) children.add(item(child, ++number));
        }
        return new Item(title(value, index), value, null, children);
    }

    private static String number(float n) {
        float rounded = Math.round(n*100)/100f;
        return rounded == (int)rounded ? Integer.toString((int)rounded) : Float.toString(rounded);
    }

    private String title(JsonValue value, int index) {
        String parent = value.parent.name;
        if ("part_list".equals(parent)) return "Part  " + value.getString("tag","") + "    #" + value.getInt("id",index);
        if (SubmarineEdits.isGroup(value)) return value.getString("name", "Group " + index);
        if ("wirings".equals(parent))
            return "Wire  " + value.getString("triggerer_id", "?") + "  >  "
                + (value.has("target_ids") ? String.join(", ",value.get("target_ids").asStringArray()) : "");
        if ("fixtures".equals(parent)) {
            var shape = official.sketchbook.engine.world_gen.blueprint.FixtureGeometry.read(value);
            String type = value.getBoolean("is_sensor",false) ? "Sensor" : "Wall";
            return type + " " + index + "    " + shape.kind() + "    " + number(shape.width()) + " x "
                + number(shape.height()) + "    (" + number(value.getFloat("offset_x",0)) + ", " + number(value.getFloat("offset_y",0)) + ")";
        }
        if ("exterior".equals(parent))
            return "Vertex " + index + "    (" + number(value.getFloat("x",0)) + ", " + number(value.getFloat("y",0)) + ")";
        if ("images".equals(parent))
            return value.getString("asset", "Image " + index) + "    " + value.getString("width", "?")
                + " x " + value.getString("height", "?") + " px";
        if ("configs".equals(parent)) {
            var config = configs.get(value.name);
            return (config == null ? "Config" : config.name()) + "   " + value.name;
        }
        if (value.name != null && !value.name.isEmpty()) {
            String name = switch (value.name) {
                case "exterior" -> value.size == 0 ? "Outer hull (from parts)" : "Outer hull";
                case "part_list" -> "Internal parts";
                case "fixtures" -> "Walls and sensors";
                case "fix_data" -> "Collision shape";
                case "trigger_fix_data" -> "Interaction sensor";
                case "door_fix_data" -> "Door collision";
                case "configs" -> "Target settings";
                case "component_list" -> "Components";
                case "groups" -> "Command groups";
                case "images" -> "Images";
                case "colors" -> "Layer colors";
                default -> Character.toUpperCase(value.name.charAt(0)) + value.name.substring(1).replace('_', ' ');
            };
            return value.isArray() && (value.size > 0 || !"exterior".equals(value.name)) ? name + " (" + value.size + ")" : name;
        }
        var spec = document.editable(value);
        String type = spec == null ? value.getString("__type", "Item") : spec.name();
        String id = document.identifier(value);
        if (id == null) id = value.getString("name", Integer.toString(index));
        if ("component_list".equals(parent)) {
            if (value.getInt("mount_part_id",-1)>=0) type += " · Part #" + value.getInt("mount_part_id");
            String prefix = value.getString("__type","") + "_";
            if (id.startsWith(prefix)) id = id.substring(prefix.length());
        }
        return type + "  " + id;
    }
}
