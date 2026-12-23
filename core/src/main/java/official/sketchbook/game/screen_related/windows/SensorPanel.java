package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import official.sketchbook.game.util.values.ControlKeys;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.Viewport;

/** Square map with a draggable title and a lower-left grip, anchored on the right. */
final class SensorPanel {
    private final Vector2 pointer = new Vector2();
    private boolean moving, resizing;
    private float offsetX, offsetY, startSize, preferred = 164;
    private float right = Float.NaN, fromTop;
    float left, top, size;

    boolean containsPointer(Viewport viewport) {
        viewport.unproject(pointer.set(Gdx.input.getX(), Gdx.input.getY()));
        return size > 0 && pointer.x >= left && pointer.x <= left + size + 14
            && pointer.y <= top && pointer.y >= top - size - 37;
    }

    void layout(Viewport viewport, float defaultX, float defaultTop) {
        float width = viewport.getWorldWidth(), height = viewport.getWorldHeight();
        float anchor = Float.isNaN(right) ? defaultX + 178 : width - right;
        top = Float.isNaN(right) ? defaultTop : height - fromTop;
        viewport.unproject(pointer.set(Gdx.input.getX(), Gdx.input.getY()));
        if (!Gdx.input.isButtonPressed(ControlKeys.primaryButton())) moving = resizing = false;
        if (moving) {
            anchor = pointer.x + offsetX;
            top = pointer.y + offsetY;
        }
        if (resizing) preferred = startSize + (offsetX - pointer.x + offsetY - pointer.y) / 2;
        // Leave the backpack accessible even when it opens after resizing the map.
        float clearance = 98;
        float limit = Math.min(width - 22, height - clearance - 41);
        if (resizing || Float.isNaN(right)) limit = Math.min(limit, top - clearance - 37);
        size = MathUtils.clamp(preferred, 132, Math.max(132, limit));
        anchor = MathUtils.clamp(anchor, size + 18, width - 4);
        top = MathUtils.clamp(top, size + 37 + clearance, height - 4);
        left = anchor - size - 14;
        if (moving || resizing) {
            right = width - anchor;
            fromTop = height - top;
            preferred = size;
        }
        if (!Gdx.input.isButtonJustPressed(ControlKeys.primaryButton())) return;
        if (pointer.x < left || pointer.x > anchor) return;
        if (pointer.y <= top && pointer.y >= top - 19) {
            moving = true;
            offsetX = anchor - pointer.x;
            offsetY = top - pointer.y;
        } else if (pointer.x < left + 24 && pointer.y >= top - size - 37 && pointer.y <= top - size - 16) {
            resizing = true;
            startSize = size;
            offsetX = pointer.x;
            offsetY = pointer.y;
        }
    }
}
