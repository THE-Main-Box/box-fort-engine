package official.sketchbook.engine.components.interfaces.update;

public interface ManagedUpdatableObject extends UpdatableObject{
    void destroy();
    void markToDestroy();
    boolean isPendingRemoval();
}
