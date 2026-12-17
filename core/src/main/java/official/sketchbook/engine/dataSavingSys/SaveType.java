package official.sketchbook.engine.dataSavingSys;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface SaveType {
    String value();
}
