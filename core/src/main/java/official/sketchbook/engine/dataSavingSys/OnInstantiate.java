package official.sketchbook.engine.dataSavingSys;

import java.lang.annotation.*;

/** Método público de construção. Seus parâmetros são resolvidos pelo tipo no contexto da carga. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnInstantiate {}
