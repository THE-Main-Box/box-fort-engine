package official.sketchbook.engine.dataSavingSys;

import java.lang.annotation.*;

/** Chaves JSON associadas a este domínio, independentes dos nomes das constantes. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface SerializedEnum {
    String[] single() default {};
    String[] multiple() default {};
    String[] bits() default {};
}
