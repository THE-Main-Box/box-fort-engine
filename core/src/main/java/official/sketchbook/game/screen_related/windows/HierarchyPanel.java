package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.serialization.RoomObjects;
import official.sketchbook.game.serialization.SaveSlots;
import official.sketchbook.game.serialization.editor.ObjectFactory;
import official.sketchbook.game.serialization.editor.ProjectObjects;
import official.sketchbook.game.serialization.editor.WorldDocument;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.game.world_gen.serialization.world.RoomMode;
import official.sketchbook.game.world_gen.serialization.world.RoomState;

import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.function.BooleanSupplier;

/** Conteúdo e ações do nó selecionado na árvore de states. */
final class HierarchyPanel extends Table {
    private final Skin skin;
    private final StateHierarchy tree;
    private final ProjectFileTypes types;
    private final ProjectActions actions;
    private final BooleanSupplier canSwitch;
    private final ObjectFactory factory = new ObjectFactory(new ProjectObjects());
    private final Table rows = new Table();
    private final ScrollPane scroll = new ScrollPane(rows, new ScrollPane.ScrollPaneStyle());
    private final Label status;
    private int pickerRoom = -1;

    HierarchyPanel(Skin skin, StateHierarchy tree, ProjectFileTypes types, ProjectActions actions, BooleanSupplier canSwitch) {
        this.skin = skin;
        this.tree = tree;
        this.types = types;
        this.actions = actions;
        this.canSwitch = canSwitch;
        rows.top().pad(10);
        scroll.setScrollingDisabled(true, false);
        scroll.setFadeScrollBars(false);
        scroll.getStyle().vScrollKnob = skin.newDrawable("pixel", Color.GRAY);
        scroll.getStyle().vScrollKnob.setMinWidth(5);
        status = label("", Color.SALMON);
        add(scroll).grow().minSize(0).row();
        add(status).growX().pad(5);
    }

