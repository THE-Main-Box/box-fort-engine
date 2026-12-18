package official.sketchbook.game.screen_related;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.utils.Disposable;
import official.sketchbook.AppConfiguration;
import official.sketchbook.game.util.path.GameAssetsPaths;

/** Estilo e recursos gráficos compartilhados pelos menus durante a vida do aplicativo. */
public final class MenuStyle implements Disposable {
    static final Color INK = Color.valueOf("061827");
    static final Color CYAN = Color.valueOf("6DE3E4");
    static final Color LIGHT = Color.valueOf("E4F9FF");
    static final Color PANEL = Color.valueOf("103449");
    static final float OVERLAY_ALPHA = 0.72f, TICK_ALPHA = 0.35f;
    static final int BUTTON_WIDTH = 248, BUTTON_HEIGHT = 44, GAP = 10;
    static final int TICKS_PER_SIDE = 9, MAJOR_INTERVAL = 3;
    static final int MAJOR_LENGTH = 34, MINOR_LENGTH = 16, TICK_WIDTH = 2;
    static final int ACCENT_WIDTH = 44, ACCENT_HEIGHT = 3;
    private static final int TITLE_SIZE = 42, BUTTON_SIZE = 18, CAPTION_SIZE = 14;

    final Texture pixel;
    private final FreeTypeFontGenerator generator =
        new FreeTypeFontGenerator(Gdx.files.internal(GameAssetsPaths.MENU_FONT));
    private final FreeTypeFontGenerator.FreeTypeFontParameter params =
        new FreeTypeFontGenerator.FreeTypeFontParameter();
    BitmapFont title, button, caption;
    private float scale;

    public MenuStyle() {
        Pixmap image = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        image.setColor(Color.WHITE);
        image.fill();
        pixel = new Texture(image);
        image.dispose();
    }

    void resize(float width, float height) {
        float next = Math.min(width / AppConfiguration.windowed_width, height / AppConfiguration.windowed_height);
        title = font(title, TITLE_SIZE, next);
        button = font(button, BUTTON_SIZE, next);
        caption = font(caption, CAPTION_SIZE, next);
        scale = next;
    }

    private BitmapFont font(BitmapFont current, int baseSize, float next) {
        int size = Math.max(1, Math.round(baseSize * next));
        if (current != null && size == px(baseSize)) return current;
        if (current != null) current.dispose();
        params.size = size;
        return generator.generateFont(params);
    }

    int px(int value) { return Math.round(value * scale); }

    @Override
    public void dispose() {
        if (title != null) title.dispose();
        if (button != null) button.dispose();
        if (caption != null) caption.dispose();
        generator.dispose();
        pixel.dispose();
    }
}
