package official.sketchbook.game.screen_related;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.Main;
import official.sketchbook.engine.camera_related.OrthographicCameraManager;
import official.sketchbook.engine.screen_related.BaseScreen;

import static official.sketchbook.engine.camera_related.OrthographicCameraManager.createNewCamera;

public class MenuScreen extends BaseScreen {

    private OrthographicCameraManager uiCameraManager;

    public MenuScreen(Main app) {
        super(app);
    }

    @Override
    protected void initSystems() {
        super.initSystems();

        uiCameraManager = createNewCamera();

        this.updateSystem = new GameUpdateSystem(
            null,
            this
        );
        this.renderSystem = new GameRenderSystem(
            this,
            null,
            null,
            null,
            this.app.uiBatch,
            uiCameraManager.getCamera()
        );

    }

    @Override
    public void updateScreen(float delta) {
    }

    public void updateVisuals(float delta) {
        uiCameraManager.getCamera().update();

    }

    @Override
    public void drawGame(SpriteBatch batch) {
        //Não renderizamos jogo

    }

    @Override
    public void drawUI(SpriteBatch batch) {

    }

    @Override
    public void show() {
        this.app.setCurrentScreenByGameState(Main.GameState.PLAYING);
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        this.resizeUiCamera(uiCameraManager, width, height);
    }

    @Override
    public void dispose() {
        super.dispose();

    }
}

