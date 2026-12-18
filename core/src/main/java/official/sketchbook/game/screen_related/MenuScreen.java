package official.sketchbook.game.screen_related;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.AppConfiguration;
import official.sketchbook.Main;
import official.sketchbook.engine.camera_related.OrthographicCameraManager;
import official.sketchbook.engine.screen_related.BaseScreen;

import static official.sketchbook.Main.GameState.*;

public class MenuScreen extends BaseScreen {
    private static final int BACKGROUND_PIXEL_SIZE = 2;
    private static final int SEABED_LAYERS = 3;
    private static final int SCENERY_SEED = 42;
    private OrthographicCameraManager camera;
    private MenuPanel mainMenu, editor;
    private boolean loadError;
    private Texture background;

    public MenuScreen(Main app) {
        super(app);
    }

    @Override
    protected void initSystems() {
        super.initSystems();
        camera = OrthographicCameraManager.createUiCamera();
        background = createBackground();
        mainMenu = new MenuPanel(app.menuStyle, camera, "Deep Waters", "Play", "Edit");
        editor = new MenuPanel(app.menuStyle, camera, "Editor", "Return to Menu");

        updateSystem = new GameUpdateSystem(null, this);
        renderSystem = new GameRenderSystem(this, null, null, null, app.uiBatch, camera.getCamera());
    }

    // Cenário estático do menu, gerado uma vez sem carregar a sala.
    private static Texture createBackground() {
        int width = Math.max(1, AppConfiguration.windowed_width / BACKGROUND_PIXEL_SIZE);
        int height = Math.max(1, AppConfiguration.windowed_height / BACKGROUND_PIXEL_SIZE);
        Pixmap sea = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        float lightDepth = height / 4f;
        for (int y = 0; y < height; y++) {
            float light = (float) Math.exp(-y / lightDepth);
            sea.setColor(0.018f, 0.08f + 0.34f * light, 0.14f + 0.39f * light, 1);
            sea.drawLine(0, y, width - 1, y);
        }
        var random = new java.util.Random(SCENERY_SEED);
        int surfaceBand = Math.max(1, height / 15);
        int particles = width * height / 350;
        for (int i = 0; i < particles; i++) {
            int x = random.nextInt(width);
            int y = random.nextInt(height);
            sea.setColor(0.48f, 0.93f, 1f, random.nextFloat() * 0.38f);
            sea.drawLine(x, y, x + (y < surfaceBand ? random.nextInt(surfaceBand) : 0), y);
        }
        for (int layer = 0; layer < SEABED_LAYERS; layer++) {
            sea.setColor(0.018f, 0.16f - layer * 0.057f, 0.23f - layer * 0.074f, 1);
            for (int x = 0; x < width; x++) {
                float u = (float) x / width;
                float depth = 0.85f + layer * 0.07f - Math.abs(u - 0.5f) / 3
                    + (float) (0.038 * Math.sin(u * 17 + layer * 2) + 0.017 * Math.cos(u * 58));
                int y = Math.round(depth * height) + random.nextInt(4);
                sea.drawLine(x, y, x, height - 1);
            }
        }
        Texture texture = new Texture(sea);
        sea.dispose();
        return texture;
    }

    @Override
    public void render(float delta) {
        if (currentState == EDITING) {
            if (editor.input() == 0 || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
                app.setCurrentScreenByGameState(MAIN_MENU);
            }
        } else {
            int choice = mainMenu.input();
            if (choice == 0) app.setCurrentScreenByGameState(PLAYING);
            if (choice == 1) app.setCurrentScreenByGameState(EDITING);
        }
        if (app.getScreen() == this) super.render(delta);
    }

    @Override
    public void drawUI(SpriteBatch batch) {
        batch.draw(background, 0, 0, screenWidthInPx, screenHeightInPx);
        if (currentState == EDITING) {
            editor.draw(batch, false, "Editor em desenvolvimento");
        } else {
            mainMenu.draw(batch, false, loadError ? "Falha ao carregar o save. Corrija o arquivo e tente Play." : null);
        }
    }

    public void showLoadError() { loadError = true; }

    @Override
    public void show() {
        loadError = false;
        mainMenu.reset();
        editor.reset();
    }

    @Override public void updateVisuals(float delta) {}
    @Override public void drawGame(SpriteBatch batch) {}

    @Override
    public void resize(int width, int height) {
        resizeUiCamera(camera, width, height);
        mainMenu.resize();
        editor.resize();
    }

    @Override
    public void dispose() {
        background.dispose();
        super.dispose();
    }
}
