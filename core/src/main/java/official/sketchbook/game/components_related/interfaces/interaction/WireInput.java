package official.sketchbook.game.components_related.interfaces.interaction;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import java.util.List;

/** Entradas booleanas. A primeira é a entrada padrão de conexões antigas. */
public enum WireInput {
    DOOR("Door"), DOCK("Dock"), MOTOR("Engine");

    public final String label;
    WireInput(String label) { this.label = label; }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.TYPE)
    public @interface Ports { WireInput[] value(); }

    public static List<WireInput> ports(Class<?> type) {
        if (type == null || !WirableObjectII.class.isAssignableFrom(type)) return List.of();
        var spec = type.getAnnotation(Ports.class);
        return spec == null ? List.of() : List.of(spec.value());
    }
}
