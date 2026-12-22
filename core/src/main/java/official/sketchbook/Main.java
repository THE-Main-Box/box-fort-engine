package official.sketchbook;

import com.badlogic.gdx.Game;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.game.util.path.SerializationPaths;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.game.screen_related.screens.MenuScreen;
import official.sketchbook.game.screen_related.screens.EditorScreen;
import official.sketchbook.game.screen_related.screens.PlayScreen;

public class Main extends Game {
    public SpriteBatch gameBatch;
    public SpriteBatch uiBatch;
    private MenuScreen menu;
    private EditorScreen editor;
    private PlayScreen play;
    private GameState sessionOrigin = GameState.MAIN_MENU;

    @Override
    public void create() {
        BlueprintImages.init(Gdx.files.external(SerializationPaths.ROOT+"images"));
        gameBatch = new SpriteBatch();
        uiBatch = new SpriteBatch();
        menu = new MenuScreen(this);
        GameState.currentState = GameState.MAIN_MENU;
        updateToCurrentScreen();
    }

    public void setCurrentScreenByGameState(GameState state) {
        if (state == GameState.currentState || state == GameState.CONFIG) return;
        if ((state == GameState.PAUSED || state == GameState.GAME_OVER) && play == null) return;
        if (state == GameState.PLAYING && play == null) {
            sessionOrigin = GameState.currentState == GameState.EDITOR ? GameState.EDITOR : GameState.MAIN_MENU;
        }
        GameState.currentState = state;
        updateToCurrentScreen();
    }

    public void updateToCurrentScreen() {
        switch (GameState.currentState) {
            case MAIN_MENU -> {
                closeSession();
                setScreen(menu);
            }
            case EDITOR -> {
                closeSession();
                if (editor == null) editor = new EditorScreen(this);
                setScreen(editor);
            }
            case PLAYING -> {
                if (play == null) {
                    try {
                        play = new PlayScreen(this);
                    } catch (RuntimeException error) {
                        Gdx.app.error("Deep Waters", "Falha ao carregar o save", error);
                        setCurrentScreenByGameState(sessionOrigin);
                        return;
                    }
                    setScreen(play);
                }
            }
            case PAUSED, GAME_OVER, CONFIG -> { /* Mantém a tela atual. */ }
        }
    }

    public GameState sessionOrigin() {
        return sessionOrigin;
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
        menu.dispose();
        if (editor != null) editor.dispose();
        BlueprintImages.dispose();
        gameBatch.dispose();
        uiBatch.dispose();
    }

    public enum GameState {
        PLAYING, CONFIG, MAIN_MENU, PAUSED, GAME_OVER, EDITOR;

        public static GameState currentState = MAIN_MENU;
    }
}
