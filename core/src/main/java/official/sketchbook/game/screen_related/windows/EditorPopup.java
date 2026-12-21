package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import official.sketchbook.game.screen_related.utils.PanelNavigation;

class EditorPopup extends Dialog {
    final Skin skin;
    final Table rows = new Table();
    final Label status;
    private final PanelNavigation navigation = new PanelNavigation(rows);
    private final ScrollPane scroll = new ScrollPane(rows, new ScrollPane.ScrollPaneStyle());

    private static WindowStyle style(Skin skin) {
        var style = new WindowStyle(skin.get(TextButton.TextButtonStyle.class).font, Color.SKY,
            skin.newDrawable("pixel", Color.valueOf("242529")));
        style.stageBackground = skin.newDrawable("pixel", new Color(0,0,0,.55f));
        return style;
    }

    EditorPopup(String title, Skin skin) {
        super(title, style(skin));
        this.skin = skin;
        pad(36,12,12,12);
        getTitleTable().padLeft(12);
        rows.top().defaults().growX().minWidth(0).padBottom(3);
        scroll.setScrollingDisabled(true,false);
        scroll.setFlickScroll(false);
        scroll.setFadeScrollBars(false);
        scroll.getStyle().vScrollKnob = skin.newDrawable("pixel", Color.GRAY);
        scroll.getStyle().vScrollKnob.setMinWidth(5);
        scroll.getStyle().vScrollKnob.setMinHeight(20);
        getContentTable().add(scroll).grow().minSize(0);
        status = label("");
        status.setWrap(true);
        getButtonTable().add(status).growX().minWidth(0);
        getButtonTable().add(action("Close", () -> hide(null))).size(72,28);
    }

    void open(Stage stage) {
        show(stage,null);
        setSize(Math.min(480,stage.getWidth()-20),Math.min(480,stage.getHeight()-20));
        setPosition((stage.getWidth()-getWidth())/2,(stage.getHeight()-getHeight())/2);
        stage.setScrollFocus(scroll);
    }

    void clearRows() {
        navigation.reset();
        status.setText("");
        rows.clearChildren();
        scroll.setScrollY(0);
        scroll.updateVisualScroll();
        if (getStage()!=null) getStage().setKeyboardFocus(this);
    }

    public void navigate(int key) { navigation.key(key); }

    Label label(String text) {
        var label = new Label(text, new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font, Color.SKY));
        label.setEllipsis(true);
        return label;
    }

    TextButton action(String text, Runnable run) {
        var button = new TextButton(text,skin);
        button.setProgrammaticChangeEvents(false);
        button.getLabel().setEllipsis(true);
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor target) {
                button.setChecked(false);
                try { run.run(); }
                catch (RuntimeException error) { status.setText(error.getMessage()); }
            }
        });
        return button;
    }

    void option(String text, Runnable run) { rows.add(action(text,run)).height(28).row(); }
}
