package official.sketchbook.engine.components.interfaces.util;

public interface Disposable extends com.badlogic.gdx.utils.Disposable {
    void nullifyReferences();
    void executeDispose();

    boolean isDisposed();
    void setDisposed(boolean disposed);

    default void dispose(){
        if(isDisposed()) return;

        executeDispose();
        nullifyReferences();

        setDisposed(true);
    }
}
