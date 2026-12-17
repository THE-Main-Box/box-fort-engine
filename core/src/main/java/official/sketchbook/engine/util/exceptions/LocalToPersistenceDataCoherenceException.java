package official.sketchbook.engine.util.exceptions;

/** O documento é legível, mas não pode ser aplicado aos tipos ou às regras locais. */
public final class LocalToPersistenceDataCoherenceException extends IllegalArgumentException {
    public LocalToPersistenceDataCoherenceException(String message) {
        super(message);
    }

    public static <E extends Enum<E>> E resolve(Class<E> type, String name, String field) {
        if (name != null) {
            for (E value : type.getEnumConstants()) {
                if (value.name().equals(name)) return value;
            }
        }
        throw new LocalToPersistenceDataCoherenceException(field + ": " + type.getSimpleName() + " desconhecido '" + name + "'");
    }
}
