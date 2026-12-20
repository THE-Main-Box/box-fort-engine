package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.OrthographicCamera;

import static com.badlogic.gdx.Input.Keys.*;

public final class FreeCamera {
    private FreeCamera() {}

    public static void move(OrthographicCamera camera, float delta) {
        var input = Gdx.input;
        float speed = input.isKeyPressed(SHIFT_LEFT) ? 1400 : 440;
        float distance = speed * delta * camera.zoom;
        float dx = axis(D, A) * distance;
        float dy = axis(W, S) * distance;
        if (input.isButtonPressed(Input.Buttons.MIDDLE)) {
            dx -= input.getDeltaX() * camera.viewportWidth * camera.zoom / Gdx.graphics.getWidth();
            dy += input.getDeltaY() * camera.viewportHeight * camera.zoom / Gdx.graphics.getHeight();
        }
        camera.translate(dx, dy);
        camera.update();
    }

    private static int axis(int positive, int negative) {
        return (Gdx.input.isKeyPressed(positive) ? 1 : 0) - (Gdx.input.isKeyPressed(negative) ? 1 : 0);
    }
}
