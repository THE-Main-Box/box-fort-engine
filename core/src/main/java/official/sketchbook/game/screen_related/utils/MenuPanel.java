package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import official.sketchbook.Main;
import official.sketchbook.game.util.path.GameAssetsPaths;

public class MenuPanel extends ScreenAdapter {
    protected final Stage stage;
    private final Table table = new Table();
    protected final TextButton.TextButtonStyle style = new TextButton.TextButtonStyle();
    private String heading;
    private final int fontSize;
    private float fontScale;
    protected final Skin skin = new Skin();

    //TO-DO: Sistema mais genérico para permitir decorar melhor o menu

    public MenuPanel(Main app) {
        this(app, new FitViewport(800, 480), 18);
    }

    protected MenuPanel(Main app, Viewport viewport, int fontSize) {
        this.fontSize = fontSize;
        stage = new Stage(viewport, app.uiBatch);
        Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixel.setColor(Color.WHITE);
        pixel.fill();
        skin.add("pixel", new Texture(pixel));
        pixel.dispose();
        resizePanel(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        style.up = skin.newDrawable("pixel", Color.DARK_GRAY);
        style.over = skin.newDrawable("pixel", Color.GRAY);
        style.focused = style.over;
        style.down = skin.newDrawable("pixel", Color.SLATE);
        skin.add("default", style);

        table.setFillParent(true);
        table.defaults().size(180, 48).space(12);
        stage.addActor(table);
    }

    public void setHeading(String heading) { this.heading = heading; }

    public void addButton(String text, Runnable action) {
        table.add(createButton(text, action)).row();
    }

    protected TextButton createButton(String text, Runnable action) {
        TextButton button = new TextButton(text, skin);
        button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        });
        return button;
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(stage);
    }

    @Override
    public void hide() {
        if (Gdx.input.getInputProcessor() == stage) {
            Gdx.input.setInputProcessor(null);
            stage.unfocusAll();
        }
    }

    @Override
    public void resize(int width, int height) {
        resizePanel(width, height);
    }

    private void resizePanel(int width, int height) {
        if (width <= 0 || height <= 0) return;
        var viewport = stage.getViewport();
        viewport.update(width, height, true);

        // Gera os glifos na resolução de saída e mantém o tamanho lógico dos botões.
        float scale = viewport.getScreenHeight() / viewport.getWorldHeight()
            * Gdx.graphics.getBackBufferHeight() / Math.max(1, Gdx.graphics.getHeight());
        if (scale <= 0 || scale == fontScale) return;

        var generator = new FreeTypeFontGenerator(Gdx.files.internal(GameAssetsPaths.MENU_FONT));
        BitmapFont font;
        try {
            var params = new FreeTypeFontGenerator.FreeTypeFontParameter();
            params.size = Math.max(1, Math.round(fontSize * scale));
            font = generator.generateFont(params);
        } finally {
            generator.dispose();
        }
        font.setUseIntegerPositions(false);
        font.getData().setScale(1f / scale);
        if (style.font != null) style.font.dispose();
        style.font = font;
        fontScale = scale;
        for (Actor actor : table.getChildren()) ((TextButton) actor).setStyle(style);
    }

    public void navigate() {
        var buttons = table.getChildren();
        if (buttons.isEmpty()) return;
        int index = buttons.indexOf(stage.getKeyboardFocus(), true);
        if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN)) {
            stage.setKeyboardFocus(buttons.get((Math.max(index, 0) + 1) % buttons.size));
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.UP)) {
            stage.setKeyboardFocus(buttons.get((Math.max(index, 0) + buttons.size - 1) % buttons.size));
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            ((TextButton) buttons.get(Math.max(index, 0))).toggle();
        }
    }

    @Override
    public void render(float delta) {
        stage.act(delta);
        drawPanel();
    }

    protected void drawPanel() {
        ScreenUtils.clear(Color.BLACK);
        stage.getViewport().apply();
        stage.draw();
        if (heading != null) {
            var batch = stage.getBatch();
            batch.begin();
            style.font.draw(batch, heading, 0, table.getY() + (stage.getHeight() + table.getPrefHeight()) / 2 + 42,
                stage.getWidth(), com.badlogic.gdx.utils.Align.center, false);
            batch.end();
        }
    }

    @Override
    public void dispose() {
        hide();
        stage.dispose();
        style.font.dispose();
        skin.dispose();
    }
}
