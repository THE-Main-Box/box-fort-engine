package official.sketchbook.engine.dataSavingSys;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

/** Dependências locais de uma carga, nunca gravadas no JSON. */
public final class SaveContext {
    private final List<Object> dependencies;

    public SaveContext(Object... dependencies) {
        this.dependencies = List.of(dependencies);
    }

    private Object resolve(Class<?> type) {
        var matches = dependencies.stream().filter(type::isInstance).toList();
        if (matches.size() != 1) {
            throw new IllegalArgumentException("Esperada uma dependência de " + type + ", encontradas " + matches.size());
        }
        return matches.get(0);
    }

    public <T> T instantiate(Object model, Class<T> result) {
        var factories = Arrays.stream(model.getClass().getMethods())
            .filter(m -> m.isAnnotationPresent(OnInstantiate.class)).toList();
        if (factories.size() != 1 || !result.isAssignableFrom(factories.get(0).getReturnType())) {
            throw new IllegalArgumentException("Esperado um @OnInstantiate para " + result + " em " + model.getClass());
        }
        Method factory = factories.get(0);
        Object[] args = Arrays.stream(factory.getParameterTypes()).map(this::resolve).toArray();
        try {
            return result.cast(factory.invoke(model, args));
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException cause) throw cause;
            throw new IllegalStateException("Falha em " + factory, e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Método inacessível " + factory, e);
        }
    }
}
