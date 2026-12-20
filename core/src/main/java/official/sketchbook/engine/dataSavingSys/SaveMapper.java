package official.sketchbook.engine.dataSavingSys;

import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.engine.util.serialization.persistance.SaveDataArrayUtil;
import official.sketchbook.engine.util.exceptions.SaveDataException;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import com.badlogic.gdx.math.Vector2;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Usa os conversores do SaveData e guarda apenas metadados entre carregamentos. */
public final class SaveMapper {
    private SaveMapper() {}

    private static final ClassValue<List<Binding>> SCHEMAS = new ClassValue<>() {
        @Override
        protected List<Binding> computeValue(Class<?> type) {
            var fields = new ArrayList<Binding>();
            var keys = new HashSet<String>();
            keys.add("__type");
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    SaveField spec = field.getAnnotation(SaveField.class);
                    if (spec == null) continue;
                    String key = spec.value().isEmpty() ? field.getName() : spec.value();
                    if (key.isBlank() || !keys.add(key)) {
                        throw new IllegalArgumentException("Chave inválida ou repetida em " + field + ": " + key);
                    }
                    if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())
                        || !field.trySetAccessible()) {
                        throw new IllegalArgumentException("Campo de save precisa ser mutável e acessível: " + field);
                    }
                    fields.add(new Binding(field, key, spec.required(), codec(field)));
                }
            }
            if (fields.isEmpty()) throw new IllegalArgumentException("Sem @SaveField em " + type);
            return List.copyOf(fields);
        }
    };

    public static String key(Class<?> type) {
        SaveType annotation = type.getAnnotation(SaveType.class);
        if (annotation == null || annotation.value().isBlank()) {
            throw new IllegalArgumentException("Falta @SaveType em " + type);
        }
        return annotation.value();
    }

    public static SaveData document(Object model) {
        SaveData data = model instanceof EmbeddedSaveData embedded ? embedded.toSaveData() : write(model);
        return data.putTypeKey(key(model.getClass()));
    }

    public static <T> T document(SaveData data, Class<T> type) {
        if (!key(type).equals(data.getTypeKey())) {
            throw new SaveDataException("__type", "Esperado " + key(type) + ", recebido " + data.getTypeKey());
        }
        T model;
        try {
            model = type.getConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("Falha ao criar " + type, e);
        }
        if (model instanceof EmbeddedSaveData embedded) embedded.load(data);
        else read(model, data);
        return model;
    }

    public static SaveData write(Object source) {
        SaveData data = new SaveData();
        for (Binding b : SCHEMAS.get(source.getClass())) {
            try {
                Object value = b.field.get(source);
                if (value == null && !b.required) continue;
                if (value == null) throw new SaveDataException(b.key, "Campo obrigatório nulo");
                b.codec.writer.put(data, b.key, value);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(b.field.toString(), e);
            }
        }
        return data;
    }

    /** Para campos opcionais, passe um objeto recém-criado com os valores padrão. */
    public static void read(Object target, SaveData data) {
        for (Binding b : SCHEMAS.get(target.getClass())) {
            try {
                if (!b.required && !data.has(b.key)) continue;
                if (List.class.isAssignableFrom(b.field.getType()) && !(data.raw().get(b.key) instanceof List<?>)) {
                    throw new SaveDataException(b.key, "Lista ausente ou inválida");
                }
                Object value = b.codec.reader.get(data, b.key, b.required, b.field.get(target));
                b.field.set(target, value);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(b.field.toString(), e);
            }
        }
    }

    private record Binding(Field field, String key, boolean required, Codec codec) {}
    private record Codec(Reader reader, Writer writer) {}
    private interface Reader {
        Object get(SaveData data, String key, boolean required, Object fallback);
    }
    private interface Writer {
        void put(SaveData data, String key, Object value);
    }

    @SuppressWarnings("unchecked")
    private static Codec codec(Field field) {
        Class<?> type = field.getType();
        if (type == FixtureData.class) return new Codec(
            (d, k, required, fallback) -> {
                if (required) d.getSaveDataRequired(k);
                var fixture = d.getEmbedded(k, FixtureDataBlueprint.class);
                return fixture == null ? null : fixture.toFixtureData(0, 0);
            }, (d, k, v) -> d.putEmbedded(k, FixtureDataBlueprint.toBlueprint((FixtureData) v)));
        if (type == Vector2.class) return new Codec(
            (d, k, required, fallback) -> required ? d.getVector2Required(k) : d.getVector2(k, (Vector2) fallback),
            (d, k, v) -> d.put(k, (Vector2) v));
        if (type == short.class) return new Codec(
            (d, k, required, fallback) -> (short) (required ? d.getIntRequired(k) : d.getInt(k, (short) fallback)),
            (d, k, v) -> d.put(k, (short) v));
        if (type == SaveData.class) return new Codec(
            (d, k, required, fallback) -> required ? d.getSaveDataRequired(k) : d.getSaveData(k),
            (d, k, v) -> d.put(k, (SaveData) v));
        if (type == int[].class) return new Codec(
            (d, k, required, fallback) -> SaveDataArrayUtil.fromSaveData1D(d.getSaveDataRequired(k)),
            (d, k, v) -> d.put(k, SaveDataArrayUtil.toSaveData((int[]) v)));
        if (type == int[][][].class) return new Codec(
            (d, k, required, fallback) -> !required && d.getSaveDataOrNull(k) == null ? fallback
                : SaveDataArrayUtil.fromSaveData3D(d.getSaveDataRequired(k)),
            (d, k, v) -> d.put(k, SaveDataArrayUtil.toSaveData((int[][][]) v)));
        if (EmbeddedSaveData.class.isAssignableFrom(type)) {
            var child = type.asSubclass(EmbeddedSaveData.class);
            return new Codec((d, k, required, fallback) -> {
                if (required) d.getSaveDataRequired(k);
                return d.getEmbedded(k, child);
            }, (d, k, v) -> d.putEmbedded(k, (EmbeddedSaveData) v));
        }
        if (type == int.class) return new Codec(
            (d, k, required, fallback) -> required ? d.getIntRequired(k) : d.getInt(k, (int) fallback),
            (d, k, v) -> d.put(k, (int) v));
        if (type == float.class) return new Codec(
            (d, k, required, fallback) -> required ? d.getFloatRequired(k) : d.getFloat(k, (float) fallback),
            (d, k, v) -> d.put(k, (float) v));
        if (type == boolean.class) return new Codec(
            (d, k, required, fallback) -> {
                // Alguns arquivos antigos do jogador usam strings para booleanos opcionais.
                if (!required && d.raw().get(k) instanceof String text) {
                    if ("true".equalsIgnoreCase(text)) return true;
                    if ("false".equalsIgnoreCase(text)) return false;
                }
                return required ? d.getBooleanRequired(k) : d.getBoolean(k, (boolean) fallback);
            },
            (d, k, v) -> d.put(k, (boolean) v));
        if (type.isEnum() && type.isAnnotationPresent(SerializedEnum.class)) return new Codec(
            (d, k, required, fallback) -> Enum.valueOf(type.asSubclass(Enum.class), d.getStringRequired(k)),
            (d, k, v) -> d.put(k, ((Enum<?>) v).name()));
        if (type == String.class) return new Codec(
            (d, k, required, fallback) -> required ? d.getStringRequired(k) : d.getString(k, (String) fallback),
            (d, k, v) -> d.put(k, (String) v));
        if ((type == List.class || type == ArrayList.class) && field.getGenericType() instanceof ParameterizedType list
            && list.getActualTypeArguments()[0] instanceof Class<?> item) {
            if (item == Vector2.class) return new Codec(
                (d, k, required, fallback) -> d.getVector2List(k),
                (d, k, v) -> d.putVector2List(k, (List<Vector2>) v));
            if (item == String.class) return new Codec(
                (d, k, required, fallback) -> required ? d.getStringListRequired(k) : d.getStringList(k),
                (d, k, v) -> d.putStringList(k, (List<String>) v));
            if (item == SaveData.class) return new Codec(
                (d, k, required, fallback) -> d.getList(k),
                (d, k, v) -> d.putList(k, (List<SaveData>) v));
            if (EmbeddedSaveData.class.isAssignableFrom(item)) {
                var element = item.asSubclass(EmbeddedSaveData.class);
                return new Codec((d, k, required, fallback) -> d.getEmbeddedList(k, element),
                    (d, k, v) -> d.putEmbeddedList(k, (List<? extends EmbeddedSaveData>) v));
            }
        }
        throw new IllegalArgumentException("Tipo de campo sem conversor: " + field);
    }
}
