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
import official.sketchbook.game.screen_related.windows.RoomWindow;
import official.sketchbook.game.screen_related.windows.SubmarineWindow;
import com.badlogic.gdx.scenes.scene2d.ui.SplitPane;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import official.sketchbook.game.screen_related.utils.WindowPanel;
import official.sketchbook.game.screen_related.utils.PanelNavigation;
import official.sketchbook.game.screen_related.windows.ProjectFilesWindow;
import official.sketchbook.game.screen_related.windows.ProjectFileTypes;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;

public final class EditorScreen extends WindowPanel {
    private final Main app;
    private boolean returningFromTest;
    private boolean compact, showDetails;
    private final ProjectFilesWindow project;
    private final InspectorWindow inspector;
    private RoomWindow room;
    private TextButton backToRoom;
    private SubmarineWindow submarine;
    private final Container<Table> workspace = new Container<>();
    private final ProjectFileTypes types = ProjectFileTypes.defaults();
    private final Table bar = new Table();
    private SplitPane left, right;
    private float leftSize, rightSize;
    private int previousWidth;
    private final Label title;
    private final TextButton exitButton;

    public EditorScreen(Main app) {
        super(app, new ScreenViewport(), 14);
        this.app = app;
        try {
            official.sketchbook.game.serialization.editor.ObjectFactory.installBeach();
        } catch (java.io.IOException | RuntimeException error) {
            Gdx.app.error("Editor", "Unable to install beach", error);
        }
        inspector = new InspectorWindow(skin, style.font);
        title = new Label("", new Label.LabelStyle(style.font, Color.valueOf("CDD0D4")));
        title.setEllipsis(true);
        project = new ProjectFilesWindow(skin, types, this::canSwitch, this::showFile, this::testSave);
        inspector.onSaved(project::refreshHierarchy);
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
        backToRoom = createButton("Room", () -> room.leaveIsolation());
        backToRoom.setVisible(false);
        bar.add(backToRoom).size(76,30);
        bar.add(exitButton).size(96, 30).padLeft(1);

        submarine = new SubmarineWindow(skin, inspector, () -> {
            if (right.getSplitAmount() >= .99f) toggleInspector();
        });
        room = new RoomWindow(skin, inspector, this::syncWorkspace);
        room.showObjects=()->{
            if (!canSwitch()) return;
            project.refreshHierarchy();
            workspace.setActor(project.details());
        };
        inspector.onEdit(this::syncWorkspace);
        workspace.fill().minSize(0);
        workspace.setBackground(skin.newDrawable("pixel", Color.valueOf("242529")));
        workspace.setActor(project.details());
        var handle = skin.newDrawable("pixel", Color.valueOf("191A1D"));
        handle.setMinWidth(6);
        var splitStyle = new SplitPane.SplitPaneStyle(handle);
        right = new SplitPane(workspace, new Container<>(inspector).fill().minWidth(0), false, splitStyle);
        left = new SplitPane(new Container<>(project).fill().minWidth(0), right, false, splitStyle);
        float width = Math.max(1, Gdx.graphics.getWidth());
        previousWidth = (int)width;
        leftSize = Math.min(.42f, 280 / width);
        compact = width < 960;
        rightSize = compact ? .5f : 1 - 370 / (width * (1 - leftSize));
        left.setSplitAmount(leftSize);
        right.setSplitAmount(compact ? 0 : rightSize);
        var panel = new Table();
        panel.setFillParent(true);
        panel.add(bar).growX().row();
        panel.add(left).grow().minSize(0);
        stage.addActor(panel);
        var roomNav = new PanelNavigation(project.details());
        var fields = new PanelNavigation(inspector);
        stage.addCaptureListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int key) {
                if (room.modal()) return false;
                if (submarine.modal()) {
                    submarine.popupKey(key);
                    return false;
                }
                if (project.modal()) {
                    if (key != Input.Keys.ENTER || !project.confirm()) return false;
                    event.stop();
                    return true;
                }
                boolean ctrl = Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT)
                    || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT);
                if (ctrl && key == Input.Keys.S) {
                    inspector.save();
                } else if (stage.getKeyboardFocus() instanceof com.badlogic.gdx.scenes.scene2d.ui.TextField) {
                    if (key != Input.Keys.ENTER) return false;
                    stage.setKeyboardFocus(inspector);
                } else if (workspace.getActor() == room && room.shortcut(key,ctrl)) {
                    event.stop();
                    return true;
                } else if (key == Input.Keys.FORWARD_DEL && workspace.getActor() == room
                    && (room.hasSelection() || stage.getKeyboardFocus() == room)) {
                    room.removeSelected();
                } else if (ctrl && key == Input.Keys.D && workspace.getActor() == submarine
                    && (stage.getKeyboardFocus() == submarine || stage.getKeyboardFocus() == inspector)) {
                    submarine.duplicateSelection();
                } else if (key == Input.Keys.TAB) {
                    var focus = stage.getKeyboardFocus();
                    roomNav.reset();
                    fields.reset();
                    if (focus == inspector) stage.setKeyboardFocus(null);
                    else if (focus == workspace.getActor() || !workspace.getActor().isVisible()) {
                        if (right.getSplitAmount() >= .99f) toggleInspector();
                        stage.setKeyboardFocus(inspector);
                        fields.key(Input.Keys.DOWN);
                    } else {
                        if (compact) right.setSplitAmount(1);
                        stage.setKeyboardFocus(workspace.getActor());
                        if (workspace.getActor() == submarine) submarine.focusOutline();
                        else roomNav.key(Input.Keys.DOWN);
                    }
                } else if (!ctrl && stage.getKeyboardFocus() != null) {
                    var focus = stage.getKeyboardFocus();
                    if (focus == submarine) submarine.navigate(key);
                    else if (focus == project.details()) roomNav.key(key);
                    else if (focus == inspector) fields.key(key);
                    else return false;
                } else if (!project.shortcut(key, ctrl)) return false;
                event.stop();
                return true;
            }
        });
        panel.addCaptureListener(new InputListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                roomNav.reset();
                fields.reset();
                var target = event.getTarget();
                if (target.isDescendantOf(workspace.getActor())) stage.setKeyboardFocus(workspace.getActor());
                else if (target.isDescendantOf(inspector)) stage.setKeyboardFocus(inspector);
                else stage.setKeyboardFocus(null);
                return false;
            }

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
        if (compact) {
            right.setSplitAmount(right.getSplitAmount() >= .99f ? 0 : 1);
            return;
        }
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

    private void syncWorkspace() {
        boolean editingRoom = room.sync();
        project.bindScene(inspector.document()==null ? null:inspector.document().scene,node->{
            room.selectMember(node);
            if (inspector.document().submarine()==null) workspace.setActor(room);
        });
        boolean editingSub = submarine.sync();
        if (editingRoom || editingSub) showDetails = true;
        if (editingSub && workspace.getActor()!=submarine && right.getSplitAmount()<=.01f)
            right.setSplitAmount(compact ? 1 : rightSize);
        backToRoom.setVisible(editingSub && inspector.document().scene != null);
        var target = editingSub ? submarine : editingRoom ? room : project.details();
        if (workspace.getActor() != target) workspace.setActor(target);
    }

    private void showFile(FileHandle file, Editable type) {
        if (file == null) title.setText("");
        else if (type == null) title.setText(file.name() + "  /  Preview unavailable");
        else title.setText(type.name() + "  /  " + type.kind() + "  /  " + file.name());
        boolean world = types.model(type) == WorldSave.class;
        int roomId = world ? project.selectedRoom() : 0;
        if (roomId != 0) title.setText(file.name() + "  /  Room #" + roomId);
        inspector.open(file, types.model(type), roomId);
        showDetails = workspace.getActor() == room || workspace.getActor() == submarine || project.showingStates() && (world || file == null);
        if (compact) right.setSplitAmount(showDetails ? 1 : 0);
        else if (showDetails && right.getSplitAmount() <= .01f) right.setSplitAmount(rightSize);
        else if (file != null && right.getSplitAmount() >= .99f) toggleInspector();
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
        if (!returningFromTest) project.showBlueprints();
        returningFromTest = false;
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        super.resize(width, height);
        if (previousWidth != width) {
            boolean wasCompact = compact;
            boolean projectHidden = left.getSplitAmount() <= .01f;
            boolean inspectorHidden = right.getSplitAmount() >= .99f;
            float projectWidth = (projectHidden ? leftSize : left.getSplitAmount()) * previousWidth;
            float inspectorWidth = wasCompact ? 370 : (1 - (inspectorHidden ? rightSize : right.getSplitAmount()))
                * previousWidth * (1 - left.getSplitAmount());
            compact = width < 960;
            previousWidth = width;
            leftSize = Math.min(.42f,projectWidth / width);
            if (!projectHidden) left.setSplitAmount(leftSize);
            if (compact) {
                if (!wasCompact) right.setSplitAmount(showDetails ? 1 : 0);
            } else {
                rightSize = 1 - Math.min(.55f, inspectorWidth / (width * (1 - left.getSplitAmount())));
                right.setSplitAmount(!wasCompact && inspectorHidden ? 1 : rightSize);
            }
        }
        workspace.invalidateHierarchy();
        for (var actor : bar.getChildren()) {
            if (actor instanceof TextButton button) button.setStyle(style);
        }
        project.setFont(style.font);
        title.getStyle().font = style.font;
        title.setStyle(title.getStyle());
        inspector.setFont(style.font);
        room.refreshFont();
        submarine.refreshFont();
    }

    @Override
    public void update(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (room.modal()) room.closePopup();
            else if (submarine.modal()) submarine.closePopup();
            else if (!project.closeDialog() && !submarine.cancelDrawing() && !room.leaveIsolation()) exit();
        }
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
        room.dispose();
        submarine.dispose();
        inspector.dispose();
        project.dispose();
        super.executeDispose();
    }
}
