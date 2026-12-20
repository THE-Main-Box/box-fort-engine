package official.sketchbook.engine.dataSavingSys;

import java.lang.annotation.*;

/** Categoria e nome apresentados no navegador de projetos. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Editable {
    enum Kind { BLUEPRINT, STATE }
    Kind kind();
    String name();
}
