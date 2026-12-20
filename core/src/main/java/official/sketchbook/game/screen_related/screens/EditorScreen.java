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
import official.sketchbook.game.screen_related.windows.InspectorWindow;
import com.badlogic.gdx.scenes.scene2d.ui.SplitPane;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import official.sketchbook.game.screen_related.utils.WindowPanel;
import official.sketchbook.game.screen_related.windows.ProjectFilesWindow;
import official.sketchbook.game.screen_related.windows.ProjectFileTypes;

public final class EditorScreen extends WindowPanel {
    private final Main app;
    private boolean returningFromTest;
    private final ProjectFilesWindow project;
    private final InspectorWindow inspector;
    private final ProjectFileTypes types = ProjectFileTypes.defaults();
    private final Table bar = new Table();
    private SplitPane left, right;
    private float leftSize, rightSize;
    private final Label title;
    private final TextButton exitButton;

    public EditorScreen(Main app) {
        super(app, new ScreenViewport(), 14);
        this.app = app;
        inspector = new InspectorWindow(skin, style.font);
        title = new Label("", new Label.LabelStyle(style.font, Color.valueOf("CDD0D4")));
        title.setEllipsis(true);
        project = new ProjectFilesWindow(skin, types, this::canSwitch, this::showFile, this::testSave);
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

        bar.setBackground(skin.newDrawable("pixel", Color.valueOf("212225")));
        bar.add(createButton("Project", this::toggleProject)).size(86, 30);
        bar.add(title).growX().minWidth(0).padLeft(10);
        bar.add(createButton("Inspector", this::toggleInspector)).size(96, 30);
        bar.add(exitButton).size(96, 30).padLeft(1);

        var workspace = new Table();
        workspace.setBackground(skin.newDrawable("pixel", Color.valueOf("242529")));
        var handle = skin.newDrawable("pixel", Color.valueOf("191A1D"));
        handle.setMinWidth(6);
        var splitStyle = new SplitPane.SplitPaneStyle(handle);
        right = new SplitPane(workspace, new Container<>(inspector).fill().minWidth(0), false, splitStyle);
        left = new SplitPane(new Container<>(project).fill().minWidth(0), right, false, splitStyle);
        float width = Math.max(1, Gdx.graphics.getWidth());
        leftSize = Math.min(.42f, 280 / width);
        rightSize = Math.max(.04f, 1 - 370 / (width * (1 - leftSize)));
        left.setSplitAmount(leftSize);
        right.setSplitAmount(rightSize);
        var panel = new Table();
        panel.setFillParent(true);
        panel.add(bar).growX().row();
        panel.add(left).grow().minSize(0);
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

    private void toggleProject() {
        if (left.getSplitAmount() <= .01f) left.setSplitAmount(leftSize);
        else {
            leftSize = left.getSplitAmount();
            left.setSplitAmount(0);
        }
    }

    private void toggleInspector() {
        if (right.getSplitAmount() >= .99f) right.setSplitAmount(rightSize);
        else {
            rightSize = right.getSplitAmount();
            right.setSplitAmount(1);
        }
    }

    private boolean canSwitch() {
        if (inspector.canLeave()) return true;
        if (right.getSplitAmount() >= .99f) toggleInspector();
        return false;
    }

    private void showFile(FileHandle file, Editable type) {
        if (file == null) title.setText("");
        else if (type == null) title.setText(file.name() + "  /  Preview unavailable");
        else title.setText(type.name() + "  /  " + type.kind() + "  /  " + file.name());
        inspector.open(file, types.model(type));
        if (file != null && right.getSplitAmount() >= .99f) toggleInspector();
    }

    private boolean testSave() {
        returningFromTest = true;
        app.setCurrentScreenByGameState(Main.GameState.PLAYING);
        return Main.GameState.currentState == Main.GameState.PLAYING;
    }

    @Override
    public void show() {
        super.show();
        exitButton.setChecked(false);
        if (returningFromTest) project.showStates();
        else project.showBlueprints();
        returningFromTest = false;
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        for (var actor : bar.getChildren()) {
            if (actor instanceof TextButton button) button.setStyle(style);
        }
        project.setFont(style.font);
        title.getStyle().font = style.font;
        title.setStyle(title.getStyle());
        inspector.setFont(style.font);
    }

    @Override
    public void update(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) exit();
    }

    private void exit() {
        if (canSwitch()) app.setCurrentScreenByGameState(Main.GameState.MAIN_MENU);
    }

    @Override
    public boolean canRender() {
        return super.canRender() && app.getScreen() == this;
    }

    @Override
    public void executeDispose() {
        inspector.dispose();
        project.dispose();
        super.executeDispose();
    }
}
