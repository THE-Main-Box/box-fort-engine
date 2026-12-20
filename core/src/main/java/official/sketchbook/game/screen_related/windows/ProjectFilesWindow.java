package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import java.util.function.BooleanSupplier;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.game.screen_related.utils.JsonFileList;
import official.sketchbook.game.screen_related.utils.DockedWindow;
import official.sketchbook.game.util.path.SerializationPaths;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Janela acoplada ao Stage do editor. O Stage mantém a propriedade dos recursos gráficos. */
public final class ProjectFilesWindow extends DockedWindow {
    private final Table tabs = new Table();
    private final JsonFileList files;
    private final ProjectFileTypes types;
    private final Skin skin;
    private final BiConsumer<FileHandle, Editable> onSelect;
    private final FileHandle root = Gdx.files.external(SerializationPaths.ROOT);
    private final SaveSlotSelector slots;
    private final Table slotBar = new Table();
    private Runnable initialTab, statesTab;
    private final BooleanSupplier canSwitch;

    public ProjectFilesWindow(Skin skin, ProjectFileTypes types, BooleanSupplier canSwitch,
                              BiConsumer<FileHandle, Editable> onSelect, BooleanSupplier startTest) {
        this.canSwitch = canSwitch;
        this.skin = skin;
        this.types = types;
        this.onSelect = onSelect;
        slots = new SaveSlotSelector(skin, canSwitch, this::showStates, startTest);
        files = new JsonFileList(skin, skin.get(TextButton.TextButtonStyle.class).font);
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
        add(files).grow();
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
            onSelect.accept(null, null);
            slotBar.clearChildren();
            if (kind == Editable.Kind.STATE) {
                slots.refresh();
                slotBar.add(slots).growX().pad(4);
            }
            files.list(directory.get(), file -> {
                if (kind == null) return true;
                var type = types.identify(file);
                return type != null && type.kind() == kind;
            }, file -> onSelect.accept(file, types.identify(file)), canSwitch);
            if (getStage() != null) getStage().setScrollFocus(files);
        };
        if (kind == Editable.Kind.BLUEPRINT) initialTab = select;
        if (kind == Editable.Kind.STATE) statesTab = select;
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) { select.run(); }
        });
        tabs.add(button);
    }

    public void showBlueprints() {
        initialTab.run();
    }

    public void showStates() {
        statesTab.run();
    }

    public void setFont(BitmapFont font) {
        slots.setFont(font);
        for (Actor tab : tabs.getChildren()) {
            var button = (TextButton) tab;
            button.setStyle(button.getStyle());
        }
        files.setFont(font);
    }

    @Override public void nullifyReferences() { initialTab = statesTab = null; }
}
