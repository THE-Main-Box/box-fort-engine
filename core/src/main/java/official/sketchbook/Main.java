package official.sketchbook;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.engine.screen_related.BaseScreen;
import official.sketchbook.game.screen_related.MenuScreen;
import official.sketchbook.game.screen_related.PlayScreen;

import java.util.HashMap;

/**
 * {@link com.badlogic.gdx.ApplicationListener} implementation shared by all platforms.
 */
public class Main extends Game {
    public SpriteBatch gameBatch;
    public SpriteBatch uiBatch;

    private final HashMap<GameState, BaseScreen> game_state_map = new HashMap<>();

    @Override
    public void create() {
        gameBatch = new SpriteBatch();
        uiBatch = new SpriteBatch();

        //Adiciona o estado de jogando
        game_state_map.put(
            GameState.PLAYING,
            new PlayScreen(this)
        );

        //Adiciona o estado de menu
        game_state_map.put(
            GameState.MAIN_MENU,
            new MenuScreen(this)
        );

        updateToCurrentScreen();
    }

    public void setCurrentScreenByGameState(GameState state){
        if(state == GameState.currentState) return;

        GameState.currentState = state;
        updateToCurrentScreen();
    }

    public void updateToCurrentScreen(){
        //Set do estado de gameplay atual
        this.setScreen(
            game_state_map.get(GameState.currentState)
        );
    }

    @Override
    public void render() {
        super.render();
    }

    @Override
    public void dispose() {
        gameBatch.dispose();
        uiBatch.dispose();

        for(BaseScreen baseScreen : game_state_map.values()){
            baseScreen.dispose();
        }
        game_state_map.clear();

        if (screen != null) {
            screen.dispose();
        }
    }

    public enum GameState {
        PLAYING,
        CONFIG,
        MAIN_MENU,
        PAUSED;

        public static GameState currentState = MAIN_MENU;
    }
}
