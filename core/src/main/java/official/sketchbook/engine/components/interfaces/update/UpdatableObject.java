package official.sketchbook.engine.components.interfaces.update;

import official.sketchbook.engine.components.interfaces.util.Disposable;

public interface UpdatableObject extends Disposable {
    void update(float delta);
    void postUpdate();

    void initObject();
}