    void showSelection() {
        status.setStyle(new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font, Color.SALMON));
        pickerRoom = -1;
        drawSelection();
    }

    private void drawSelection() {
        rows.clearChildren();
        status.setText("");
        scroll.setScrollY(0);
        scroll.updateVisualScroll();
        var doc = tree.document();
        if (doc == null) {
            heading(tree.selection() == null ? "Select New World to start" : "World unavailable");
            return;
        }
        if (tree.roomId() == 0) {
            heading(doc.world.name + "   /   " + SaveSlots.worldFile().name());
            section("Rooms");
            if (doc.world.rooms.isEmpty()) hint("Choose a room blueprint below.");
            for (var room : doc.world.rooms) {
                row("#" + room.id + "   " + room.name + "   /   " + room.effectiveMode(RoomObjects.hasGlobal(tree.objects(), SaveSlots.worldFile().name(), room)).name(), "Open", () -> tree.selectRoom(room.id));
            }
            picker(null);
        } else {
            room(doc, doc.world.room(tree.roomId()));
        }
    }

    private void room(WorldDocument doc, RoomState room) {
        String world = SaveSlots.worldFile().name();
        heading(world + "   /   Room #" + room.id);
        section(room.name);
        boolean global = RoomObjects.hasGlobal(tree.objects(), world, room);
        hint(switch (room.effectiveMode(global)) {
            case ACTIVE -> "Active  /  Visible and running during Test";
            case SIMULATED -> room.mode == RoomMode.SIMULATED ? "Simulated  /  Manual" : "Simulated  /  Global object";
            case INACTIVE -> room.forceInactive ? "Forced inactive  /  Paused" : "Inactive  /  Automatic";
        });
        var controls = new Table();
        controls.defaults().height(28).space(3).growX();
        if (room.mode != RoomMode.ACTIVE) {
            controls.add(button("Set active", () -> {
                room.forceInactive = false;
                doc.world.activate(room.id, RoomMode.INACTIVE);
                doc.save();
                refresh(room.id);
            }));
            boolean simulated = room.mode == RoomMode.SIMULATED;
            controls.add(button(simulated || room.forceInactive ? "Auto" : "Simulate", () -> {
                room.mode = simulated || room.forceInactive ? RoomMode.INACTIVE : RoomMode.SIMULATED;
                room.forceInactive = false;
                doc.save();
                refresh(room.id);
            }));
            if (!room.forceInactive) controls.add(button("Force inactive", () -> {
                room.mode = RoomMode.INACTIVE;
                room.forceInactive = true;
                doc.save();
                refresh(room.id);
            }));
        }
        var remove = button("Delete Room", () -> actions.confirmRoomDelete(doc, room));
        remove.getLabel().setColor(Color.valueOf("FFABA4"));
        controls.add(remove).width(112).expandX().right();
        rows.add(controls).growX().padTop(6).row();
        var members = tree.objects().stream().filter(e -> e.in(world, room.id)).toList();
        var nativeObjects=tree.members(SaveSlots.worldFile(),room);
        section("In this room  /  " + (members.size()+nativeObjects.size()));
        for (var item:nativeObjects)
            row(item.label(),"Open",()->tree.selectMember(SaveSlots.worldFile(),room.id,item));
        if (members.isEmpty() && nativeObjects.isEmpty()) hint("Add a blueprint or move an existing object here.");
        for (var entry : members) {
            var line = new Table();
            var open = button(entry.label(), () -> tree.selectObject(entry.file()));
            open.getLabel().setAlignment(Align.left);
            line.add(open).growX().minWidth(0).height(29);
            line.add(button("Detach", () -> {
                doc.assign(entry, RoomObjects.DETACHED);
                refresh(room.id);
            })).size(72, 29).padLeft(3);
            rows.add(line).growX().padBottom(3).row();
        }
        picker(room);
        section("Move or attach saved objects");
        if (members.size() == tree.objects().size()) hint("No other states in this save");
        for (var source:doc.world.rooms) {
            if (source==room) continue;
            for (var item:tree.members(SaveSlots.worldFile(),source)) {
                if (!item.list().equals("placements")) continue;
                row(item.label()+"  /  #"+source.id,"Move here",()->{
                    doc.movePlacement(source.id,item.index(),room.id);
                    refresh(room.id);
                });
            }
        }
        for (var kind : RoomObjects.Kind.values()) {
            boolean first = true;
            for (var entry : tree.objects()) {
                if (entry.kind() != kind || entry.in(world, room.id)) continue;
                if (first) heading(kind.category);
                first = false;
                boolean detached = entry.roomId() < 1;
                String source = detached ? "Unassigned" : entry.world() + " / #" + entry.roomId();
                row(entry.label() + "\n" + source, detached ? "Attach" : "Move here", () -> {
                    doc.assign(entry, room.id);
                    refresh(room.id);
                });
            }
        }
    }

    private void picker(RoomState room) {
        int id = room == null ? 0 : room.id;
        boolean open = pickerRoom == id;
        String title = room == null ? "Add room from blueprint" : "Create from blueprint";
        rows.add(button((open ? "-  " : "+  ") + title, () -> {
            pickerRoom = open ? -1 : id;
            float y = scroll.getScrollY();
            drawSelection();
            scroll.setScrollY(y);
            scroll.updateVisualScroll();
        })).growX().height(30).padTop(8).row();
        if (open) blueprints(Gdx.files.external(SerializationPaths.ROOT + SerializationPaths.Blueprints.BP_ROOT), room);
    }

    private void blueprints(FileHandle directory, RoomState target) {
        blueprints(directory, target, "");
    }

    private void blueprints(FileHandle directory, RoomState target, String prefix) {
        var files = directory.list();
        Arrays.sort(files, Comparator.comparing(FileHandle::name));
        for (var file : files) {
            if (java.nio.file.Files.isSymbolicLink(file.file().toPath())) continue;
            if (file.isDirectory()) {
                blueprints(file, target, prefix + file.name() + "/");
                continue;
            }
            if (!file.extension().equalsIgnoreCase("json")) continue;
            var type = types.identify(file);
            if (type == null || type.kind() != Editable.Kind.BLUEPRINT) continue;
            if ((types.model(type) == RoomBlueprint.class) != (target == null)) continue;
            row(prefix + file.name(), target == null ? "+ Room" : "+ Create", () -> {
                factory.fromBlueprint(file, types.model(type), target == null ? 0 : target.id);
                tree.reload();
                var rooms = tree.document().world.rooms;
                tree.selectRoom(target == null ? rooms.get(rooms.size() - 1).id : target.id);
            });
        }
    }

    private void refresh(int id) {
        tree.reload();
        tree.selectRoom(id);
    }

    private Label label(String text, Color color) {
        var label = new Label(text, new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font, color));
        label.setWrap(true);
        return label;
    }

    private void heading(String text) { rows.add(label(text, Color.SKY)).growX().row(); }
    private void hint(String text) { rows.add(label(text, Color.LIGHT_GRAY)).growX().padTop(4).row(); }
    private void section(String text) {
        var bar = new Table();
        bar.setBackground(skin.newDrawable("pixel", Color.valueOf("32343A")));
        bar.add(label(text, Color.valueOf("FFD18B"))).growX().pad(6);
        rows.add(bar).growX().padTop(10).padBottom(4).row();
    }

    private void row(String text, String action, Action onClick) {
        var line = new Table();
        var title = label(text, Color.WHITE);
        title.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event, float x, float y) { execute(text, onClick); }
        });
        line.add(title).growX().minWidth(0).pad(4);
        line.add(button(action, onClick)).size(98, 28);
        rows.add(line).growX().padBottom(3).row();
    }

    private interface Action { void run() throws IOException; }

    private TextButton button(String text, Action action) {
        var button = new TextButton(text, skin);
        button.setProgrammaticChangeEvents(false);
        button.getLabel().setEllipsis(true);
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                button.setChecked(false);
                execute(text, action);
            }
        });
        return button;
    }

    private void execute(String text, Action action) {
        if (!canSwitch.getAsBoolean()) return;
        try { action.run(); }
        catch (IOException | RuntimeException error) {
            Gdx.app.error("Hierarchy", text, error);
            status.setText(error.getMessage());
        }
    }
}
