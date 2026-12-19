package official.sketchbook;

import com.badlogic.gdx.Game;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.game.screen_related.MenuScreen;
import official.sketchbook.game.screen_related.EditorScreen;
import official.sketchbook.game.screen_related.MenuStyle;
import official.sketchbook.game.screen_related.PlayScreen;

public class Main extends Game {
    public SpriteBatch gameBatch;
    public SpriteBatch uiBatch;
    public MenuStyle menuStyle;
    private MenuScreen menu;
    private EditorScreen editor;
    private PlayScreen play;
    private SubmarineBlueprint sessionBlueprint;

    public SubmarineBlueprint sessionBlueprint() { return sessionBlueprint; }
    public boolean testingBlueprint() { return sessionBlueprint != null; }

    public void testBlueprint(SubmarineBlueprint bp) {
        sessionBlueprint = bp;
        setCurrentScreenByGameState(GameState.PLAYING);
        if (play==null) throw new IllegalStateException("Could not start test. See log.");
    }

    @Override
    public void create() {
        BlueprintImages.init(Gdx.files.external(SerializationPaths.ROOT+"images"));
        gameBatch = new SpriteBatch();
        uiBatch = new SpriteBatch();
        menuStyle = new MenuStyle();
        menu = new MenuScreen(this);
        GameState.currentState = GameState.MAIN_MENU;
        updateToCurrentScreen();
    }

    public void setCurrentScreenByGameState(GameState state) {
        if (state == GameState.currentState || state == GameState.CONFIG) return;
        if (state == GameState.PAUSED && play == null) return;
        GameState.currentState = state;
        updateToCurrentScreen();
    }

    public void updateToCurrentScreen() {
        switch (GameState.currentState) {
            case MAIN_MENU -> {
                closeSession();
                sessionBlueprint = null;
                setScreen(menu);
            }
            case EDITING -> {
                closeSession();
                sessionBlueprint = null;
                if (editor == null) editor = new EditorScreen(this);
                setScreen(editor);
            }
            case PLAYING -> {
                if (play == null) {
                    try {
                        play = new PlayScreen(this);
                    } catch (RuntimeException error) {
                        Gdx.app.error("Deep Waters", "Falha ao carregar o save", error);
                        if (sessionBlueprint != null) {
                            setCurrentScreenByGameState(GameState.EDITING);
                            return;
                        }
                        setCurrentScreenByGameState(GameState.MAIN_MENU);
                        menu.showLoadError();
                        return;
                    }
                    setScreen(play);
                }
            }
            case PAUSED, CONFIG -> { /* Mantém a tela atual. */ }
        }
    }

    public void resetGame() {
        closeSession();
        GameState.currentState = GameState.PLAYING;
        updateToCurrentScreen();
    }

    private void closeSession() {
        if (play == null) return;
        setScreen(null);
        play.dispose();
        play = null;
    }

    @Override
    public void dispose() {
        closeSession();
        if (editor != null) editor.dispose();
        menu.dispose();
        menuStyle.dispose();
        BlueprintImages.dispose();
        gameBatch.dispose();
        uiBatch.dispose();
    }

    public enum GameState {
        PLAYING, CONFIG, MAIN_MENU, PAUSED, EDITING;

        public static GameState currentState = MAIN_MENU;
    }
}
