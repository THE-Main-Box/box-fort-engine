package official.sketchbook.game.screen_related.objectManagementSystem;

import official.sketchbook.engine.data_management.BaseGameObjectDataManager;
import official.sketchbook.engine.screen_related.BaseScreen;
import official.sketchbook.engine.screen_related.SingleThreadUpdateSystem;

public class GameUpdateSystem extends SingleThreadUpdateSystem {

    protected final BaseGameObjectDataManager gameObjectManager;

    public GameUpdateSystem(BaseGameObjectDataManager gameObjectManager, BaseScreen screen) {
        super(screen);
        this.gameObjectManager = gameObjectManager;

    }

    @Override
    protected void executeUpdate(float delta) {
        super.executeUpdate(delta);

        if (gameObjectManager != null) {
            gameObjectManager.update(delta);
            gameObjectManager.postUpdate();
        }
    }

    @Override
    protected void executeDispose() {
        if (gameObjectManager != null) {
            gameObjectManager.disposeGraphics();
            gameObjectManager.dispose();
        }
    }
}
