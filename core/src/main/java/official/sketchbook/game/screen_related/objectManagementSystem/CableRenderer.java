package official.sketchbook.game.screen_related.objectManagementSystem;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Disposable;
import official.sketchbook.game.items.GrapplingHook;

import static official.sketchbook.PhysicsConfiguration.PPM;

public final class CableRenderer implements Disposable {
    private ShapeRenderer shapes;

    public void draw(Batch batch, Matrix4 camera, Vector2 origin, GrapplingHook hook) {
        if (!hook.active()) return;
        if (shapes == null) shapes = new ShapeRenderer();
        var end = hook.anchor();
        float x = origin.x * PPM, y = origin.y * PPM;
        float dx = end.x * PPM - x, dy = end.y * PPM - y;
        float length = hook.length() * PPM;
        float sag = .5f * (float) Math.sqrt(Math.max(0, length * length - dx * dx - dy * dy));
        batch.end();
        shapes.setProjectionMatrix(camera);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(.92f, .83f, .54f, 1);
        float lastX = x, lastY = y;
        for (int i = 1; i <= 16; i++) {
            float t = i / 16f;
            float px = x + dx * t, py = y + dy * t - 4 * sag * t * (1 - t);
            shapes.rectLine(lastX, lastY, px, py, 1.5f);
            lastX = px;
            lastY = py;
        }
        shapes.circle(lastX, lastY, 3, 10);
        shapes.end();
        batch.begin();
    }

    @Override public void dispose() { if (shapes != null) shapes.dispose(); }
}
