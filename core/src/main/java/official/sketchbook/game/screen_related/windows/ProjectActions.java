package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.game.serialization.editor.WorldDocument;
import official.sketchbook.game.world_gen.serialization.world.RoomMode;
import official.sketchbook.game.serialization.SaveSlots;
import official.sketchbook.game.world_gen.serialization.world.RoomState;
import official.sketchbook.game.serialization.editor.ObjectFactory;
import official.sketchbook.game.serialization.editor.ProjectObjects;
import official.sketchbook.game.util.path.SerializationPaths;

import java.io.IOException;
import java.util.function.BooleanSupplier;

/** Ações modais sobre o arquivo da aba atual, sem trocar a tela ou o Stage. */
final class ProjectActions extends Table {
    private final ProjectObjects storage = new ProjectObjects();
    private final ObjectFactory factory = new ObjectFactory(storage);
    private final ProjectFileTypes types;
    private final BooleanSupplier canSwitch;
    private final Runnable refresh;
    private final Skin skin;
    private final TextButton create, delete, trash;
    private FileHandle selected;
    private Class<?> model;
    private Dialog dialog;
    private TextButton confirmation;
    private Label message;
    private Editable.Kind kind;

    ProjectActions(Skin skin, ProjectFileTypes types, BooleanSupplier canSwitch, Runnable refresh) {
        this.skin = skin;
        this.types = types;
        this.canSwitch = canSwitch;
        this.refresh = refresh;
        create = button("New BP", this::create);
        delete = button("Delete", this::confirmDelete);
        trash = button("Trash", this::restore);
        defaults().height(30).growX().space(2);
        add(create);
        add(delete);
        add(trash);
    }

    void setTab(Editable.Kind kind) {
        this.kind = kind;
        create.setText(kind == Editable.Kind.STATE ? "New World" : "New BP");
        enable(create, kind == Editable.Kind.BLUEPRINT || kind == Editable.Kind.STATE
            && SaveSlots.available().contains(SerializationPaths.World.CURRENT_SAVE_INDEX));
        select(null, null);
    }

    void select(FileHandle file, Editable type) {
        selected = file;
        model = types.model(type);
        enable(delete, model != null && kind == type.kind());
    }

    private void enable(TextButton button, boolean enabled) {
        button.setDisabled(!enabled);
        button.getColor().a = enabled ? 1 : .4f;
    }

    private interface Action { void run() throws IOException; }

