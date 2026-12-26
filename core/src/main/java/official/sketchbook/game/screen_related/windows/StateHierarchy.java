package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.game.serialization.editor.RoomScene;
import official.sketchbook.game.world_gen.serialization.world.RoomState;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import official.sketchbook.game.serialization.RoomObjects;
import official.sketchbook.game.serialization.SaveSlots;
import official.sketchbook.game.serialization.editor.WorldDocument;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.game.world_gen.serialization.world.RoomMode;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.function.BooleanSupplier;

/** A seleção da árvore é independente da sala ativa na simulação. */
final class StateHierarchy extends ScrollPane {
    private final Table rows = new Table();
    private final Skin skin;
    private final ProjectFileTypes types;
    private final BooleanSupplier canSwitch;
    private final Runnable changed;
    private final Set<String> collapsed = new HashSet<>();
    private final Map<FileHandle, WorldDocument> worlds = new LinkedHashMap<>();
    private List<RoomObjects.Entry> objects = List.of();
    private RoomScene live;
    private JsonValue selectedMember;
    java.util.function.Consumer<JsonValue> inspect;
    record Member(String list,int index,String label) {}

    void bind(RoomScene scene) {
        if (live==scene && scene==null) return;
        if (live!=scene || scene==null || !scene.objects().contains(selectedMember)) selectedMember=null;
        live=scene;
        drawRows();
    }

    List<Member> members(FileHandle file,RoomState room) {
        var result=new java.util.ArrayList<Member>();
        if (live!=null && file.equals(SaveSlots.worldFile()) && room.id==roomId) {
            for (String key:List.of("placements","spawn_points","exits")) {
                int i=0;
                for (var node:live.room.get(key)) result.add(member(key,i++,node));
            }
        } else {
            int i=0;
            for (var placement:room.placements) {
                boolean player=placement.has("player");
                var bp=placement.getSaveDataOrNull(player ? "player":"submarine");
                var name=bp==null ? "" : bp.getString(player ? "name":"tag","");
                result.add(new Member("placements",i++,(player ? "Player   ":"Sub   ")+name+"  #"+i));
            }
            i=0;
            for (var point:room.spawns) result.add(new Member("spawn_points",i++,"Spawn   "+point.id));
            i=0;
            for (var exit:room.exits) result.add(new Member("exits",i++,"Exit   "+exit.id));
        }
        return result;
    }

    private static Member member(String key,int i,JsonValue node) {
        String label=switch(key) {
            case "spawn_points" -> "Spawn   "+node.getString("id");
            case "exits" -> "Exit   "+node.getString("id");
            default -> (node.has("player") ? "Player   "+node.get("player").getString("name","")
                : "Sub   "+node.get("submarine").getString("tag",""))+"  #"+(i+1);
        };
        return new Member(key,i,label);
    }

    void selectMember(FileHandle file,int id,Member member) {
        if (live==null || id!=roomId || !file.equals(SaveSlots.worldFile())) select(file,id,null);
        if (live==null || id!=roomId || !file.equals(SaveSlots.worldFile())) return;
        var node=live.room.get(member.list).get(member.index);
        if (node==null) return;
        selectedMember=node;
        inspect.accept(node);
        drawRows();
    }

    boolean memberSelected() { return selectedMember!=null; }

    private FileHandle selectedObject;
    private int roomId;
    private Table selectedRow;
    private record Node(String branch, int depth, Runnable select) {}
    private final List<Node> visibleNodes = new java.util.ArrayList<>();
    private int cursor = -1;

    void navigate(int key) {
        if (visibleNodes.isEmpty()) return;
        if (key == Keys.DOWN || key == Keys.UP) {
            int next = cursor + (key == Keys.DOWN ? 1 : -1);
            visibleNodes.get(Math.max(0, Math.min(visibleNodes.size() - 1, next))).select.run();
            return;
        }
        if (cursor < 0) return;
        var node = visibleNodes.get(cursor);
        boolean left = key == Keys.LEFT;
        boolean enter = key == Keys.ENTER;
        if (node.branch != null && (enter || collapsed.contains(node.branch) != left)) {
            toggle(node.branch);
        } else if (left) {
            for (int i = cursor - 1; i >= 0; i--) {
                if (visibleNodes.get(i).depth < node.depth) {
                    visibleNodes.get(i).select.run();
                    return;
                }
            }
        } else if (cursor + 1 < visibleNodes.size() && visibleNodes.get(cursor + 1).depth > node.depth) {
            visibleNodes.get(cursor + 1).select.run();
        } else node.select.run();
    }

