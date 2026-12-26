package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import java.util.function.BooleanSupplier;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.game.screen_related.utils.JsonFileList;
import official.sketchbook.game.screen_related.utils.DockedWindow;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.game.serialization.SaveSlots;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Janela acoplada ao Stage do editor. O Stage mantém a propriedade dos recursos gráficos. */
public final class ProjectFilesWindow extends DockedWindow {
    private Label hint;
    private final Table tabs = new Table();
    private final JsonFileList files;
    private final Table browser = new Table();
    private final StateHierarchy hierarchy;
    private final HierarchyPanel details;
    private boolean showingStates;
    private final ProjectFileTypes types;
    private final Skin skin;
    private final BiConsumer<FileHandle, Editable> onSelect;
    private final FileHandle root = Gdx.files.external(SerializationPaths.ROOT);
    private final SaveSlotSelector slots;
    private final ProjectActions actions;
    private Runnable currentTab;
    private final Table slotBar = new Table();
    private Runnable initialTab, statesTab;
    private final BooleanSupplier canSwitch;

    public ProjectFilesWindow(Skin skin, ProjectFileTypes types, BooleanSupplier canSwitch,
                              BiConsumer<FileHandle, Editable> onSelect, BooleanSupplier startTest) {
        this.canSwitch = canSwitch;
        this.skin = skin;
        this.types = types;
        this.onSelect = onSelect;
        actions = new ProjectActions(skin, types, canSwitch, () -> currentTab.run());
        slots = new SaveSlotSelector(skin, canSwitch, this::showStates, startTest, actions::deleteSave);
        files = new JsonFileList(skin, skin.get(TextButton.TextButtonStyle.class).font);
        hierarchy = new StateHierarchy(skin, types, canSwitch, this::selectNode);
        details = new HierarchyPanel(skin, hierarchy, types, actions, canSwitch);
        initObject();
    }

    @Override
    public void initObject() {
        setBackground(skin.newDrawable("pixel", Color.valueOf("303236")));
        tabs.defaults().height(30).growX().space(1);
        addTab("Blueprints", () -> root.child(SerializationPaths.Blueprints.BP_ROOT), Editable.Kind.BLUEPRINT);
        addTab("States", () -> root.child(SerializationPaths.getCurrentSaveFilePath()), Editable.Kind.STATE);
        addTab("All JSON", () -> root, null);
        add(tabs).growX().row();
        add(slotBar).growX().row();
        add(browser).grow().minSize(0).row();
        add(actions).growX().pad(3).row();
        hint = new Label("Ctrl+S  Save    Ctrl+N  New    Ctrl+T  Test",
            new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font, Color.LIGHT_GRAY));
        hint.setName("shortcuts");
        hint.setFontScale(.82f);
        hint.setAlignment(Align.center);
        hint.setWrap(true);
        add(hint).growX().padBottom(4);
    }

    private void addTab(String title, Supplier<FileHandle> directory, Editable.Kind kind) {
        var button = new TextButton(title, skin);
        button.setProgrammaticChangeEvents(false);
        Runnable select = () -> {
            if (!canSwitch.getAsBoolean()) {
                button.setChecked(!button.isChecked());
                return;
            }
            for (Actor tab : tabs.getChildren()) ((TextButton) tab).setChecked(tab == button);
            showingStates = kind == Editable.Kind.STATE;
            details.setVisible(showingStates);
            browser.clearChildren();
            browser.add(showingStates ? hierarchy : files).grow().minSize(0);
            if (!showingStates) onSelect.accept(null, null);
            slotBar.clearChildren();
            if (kind == Editable.Kind.STATE) {
                slots.refresh();
                slotBar.add(slots).growX().pad(4);
            }
            actions.setTab(kind);
            if (showingStates) {
                hierarchy.open();
                if (getStage() != null) getStage().setScrollFocus(hierarchy);
                return;
            }
            files.list(directory.get(), file -> {
                if (kind == null) return !file.file().toPath().startsWith(root.child("editor/deleted-saves").file().toPath());
                var type = types.identify(file);
                return type != null && type.kind() == kind;
            }, file -> {
                var type = types.identify(file);
                actions.select(file, type);
                onSelect.accept(file, type);
            }, canSwitch);
            if (getStage() != null) getStage().setScrollFocus(files);
        };
        if (kind == Editable.Kind.BLUEPRINT) initialTab = select;
        if (kind == Editable.Kind.STATE) statesTab = select;
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                select.run();
                if (button.isChecked()) currentTab = select;
            }
        });
        tabs.add(button);
    }

    public void bindScene(official.sketchbook.game.serialization.editor.RoomScene scene,
                          java.util.function.Consumer<com.badlogic.gdx.utils.JsonValue> inspect) {
        hierarchy.inspect=inspect;
        hierarchy.bind(showingStates && hierarchy.roomId()>0 ? scene:null);
    }

    public Table details() { return details; }
    public boolean showingStates() { return showingStates; }
    public int selectedRoom() { return showingStates ? hierarchy.roomId() : 0; }

    private void selectNode() {
        var file = hierarchy.selection();
        var type = file == null ? null : types.identify(file);
        if (hierarchy.roomId() != 0 && SaveSlots.worldFile().equals(file)) {
            actions.select(null, null);
        } else actions.select(file, type);
        details.showSelection();
        onSelect.accept(file, type);
    }

    public void refreshHierarchy() {
        if (!showingStates) return;
        hierarchy.reload();
        details.showSelection();
    }

    public void showBlueprints() {
        currentTab = initialTab;
        currentTab.run();
    }

    public void showStates() {
        currentTab = statesTab;
        currentTab.run();
    }

    public boolean modal() { return actions.modal(); }
    public boolean confirm() { return actions.confirm(); }

    public boolean shortcut(int key, boolean ctrl) {
        if (actions.modal()) return false;
        if (ctrl && key == Keys.T && showingStates) {
            slots.testSelected();
        } else if (ctrl && key == Keys.N) {
            if (canSwitch.getAsBoolean()) actions.createSelected();
        } else if (key == Keys.FORWARD_DEL) {
            if (showingStates && hierarchy.memberSelected()) return true;
            if (!canSwitch.getAsBoolean()) return true;
            if (showingStates && hierarchy.roomId() > 0 && SaveSlots.worldFile().equals(hierarchy.selection())) {
                var doc = hierarchy.document();
                actions.confirmRoomDelete(doc, doc.world.room(hierarchy.roomId()));
            } else actions.deleteSelected();
        } else if (key == Keys.DOWN || key == Keys.UP || key == Keys.ENTER
            || (showingStates && (key == Keys.LEFT || key == Keys.RIGHT))) {
            if (showingStates) hierarchy.navigate(key);
            else files.navigate(key == Keys.DOWN ? 1 : key == Keys.UP ? -1 : 0);
        } else return false;
        return true;
    }

    public boolean closeDialog() { return actions.close(); }

    public void setFont(BitmapFont font) {
        hint.getStyle().font = font;
        hint.setStyle(hint.getStyle());
        slots.setFont(font);
        for (var actor : actions.getChildren()) {
            if (actor instanceof TextButton button) button.setStyle(button.getStyle());
        }
        for (Actor tab : tabs.getChildren()) {
            var button = (TextButton) tab;
            button.setStyle(button.getStyle());
        }
        files.setFont(font);
        if (showingStates) refreshHierarchy();
    }

    @Override public void nullifyReferences() { initialTab = statesTab = currentTab = null; }
}
