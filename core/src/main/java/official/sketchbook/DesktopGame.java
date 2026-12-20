package official.sketchbook;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import official.sketchbook.engine.util.WindowUtils;

import static official.sketchbook.AppConfiguration.*;

/** Mantém os controles da janela independentes da tela e do InputProcessor ativo. */
public class DesktopGame extends Main {
    private final WindowUtils window;
    private boolean fullscreenAfterRestore;
    private boolean changingMode;

    public DesktopGame(WindowUtils window) {
        this.window = window;
    }

    @Override
    public void render() {
        if (!changingMode) {
            changingMode = true;
            try {
                updateWindow();
            } finally {
                changingMode = false;
            }
        }
        super.render();
    }

    private void updateWindow() {
        boolean wasWindowed = !fullScreen && !maximized;
        fullScreen = Gdx.graphics.isFullscreen();
        maximized = !fullScreen && window.isMaximized();

        if (!fullScreen && !maximized && !window.isMinimized()
            && window.getWidth() > 0 && window.getHeight() > 0) {
            if (wasWindowed) {
                windowed_width = window.getWidth();
                windowed_height = window.getHeight();
            } else if (window.getWidth() != windowed_width || window.getHeight() != windowed_height) {
                window.resize(windowed_width, windowed_height);
            }
        }

        if (Gdx.input.isKeyJustPressed(Keys.F9)) {
            showWindow(false);
        } else if (Gdx.input.isKeyJustPressed(Keys.F10)) {
            showWindow(true);
        } else if (Gdx.input.isKeyJustPressed(Keys.F11) || (fullscreenAfterRestore && !maximized)) {
            if (fullScreen) {
                showWindow(false);
            } else {
                if (maximized) {
                    fullscreenAfterRestore = true;
                    window.restore();
                } else {
                    fullscreenAfterRestore = false;
                    window.setFullscreen();
                }
            }
        }
    }

    private void showWindow(boolean maximize) {
        fullscreenAfterRestore = false;
        if (fullScreen) window.setWindowed(windowed_width, windowed_height);
        if (maximize) window.maximize();
        else if (maximized) window.restore();
    }
}