    StateHierarchy(Skin skin, ProjectFileTypes types, BooleanSupplier canSwitch, Runnable changed) {
        super(null, new ScrollPaneStyle());
        this.skin = skin;
        this.types = types;
        this.canSwitch = canSwitch;
        this.changed = changed;
        rows.top().pad(4);
        setActor(rows);
        setScrollingDisabled(true, false);
        setFadeScrollBars(false);
        getStyle().vScrollKnob = skin.newDrawable("pixel", Color.GRAY);
        getStyle().vScrollKnob.setMinWidth(5);
        getStyle().vScrollKnob.setMinHeight(18);
    }

    WorldDocument document() { return worlds.get(SaveSlots.worldFile()); }
    List<RoomObjects.Entry> objects() { return objects; }
    int roomId() { return roomId; }
    FileHandle selection() {
        if (selectedObject != null) return selectedObject;
        var world = SaveSlots.worldFile();
        return world.exists() ? world : null;
    }

    void open() {
        live=null;
        selectedMember=null;
        selectedObject = null;
        roomId = 0;
        collapsed.clear();
        setScrollY(0);
        reload();
        changed.run();
    }

    void reload() {
        worlds.clear();
        var directory = Gdx.files.external(SerializationPaths.ROOT + SerializationPaths.getCurrentSaveFilePath());
        var files = directory.list(".json");
        Arrays.sort(files, Comparator.comparing(FileHandle::name));
        for (var file : files) {
            if (file.isDirectory() || types.model(types.identify(file)) != WorldSave.class) continue;
            try {
                worlds.put(file, new WorldDocument(file));
            } catch (RuntimeException error) {
                Gdx.app.error("Editor", file.name(), error);
                worlds.put(file, null);
            }
        }
        if (!worlds.isEmpty() && !worlds.containsKey(SaveSlots.worldFile())) {
            SaveSlots.selectWorld(worlds.keySet().iterator().next());
        }
        var primary = worlds.get(SaveSlots.primaryWorld());
        int initial = primary == null || primary.world.rooms.isEmpty() ? 0 : primary.world.active().id;
        objects = RoomObjects.list(SaveSlots.primaryWorld(), initial);
        if (roomId != 0 && (document() == null || document().world.rooms.stream().noneMatch(r -> r.id == roomId))) {
            roomId = 0;
        }
        drawRows();
    }

    void selectRoom(int id) {
        select(SaveSlots.worldFile(), id, null);
    }

    void selectObject(FileHandle file) {
        select(SaveSlots.worldFile(), roomId, file);
    }

    private void select(FileHandle world, int id, FileHandle object) {
        if (!canSwitch.getAsBoolean()) return;
        if (world.exists()) SaveSlots.selectWorld(world);
        live=null;
        selectedMember=null;
        roomId = id;
        selectedObject = object;
        collapsed.remove(world.name());
        collapsed.remove(world.name() + "/" + id);
        drawRows();
        changed.run();
        validate();
        if (selectedRow != null) scrollTo(0, selectedRow.getY(), 0, selectedRow.getHeight());
    }

