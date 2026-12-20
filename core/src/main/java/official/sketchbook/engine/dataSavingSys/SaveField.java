package official.sketchbook.engine.dataSavingSys;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface SaveField {
    String value() default "";
    /** Campos opcionais usam o valor inicial do objeto como padrão. */
    boolean required() default true;
    /** Campo escalar usado como rótulo deste objeto no editor. */
    boolean identifier() default false;
}
