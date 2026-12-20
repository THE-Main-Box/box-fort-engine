package official.sketchbook.game.screen_related.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import official.sketchbook.Main;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.game.screen_related.utils.JsonPreview;
import official.sketchbook.game.screen_related.utils.WindowPanel;
import official.sketchbook.game.screen_related.windows.ProjectFilesWindow;
import official.sketchbook.game.screen_related.windows.ProjectFileTypes;

public final class EditorScreen extends WindowPanel {
    private final Main app;
    private final ProjectFilesWindow project;
    private final JsonPreview preview;
    private final Label title;
    private final TextButton exitButton;

    public EditorScreen(Main app) {
        super(app, new ScreenViewport(), 14);
        this.app = app;
        preview = new JsonPreview(skin, style.font);
        title = new Label("", new Label.LabelStyle(style.font, Color.valueOf("CDD0D4")));
        title.setEllipsis(true);
        project = new ProjectFilesWindow(skin, ProjectFileTypes.defaults(), this::showFile);
        exitButton = createButton("Exit Editor", this::exit);
        initObject();
    }

    @Override
    public void initObject() {
        style.up = skin.newDrawable("pixel", Color.valueOf("303236"));
        style.over = skin.newDrawable("pixel", Color.valueOf("414449"));
        style.checked = style.over;
        style.down = skin.newDrawable("pixel", Color.valueOf("242529"));
        style.fontColor = Color.valueOf("CDD0D4");
        style.checkedFontColor = Color.valueOf("A9D7FF");
        exitButton.setProgrammaticChangeEvents(false);

        var bar = new Table();
        bar.setBackground(skin.newDrawable("pixel", Color.valueOf("212225")));
        bar.add(title).growX().minWidth(0).padLeft(10);
        bar.add(exitButton).size(100, 30);

        var workspace = new Table();
        workspace.setBackground(skin.newDrawable("pixel", Color.valueOf("242529")));
        workspace.add(bar).growX().row();
        workspace.add(preview).grow().minSize(0).pad(8);

        var panel = new Table();
        panel.setFillParent(true);
        panel.setBackground(skin.newDrawable("pixel", Color.valueOf("191A1D")));
        panel.add(project).width(280).growY();
        panel.add(workspace).grow().minWidth(0).padLeft(2);
        stage.addActor(panel);
        panel.addCaptureListener(new InputListener() {
            @Override
            public boolean mouseMoved(InputEvent event, float x, float y) {
                for (var actor = event.getTarget(); actor != null; actor = actor.getParent()) {
                    if (actor instanceof ScrollPane pane) {
                        stage.setScrollFocus(pane);
                        break;
                    }
                }
                return false;
            }
        });
    }

    private void showFile(FileHandle file, Editable type) {
        if (file == null) title.setText("");
        else if (type == null) title.setText(file.name() + "  /  Preview unavailable");
        else title.setText(type.name() + "  /  " + type.kind() + "  /  " + file.name());
        preview.showFile(type == null ? null : file);
    }

    @Override
    public void show() {
        super.show();
        exitButton.setChecked(false);
        project.showBlueprints();
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        exitButton.setStyle(style);
        project.setFont(style.font);
        title.getStyle().font = style.font;
        title.setStyle(title.getStyle());
        preview.setFont(style.font);
    }

    @Override
    public void update(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) exit();
    }

    private void exit() {
        app.setCurrentScreenByGameState(Main.GameState.MAIN_MENU);
    }

    @Override
    public boolean canRender() {
        return super.canRender() && app.getScreen() == this;
    }

    @Override
    public void executeDispose() {
        project.dispose();
        super.executeDispose();
    }
}
