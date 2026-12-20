package official.sketchbook.game.screen_related.screens;

import com.badlogic.gdx.Gdx;
import official.sketchbook.Main;
import official.sketchbook.game.screen_related.MenuPanel;

public final class MenuScreen extends MenuPanel {
    public MenuScreen(Main app) {
        super(app);
        addButton("Play", () -> app.setCurrentScreenByGameState(Main.GameState.PLAYING));
        addButton("Quit", Gdx.app::exit);
    }

    @Override
    public void render(float delta) {
        super.render(delta);
        navigate();
    }
}
