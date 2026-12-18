package official.sketchbook.game.screen_related;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.camera_related.OrthographicCameraManager;

import static official.sketchbook.game.screen_related.MenuStyle.*;

/** Desenho e entrada usam os mesmos retângulos, recalculados ao redimensionar a tela. */
final class MenuPanel {
    private final MenuStyle style;
    private final OrthographicCameraManager camera;
    private final String title;
    private final String[] buttons;
    private final Rectangle[] bounds;
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector2 pointer = new Vector2();
    private int selected, mouseX, mouseY;

    MenuPanel(MenuStyle style, OrthographicCameraManager camera, String title, String... buttons) {
        this.style = style;
        this.camera = camera;
        this.title = title;
        this.buttons = buttons;
        bounds = new Rectangle[buttons.length];
        for (int i = 0; i < bounds.length; i++) bounds[i] = new Rectangle();
    }

    void reset() {
        selected = 0;
        mouseX = mouseY = -1;
    }

    void resize() {
        var view = camera.getViewport();
        style.resize(view.getWorldWidth(), view.getWorldHeight());
        int width = style.px(BUTTON_WIDTH), height = style.px(BUTTON_HEIGHT);
        int x = Math.round((view.getWorldWidth() - width) / 2);
        int y = Math.round((view.getWorldHeight() - height) / 2);
        for (Rectangle button : bounds) {
            button.set(x, y, width, height);
            y -= height + style.px(GAP);
        }
        mouseX = mouseY = -1;
    }

    int input() {
        var in = Gdx.input;
        boolean click = in.justTouched() && in.isButtonPressed(Input.Buttons.LEFT);
        if (click || mouseX != in.getX() || mouseY != in.getY()) {
            mouseX = in.getX();
            mouseY = in.getY();
            camera.getViewport().unproject(pointer.set(mouseX, mouseY));
            for (int i = 0; i < bounds.length; i++) {
                if (bounds[i].contains(pointer)) {
                    selected = i;
                    if (click) return i;
                    break;
                }
            }
        }
        if (in.isKeyJustPressed(Input.Keys.UP)) selected = (selected + buttons.length - 1) % buttons.length;
        if (in.isKeyJustPressed(Input.Keys.DOWN)) selected = (selected + 1) % buttons.length;
        return in.isKeyJustPressed(Input.Keys.ENTER) ? selected : -1;
    }

    void draw(SpriteBatch batch, boolean overlay, String caption) {
        var view = camera.getViewport();
        float w = view.getWorldWidth(), h = view.getWorldHeight();
        float cx = w / 2, cy = h / 2;
        float previous = batch.getPackedColor();
        if (overlay) {
            batch.setColor(INK.r, INK.g, INK.b, OVERLAY_ALPHA);
            batch.draw(style.pixel, 0, 0, w, h);
        }
        batch.setColor(CYAN.r, CYAN.g, CYAN.b, TICK_ALPHA);
        float interval = h / (2 * (TICKS_PER_SIDE + 1));
        for (int i = -TICKS_PER_SIDE; i <= TICKS_PER_SIDE; i++) {
            int tick = style.px(i % MAJOR_INTERVAL == 0 ? MAJOR_LENGTH : MINOR_LENGTH);
            int y = Math.round(cy + i * interval);
            batch.draw(style.pixel, 0, y, tick, style.px(TICK_WIDTH));
            batch.draw(style.pixel, w - tick, y, tick, style.px(TICK_WIDTH));
        }
        float row = bounds[0].height;
        batch.setColor(CYAN);
        int accent = style.px(ACCENT_WIDTH);
        batch.draw(style.pixel, Math.round(cx - accent / 2f), Math.round(cy + 3 * row), accent, style.px(ACCENT_HEIGHT));
        label(batch, style.title, title, cx, cy + 2 * row, LIGHT);
        if (caption != null) label(batch, style.caption, caption, cx, cy + row, LIGHT);
        for (int i = 0; i < buttons.length; i++) {
            Rectangle r = bounds[i];
            batch.setColor(selected == i ? CYAN : PANEL);
            batch.draw(style.pixel, r.x, r.y, r.width, r.height);
            label(batch, style.button, buttons[i], cx, r.y + r.height / 2, selected == i ? INK : LIGHT);
        }
        batch.setPackedColor(previous);
    }

    private void label(SpriteBatch batch, BitmapFont font, String text, float x, float y, Color color) {
        font.setColor(color);
        layout.setText(font, text);
        font.draw(batch, layout, Math.round(x - layout.width / 2), Math.round(y + layout.height / 2));
    }
}
