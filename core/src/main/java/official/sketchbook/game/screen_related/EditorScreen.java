package official.sketchbook.game.screen_related;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.ScreenUtils;
import official.sketchbook.Main;
import official.sketchbook.engine.camera_related.OrthographicCameraManager;
import official.sketchbook.engine.editor.EditorTheme;
import official.sketchbook.engine.editor.EditorWorkspace;
import official.sketchbook.game.util.path.AssetsPaths;
import official.sketchbook.game.util.path.GameAssetsPaths;
import official.sketchbook.game.util.path.SerializationPaths;

public final class EditorScreen extends ScreenAdapter {
    private static final int FONT_SIZE = 14;
    private final Stage stage;
    private final EditorTheme theme;
    private InputProcessor previous;
    private final EditorWorkspace workspace;

    public EditorScreen(Main app) {
        var camera = OrthographicCameraManager.createUiCamera();
        stage = new Stage(camera.getViewport(), app.uiBatch);
        theme = new EditorTheme(Gdx.files.internal(GameAssetsPaths.MENU_FONT), FONT_SIZE);
        workspace=new EditorWorkspace(theme,
            Gdx.files.external(SerializationPaths.ROOT + SerializationPaths.Blueprints.BP_ROOT),
            Gdx.files.internal("assets.txt").readString("UTF-8").lines()
                .filter(path -> path.startsWith(AssetsPaths.BasePath.TEXTURES)).toArray(String[]::new),
            () -> app.setCurrentScreenByGameState(Main.GameState.MAIN_MENU),
            SubmarineEditorData::create,SubmarineEditorData::read,
            root -> app.testBlueprint(SubmarineEditorData.read(root)));
        stage.addActor(workspace);
    }

    public void filesDropped(String[] paths) {
        for (var path:paths) workspace.open(Gdx.files.absolute(path));
    }

    @Override public void show() {
        previous = Gdx.input.getInputProcessor();
        stage.setKeyboardFocus(stage.getActors().first());
        Gdx.input.setInputProcessor(stage);
    }

    @Override public void hide() {
        stage.unfocusAll();
        if (Gdx.input.getInputProcessor() == stage) Gdx.input.setInputProcessor(previous);
    }

    @Override public void resize(int width, int height) {
        if (width > 0 && height > 0) stage.getViewport().update(width, height, true);
    }

    @Override public void render(float delta) {
        ScreenUtils.clear(.1f, .1f, .12f, 1);
        stage.act(delta);
        stage.draw();
    }

    @Override public void dispose() {
        if (Gdx.input.getInputProcessor() == stage) hide();
        stage.dispose();
        theme.dispose();
    }
}
