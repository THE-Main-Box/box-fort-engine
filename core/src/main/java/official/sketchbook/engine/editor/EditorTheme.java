package official.sketchbook.engine.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;

/** Medidas em pixels da interface. O zoom do documento nunca escala o texto. */
public final class EditorTheme extends Skin {
    static final Color GRID = Color.valueOf("292C32"), MAJOR = Color.valueOf("363A43"),
        X_AXIS = Color.valueOf("915B61"), Y_AXIS = Color.valueOf("478476");
    public static final Color TEXT = Color.valueOf("DFE1E5"), MUTED = Color.valueOf("A3ABBA"),
        ACCENT = Color.valueOf("83B8FF"), ERROR = Color.valueOf("FF8888");
    public static final int GAP = 6, ROW = 28, PAD = 10;
    public final Drawable panel, strip, surface, active;
    public final Texture pixel;

    public EditorTheme(FileHandle fontFile, int fontSize) {
        Pixmap map = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        map.setColor(Color.WHITE);
        map.fill();
        pixel = new Texture(map);
        map.dispose();
        add("pixel", pixel);
        panel = fill("2B2D30");
        strip = fill("202226");
        surface = fill("191B1F");
        active = fill("29476F");
        var generator = new FreeTypeFontGenerator(fontFile);
        var params = new FreeTypeFontGenerator.FreeTypeFontParameter();
        params.size = fontSize;
        BitmapFont font = generator.generateFont(params);
        generator.dispose();
        add("default", font);
        add("default", new Label.LabelStyle(font, TEXT));
        var cursor = fill("FFFFFF");
        cursor.setMinWidth(2);
        add("default", new TextField.TextFieldStyle(font,TEXT,cursor,active,surface));
        var button = new TextButton.TextButtonStyle(null, active, null, font);
        button.fontColor = TEXT;
        button.over = fill("40444C");
        add("default", button);
        var scroll = new ScrollPane.ScrollPaneStyle();
        scroll.vScrollKnob = fill("555C67");
        scroll.vScrollKnob.setMinWidth(GAP);
        scroll.hScrollKnob = fill("555C67");
        scroll.hScrollKnob.setMinHeight(GAP);
        add("default", scroll);
        Drawable handle = fill("16181C");
        handle.setMinWidth(GAP);
        handle.setMinHeight(GAP);
        var split = new SplitPane.SplitPaneStyle(handle);
        add("default-horizontal", split);
        add("default-vertical", split);
    }

    private Drawable fill(String hex) {
        return newDrawable("pixel", Color.valueOf(hex));
    }
}
