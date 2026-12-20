package official.sketchbook.engine.util;

/** Operações da janela em unidades lógicas, disponíveis após a inicialização do LibGDX. */
public interface WindowUtils {
    int getWidth();
    int getHeight();
    boolean isMaximized();
    boolean isMinimized();
    void maximize();
    void restore();
    void resize(int width, int height);
    void setFullscreen();
    void setWindowed(int width, int height);
}