    private void drawRows() {
        rows.clearChildren();
        selectedRow = null;
        cursor = -1;
        visibleNodes.clear();
        var shown = new HashSet<FileHandle>();
        var current = SaveSlots.worldFile();
        for (var pair : worlds.entrySet()) {
            var file = pair.getKey();
            var doc = pair.getValue();
            String key = file.name();
            boolean selected = file.equals(current);
            row(0, key, "World   " + key, Color.SKY, selected && roomId == 0 && selectedObject == null,
                () -> select(file, 0, null));
            if (doc == null) continue;
            for (var room : doc.world.rooms) {
                String branch = key + "/" + room.id;
                boolean visible = !collapsed.contains(key);
                if (visible) {
                    row(1, branch, "#" + room.id + "   " + room.name, Color.valueOf("EAC68B"),
                        selected && room.id == roomId && selectedObject == null && selectedMember==null, () -> select(file, room.id, null),
                        room.effectiveMode(RoomObjects.hasGlobal(objects, key, room)));
                }
                if (visible && !collapsed.contains(branch)) for (var member:members(file,room)) {
                    boolean currentMember=selected && room.id==roomId && live!=null && selectedMember!=null
                        && live.room.get(member.list).get(member.index)==selectedMember;
                    row(2,null,member.label,Color.WHITE,currentMember,()->selectMember(file,room.id,member));
                }
                for (var entry : objects) {
                    if (!entry.in(key, room.id)) continue;
                    shown.add(entry.file());
                    if (visible && !collapsed.contains(branch)) objectRow(file, room.id, entry);
                }
            }
        }
        if (worlds.isEmpty()) row(0, null, "Create a world to add rooms", Color.LIGHT_GRAY, false, null);
        if (shown.size() < objects.size()) {
            row(0, "unassigned", "Unassigned", Color.SKY, false, () -> toggle("unassigned"));
            if (!collapsed.contains("unassigned")) {
                for (var entry : objects) if (!shown.contains(entry.file())) objectRow(current, 0, entry);
            }
        }
        invalidateHierarchy();
    }

    private void objectRow(FileHandle world, int id, RoomObjects.Entry entry) {
        row(id == 0 ? 1 : 2, null, entry.file().name(), Color.WHITE, entry.file().equals(selectedObject),
            () -> select(world, id, entry.file()));
    }

    private void toggle(String branch) {
        if (!collapsed.add(branch)) collapsed.remove(branch);
        drawRows();
    }

    private void row(int depth, String branch, String text, Color color, boolean selected, Runnable action, RoomMode... modes) {
        var line = new Table();
        if (selected) cursor = visibleNodes.size();
        if (action != null && !"unassigned".equals(branch)) visibleNodes.add(new Node(branch, depth, action));
        if (selected) {
            selectedRow = line;
            line.setBackground(skin.newDrawable("pixel", Color.valueOf("37516C")));
        }
        line.padLeft(depth * 18);
        if (branch != null) {
            var arrow = new TextButton(collapsed.contains(branch) ? "+" : "-", skin);
            arrow.addListener(new ClickListener() {
                @Override public void clicked(InputEvent event, float x, float y) {
                    if (!canSwitch.getAsBoolean()) return;
                    if (!collapsed.contains(branch) && action != null && !branch.equals("unassigned")) action.run();
                    toggle(branch);
                }
            });
            line.add(arrow).size(23, 24);
        } else if (depth > 0) {
            var marker = new Label("{}", new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font, Color.SKY));
            line.add(marker).width(23);
        } else line.add().width(8);
        var label = new Label(text, new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font, color));
        label.setEllipsis(true);
        label.setAlignment(Align.left);
        if (action != null) label.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event, float x, float y) { action.run(); }
        });
        line.add(label).growX().minWidth(0).height(26).padLeft(4);
        if (modes.length > 0) {
            var mode = modes[0];
            var badge = new Label(switch (mode) {
                case ACTIVE -> "Active";
                case SIMULATED -> "Simulated";
                case INACTIVE -> "Inactive";
            }, new Label.LabelStyle(skin.get(TextButton.TextButtonStyle.class).font,
                mode == RoomMode.ACTIVE ? Color.valueOf("85E3BF") : mode == RoomMode.SIMULATED ? Color.SKY : Color.LIGHT_GRAY));
            badge.setFontScale(.86f);
            badge.addListener(new ClickListener() {
                @Override public void clicked(InputEvent event, float x, float y) { action.run(); }
            });
            line.add(badge).padRight(4);
        }
        rows.add(line).growX().minWidth(0).padBottom(1).row();
    }
}
