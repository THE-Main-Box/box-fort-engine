package official.sketchbook;

import com.badlogic.gdx.Game;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.game.util.path.SerializationPaths;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.game.screen_related.screens.MenuScreen;
import official.sketchbook.game.screen_related.screens.PlayScreen;

public class Main extends Game {
    public SpriteBatch gameBatch;
    public SpriteBatch uiBatch;
    private MenuScreen menu;
    private PlayScreen play;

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
        if (state == GameState.PAUSED && play == null) return;
        GameState.currentState = state;
        updateToCurrentScreen();
    }

    public void updateToCurrentScreen() {
        switch (GameState.currentState) {
            case MAIN_MENU -> {
                closeSession();
                setScreen(menu);
            }
            case PLAYING -> {
                if (play == null) {
                    try {
                        play = new PlayScreen(this);
                    } catch (RuntimeException error) {
                        Gdx.app.error("Deep Waters", "Falha ao carregar o save", error);
                        setCurrentScreenByGameState(GameState.MAIN_MENU);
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
        menu.dispose();
        BlueprintImages.dispose();
        gameBatch.dispose();
        uiBatch.dispose();
    }

    public enum GameState {
        PLAYING, CONFIG, MAIN_MENU, PAUSED;

        public static GameState currentState = MAIN_MENU;
    }
}
