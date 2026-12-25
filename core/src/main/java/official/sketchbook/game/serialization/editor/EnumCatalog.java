package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import official.sketchbook.engine.dataSavingSys.SerializedEnum;
import official.sketchbook.game.util.enumerators.CollisionLayers;
import official.sketchbook.game.util.enumerators.ObjectType;

import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;
import java.io.IOException;
import java.util.*;
import java.util.function.ToIntFunction;

import static com.badlogic.gdx.utils.JsonValue.ValueType.*;

public final class EnumCatalog {
    public enum Encoding { SINGLE, MULTIPLE, BITS }

    public record Field(String domain, Encoding encoding, Map<String, Integer> options) {
        public boolean selected(JsonValue value, String name) {
            if (encoding == Encoding.BITS) {
                int bits = options.get(name);
                return bits == 0 ? value.asInt() == 0 : (value.asInt() & bits) == bits;
            }
            if (value.isArray()) {
                for (var item : value) if (name.equals(item.asString())) return true;
                return false;
            }
            return name.equals(value.asString());
        }

        public void toggle(JsonValue value, String name) {
            if (!options.containsKey(name)) throw new IllegalArgumentException(name);
            if (encoding == Encoding.SINGLE) {
                value.set(name);
            } else if (encoding == Encoding.BITS) {
                int bits = options.get(name);
                int old = value.asInt();
                value.set((long) (bits == 0 ? 0 : selected(value, name) ? old & ~bits : old | bits), null);
            } else {
                if (value.isString()) {
                    String old = value.asString();
                    value.setType(array);
                    value.addChild(new JsonValue(old));
                }
                if (selected(value, name)) {
                    for (int i = value.size - 1; i >= 0; i--) {
                        if (name.equals(value.getString(i))) value.remove(i);
                    }
                } else {
                    value.addChild(new JsonValue(name));
                }
            }
        }
    }

    private final Map<String, Field> fields = new LinkedHashMap<>();

    public EnumCatalog() {
        register(official.sketchbook.engine.util.enumerators.RoomObjectScope.class, e -> 0);
        register(ItemBlueprint.Behavior.class, e -> 0);
        register(official.sketchbook.game.world_gen.serialization.world.RoomMode.class, e -> 0);
        register(ObjectType.class, e -> 0);
        register(CollisionLayers.class, CollisionLayers::bit);
    }

    public <T extends Enum<T>> void register(Class<T> type, ToIntFunction<T> bits) {
        var spec = type.getAnnotation(SerializedEnum.class);
        if (spec == null) throw new IllegalArgumentException("Missing @SerializedEnum: " + type);
        var options = new LinkedHashMap<String, Integer>();
        for (T option : type.getEnumConstants()) options.put(option.name(), bits.applyAsInt(option));
        for (var encoding : Encoding.values()) {
            String[] keys = switch (encoding) {
                case SINGLE -> spec.single();
                case MULTIPLE -> spec.multiple();
                case BITS -> spec.bits();
            };
            var field = new Field(type.getSimpleName(), encoding, Collections.unmodifiableMap(options));
            for (String key : keys) {
                if (fields.putIfAbsent(key, field) != null) throw new IllegalArgumentException("Duplicate enum key " + key);
            }
        }
    }

    public Field field(JsonValue value, Class<?> owner) {
        if (("category".equals(value.name) || "mask".equals(value.name) || "object_type".equals(value.name))
            && owner != official.sketchbook.game.world_gen.serialization.world.GenerationStyle.Tile.class)
            return null;
        var field = fields.get(value.name);
        if (field == null) return null;
        return switch (field.encoding) {
            case SINGLE -> value.isString() ? field : null;
            case BITS -> value.isLong() ? field : null;
            case MULTIPLE -> value.isArray() || value.isString() ? field : null;
        };
    }

    public void refresh(FileHandle destination) throws IOException {
        refresh(destination, Map.of());
    }

    public void refresh(FileHandle destination, Map<String, String> identifiers) throws IOException {
        var root = new JsonValue(object);
        var domains = new JsonValue(object);
        var bindings = new JsonValue(object);
        root.addChild("enums", domains);
        root.addChild("fields", bindings);
        fields.forEach((key, field) -> {
            if (!domains.has(field.domain)) {
                var names = new JsonValue(array);
                field.options.keySet().forEach(name -> names.addChild(new JsonValue(name)));
                domains.addChild(field.domain, names);
            }
            var binding = new JsonValue(object);
            binding.addChild("enum", new JsonValue(field.domain));
            binding.addChild("encoding", new JsonValue(field.encoding.name()));
            if (field.encoding == Encoding.BITS) {
                var bits = new JsonValue(object);
                field.options.forEach((name, bit) -> bits.addChild(name, new JsonValue(bit.longValue())));
                binding.addChild("bits", bits);
            }
            bindings.addChild(key, binding);
        });
        // Mantém os modelos já visitados, sem gravar nomes das instâncias no catálogo.
        var known = new TreeMap<String, String>();
        if (destination.exists()) {
            try {
                var previous = new com.badlogic.gdx.utils.JsonReader().parse(destination).get("identifiers");
                if (previous != null && previous.isObject()) {
                    for (var entry : previous) if (entry.isString()) known.put(entry.name, entry.asString());
                }
            } catch (com.badlogic.gdx.utils.SerializationException ignored) {
                // Catálogo derivado: reconstrói a partir das anotações.
            }
        }
        identifiers.forEach((type, key) -> {
            if (key.isEmpty()) known.remove(type);
            else known.put(type, key);
        });
        var keys = new JsonValue(object);
        known.forEach((type, key) -> keys.addChild(type, new JsonValue(key)));
        root.addChild("identifiers", keys);
        String json = root.prettyPrint(JsonWriter.OutputType.json, 100);
        if (!destination.exists() || !json.equals(destination.readString("UTF-8"))) {
            EditorDocument.write(destination, json);
        }
    }
}