    private TextButton button(String text, Action action) {
        var button = new TextButton(text, skin);
        button.setProgrammaticChangeEvents(false);
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                button.setChecked(false);
                if (dialog == null && !canSwitch.getAsBoolean()) return;
                try {
                    action.run();
                } catch (IOException | RuntimeException error) {
                    Gdx.app.error("Editor", text, error);
                    if (dialog == null) {
                        open("Editor").add(label(error.getMessage()));
                        showDialog();
                    } else message.setText(error.getMessage());
                }
            }
        });
        return button;
    }

    private Label label(String text) {
        var font = skin.get(TextButton.TextButtonStyle.class).font;
        var label = new Label(text, new Label.LabelStyle(font, Color.WHITE));
        label.setWrap(true);
        return label;
    }

    private Table open(String title) {
        var style = new Window.WindowStyle(skin.get(TextButton.TextButtonStyle.class).font,
            Color.SKY, skin.newDrawable("pixel", Color.valueOf("242529")));
        style.stageBackground = skin.newDrawable("pixel", new Color(0, 0, 0, .6f));
        dialog = new Dialog(title, style);
        dialog.pad(36, 16, 12, 16);
        dialog.setMovable(true);
        dialog.setModal(true);
        dialog.getTitleTable().padLeft(12);
        message = label("");
        var footer = dialog.getButtonTable();
        footer.add(message).growX().minWidth(0).padRight(6);
        footer.add(button("Cancel", this::close)).size(76, 30);
        var content = dialog.getContentTable();
        content.defaults().width(Math.min(378, getStage().getWidth() - 42)).padBottom(8);
        return content;
    }

    private TextButton confirmation(String label, Action action) {
        confirmation = button(label, action);
        return confirmation;
    }

    boolean confirm() {
        if (confirmation == null) return false;
        confirmation.fire(new ChangeListener.ChangeEvent());
        return true;
    }

    private void showDialog() {
        dialog.show(getStage(), null);
        dialog.setPosition((getStage().getWidth() - dialog.getWidth()) / 2,
            (getStage().getHeight() - dialog.getHeight()) / 2);
    }

    boolean close() {
        if (dialog == null) return false;
        dialog.hide(null);
        dialog = null;
        confirmation = null;
        return true;
    }

    private void complete() {
        close();
        refresh.run();
    }

    private void confirmDelete() {
        var file = selected;
        var expected = model;
        var snapshot = file.readBytes();
        var content = open("Move to trash?");
        content.add(label(storage.relative(file.file().toPath()))).row();
        content.add(confirmation("Move to Trash", () -> {
            if (types.model(types.identify(file)) != expected || !java.util.Arrays.equals(snapshot, file.readBytes())) {
                throw new IOException("File changed. Refresh the list.");
            }
            storage.delete(file, expected);
            complete();
        })).height(32);
        showDialog();
    }

    boolean modal() { return dialog != null; }

    void createSelected() {
        if (create.isDisabled()) return;
        try { create(); }
        catch (IOException | RuntimeException error) {
            open("Create").add(label(error.getMessage()));
            showDialog();
        }
    }

    void deleteSelected() {
        if (!delete.isDisabled()) confirmDelete();
    }

    void deleteSave() {
        int slot = SerializationPaths.World.CURRENT_SAVE_INDEX;
        if (!SaveSlots.available().contains(slot)) return;
        var content = open("Delete Save " + slot + "?");
        content.add(label("All worlds, rooms and objects in this save will move to Trash. Blueprints are kept.")).row();
        content.add(confirmation("Move Save to Trash", () -> {
            SaveSlots.delete(slot);
            complete();
        })).height(32);
        showDialog();
    }

    private void restore() throws IOException {
        var items = storage.deleted();
        var saves = SaveSlots.deleted();
        var content = open("Restore from Trash");
        if (items.isEmpty() && saves.isEmpty()) content.add(label("Trash is empty"));
        else {
            var list = new Table();
            list.top();
            for (var save : saves) {
                String date = java.time.Instant.ofEpochMilli(java.nio.file.Files.getLastModifiedTime(save.directory()).toMillis())
                    .atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
                list.add(button("Restore Save " + save.slot() + "   /   Modified " + date, () -> {
                    SaveSlots.restore(save);
                    complete();
                })).growX().height(34).padBottom(3).row();
            }
            for (var item : items) {
                var entry = button(storage.relative(item.original()), () -> {
                    storage.restore(item);
                    complete();
                });
                entry.getLabel().setWrap(true);
                list.add(entry).growX().minHeight(34).padBottom(3).row();
            }
            var scroll = new ScrollPane(list, new ScrollPane.ScrollPaneStyle());
            scroll.setScrollingDisabled(true, false);
            content.add(scroll).height(Math.min(210, getStage().getHeight() * .5f));
            showDialog();
            getStage().setScrollFocus(scroll);
            return;
        }
        showDialog();
    }

    private void create() throws IOException {
        if (kind == Editable.Kind.STATE) {
            factory.emptyWorld();
            complete();
        } else newBlueprint();
    }

    private void newBlueprint() {
        var content = open("New blueprint");
        var style = new TextField.TextFieldStyle();
        style.font = skin.get(TextButton.TextButtonStyle.class).font;
        style.fontColor = Color.WHITE;
        style.background = skin.newDrawable("pixel", Color.valueOf("15171A"));
        style.cursor = skin.newDrawable("pixel", Color.WHITE);
        style.selection = skin.newDrawable("pixel", Color.SLATE);
        var name = new TextField("", style);
        name.setMessageText("Name without .json");
        name.setMaxLength(96);
        content.add(name).height(32).row();
        for (var type : types.blueprints()) {
            content.add(button("Create " + type.name(), () -> {
                factory.blueprint(types.model(type), name.getText().strip());
                complete();
            })).height(30).row();
        }
        showDialog();
        getStage().setKeyboardFocus(name);
    }

    void confirmRoomDelete(WorldDocument document, RoomState room) {
        close();
        var content = open("Delete room #" + room.id + "?");
        content.add(label(room.name)).row();
        content.add(label("Local contents will be removed. Global objects are unassigned unless selected below. The blueprint is kept.")).row();
        var count = document.objects().stream().filter(e -> e.in(SaveSlots.worldFile().name(),room.id)
            && e.kind().scope == official.sketchbook.engine.util.enumerators.RoomObjectScope.GLOBAL).count();
        var include = new TextButton("[ ] Also delete global objects (" + count + ")",skin);
        if (count > 0) {
            include.addListener(new ChangeListener() {
                @Override public void changed(ChangeEvent event, Actor actor) {
                    include.setText((include.isChecked() ? "[x]" : "[ ]") + " Also delete global objects (" + count + ")");
                    include.getLabel().setColor(include.isChecked() ? Color.SALMON : Color.WHITE);
                }
            });
            content.add(include).height(32).row();
        }
        if (room.mode == RoomMode.ACTIVE) {
            var next = document.world.rooms.stream().filter(r -> r != room).findFirst();
            content.add(label(next.map(r -> "New active room #" + r.id).orElse("The world will be empty."))).row();
        }
        content.add(confirmation("Confirm Delete", () -> {
            document.deleteRoom(room.id,include.isChecked());
            complete();
        })).height(32);
        showDialog();
    }

}
