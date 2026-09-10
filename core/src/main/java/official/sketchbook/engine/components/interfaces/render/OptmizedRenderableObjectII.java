package official.sketchbook.engine.components.interfaces.render;

import official.sketchbook.engine.components.coordinates.Transform;

public interface OptmizedRenderableObjectII extends RenderableObjectII {
    /// Valor de se estamos dentro da tela, pode ser omitido caso, mas não é recomendado
    boolean isInScreen();
    /// Função usada pelo manager de objetos renderizáveis para determinar se estamos dentro da tela ou não
    void setInScreen(boolean inScreen);

    Transform getTransform();
}
