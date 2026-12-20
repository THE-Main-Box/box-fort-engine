package official.sketchbook.engine.dataSavingSys;

import java.lang.annotation.*;

/** Identifica arquivos do projeto e objetos aninhados do editor. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Editable {
    enum Kind { BLUEPRINT, STATE, EMBEDDED }
    /** Modelo da configuração serializada por ID do componente, quando houver. */
    Class<?> config() default Void.class;
    Kind kind();
    String name();
}
