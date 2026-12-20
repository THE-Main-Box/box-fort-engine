package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.List;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.GdxRuntimeException;

/** Prévia somente para leitura. A lista desenha apenas as linhas visíveis. */
public final class JsonPreview extends ScrollPane {
    private final List<String> lines;

    public JsonPreview(Skin skin, BitmapFont font) {
        super(null, new ScrollPaneStyle());
        var text = Color.valueOf("D8DBDF");
        lines = new List<>(new List.ListStyle(font, text, text, skin.newDrawable("pixel", Color.CLEAR)));
        lines.setTouchable(Touchable.disabled);
        setActor(lines);
        getStyle().vScrollKnob = skin.newDrawable("pixel", Color.GRAY);
        getStyle().vScrollKnob.setMinWidth(6);
        getStyle().vScrollKnob.setMinHeight(24);
        getStyle().hScrollKnob = skin.newDrawable("pixel", Color.GRAY);
        getStyle().hScrollKnob.setMinHeight(6);
        getStyle().hScrollKnob.setMinWidth(24);
        setFadeScrollBars(false);
    }

    public void setFont(BitmapFont font) {
        lines.getStyle().font = font;
        lines.setStyle(lines.getStyle());
    }

    public void showFile(FileHandle file) {
        setScrollX(0);
        setScrollY(0);
        updateVisualScroll();
        if (file == null) {
            lines.clearItems();
            return;
        }
        try {
            lines.setItems(file.readString("UTF-8").replace("\t", "    ").split("\\R"));
        } catch (GdxRuntimeException error) {
            lines.setItems("Unable to read file");
        }
    }
}
