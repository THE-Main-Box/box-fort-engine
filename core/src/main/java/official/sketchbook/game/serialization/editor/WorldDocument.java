package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.serialization.InitialStates;
import official.sketchbook.game.serialization.RoomObjects;
import official.sketchbook.game.world_gen.serialization.world.RoomMode;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Altera a composição do mundo preservando os dados adicionais das salas existentes. */
public final class WorldDocument {
    private final FileHandle file;
    private final String original;
    private final int initialRoom;
    public final WorldSave world;

    public WorldDocument(FileHandle file) {
        this.file = file;
        original = file.readString("UTF-8");
        world = SaveMapper.document(SaveDataJson.fromJson(original), WorldSave.class);
        InitialStates.upgradeLayout(world);
        initialRoom = world.rooms.isEmpty() ? 0 : world.active().id;
    }

    public List<RoomObjects.Entry> objects() {
        return RoomObjects.list(file, initialRoom);
    }

    public void add(RoomBlueprint blueprint) {
        world.add(InitialStates.room(blueprint));
    }

    public void movePlacement(int from,int index,int to) throws IOException {
        var source=world.room(from);
        var target=world.room(to);
        var data=source.placements.get(index);
        var previous=data.getInt("room_id",0);
        official.sketchbook.game.world_gen.serialization.world.RoomPlacement.validate(target,data);
        source.placements.remove(index);
        data.put("room_id",to);
        target.placements.add(data);
        try {
            save();
        } catch (IOException | RuntimeException ex) {
            target.placements.remove(target.placements.size()-1);
            data.put("room_id",previous);
            source.placements.add(index,data);
            throw ex;
        }
    }

    public void assign(RoomObjects.Entry entry, int id) throws IOException {
        check(file, original);
        if (id != RoomObjects.DETACHED) world.room(id);
        writeAssignment(entry, id);
    }

    private void writeAssignment(RoomObjects.Entry entry, int id) throws IOException {
        check(entry.file(), entry.original());
        var root = new JsonReader().parse(entry.original());
        root.remove("room_id");
        root.remove("world_file");
        root.addChild("room_id", new JsonValue(id));
        root.addChild("world_file", new JsonValue(file.name()));
        EditorDocument.write(entry.file(), root.prettyPrint(JsonWriter.OutputType.json, 120));
    }

    private static void check(FileHandle file, String original) throws IOException {
        if (Files.isSymbolicLink(file.file().toPath())) throw new IOException("Linked file");
        if (!original.equals(file.readString("UTF-8"))) throw new IOException("File changed on disk");
    }

    public void deleteRoom(int id) throws IOException { deleteRoom(id,false); }

    public void deleteRoom(int id, boolean includeGlobals) throws IOException {
        check(file, original);
        var room = world.room(id);
        var entries = objects();
        world.rooms.remove(room);
        for (var other : world.rooms) other.exits.removeIf(exit -> exit.targetRoom == id);
        if (room.mode == RoomMode.ACTIVE && !world.rooms.isEmpty()) world.rooms.get(0).mode = RoomMode.ACTIVE;
        var backup = Files.createTempDirectory(file.parent().file().toPath(), ".room-backup-");
        Files.writeString(backup.resolve(file.name() + ".bak"), original);
        persist(entries, id, backup, includeGlobals);
    }

    public void save() throws IOException {
        // Fixa os saves antigos sem room_id antes de mudar a sala ativa.
        boolean switching = initialRoom != 0 && world.active().id != initialRoom;
        persist(switching ? objects() : List.of(), 0, null, false);
    }

    private void persist(List<RoomObjects.Entry> entries, int removed, java.nio.file.Path backup, boolean includeGlobals) throws IOException {
        var text = encode();
        check(file, original);
        var changed = new ArrayList<RoomObjects.Entry>();
        try {
            for (var entry : entries) {
                if (!entry.world().equals(file.name())) continue;
                boolean detach = removed != 0 && entry.roomId() == removed;
                if (!detach && !entry.implicit()) continue;
                if (backup != null) Files.writeString(backup.resolve(entry.file().parent().name() + "-" +
                    entry.file().name() + ".bak"), entry.original());
                if (detach && (includeGlobals || entry.scope() == official.sketchbook.engine.util.enumerators.RoomObjectScope.LOCAL)) {
                    check(entry.file(), entry.original());
                    Files.delete(entry.file().file().toPath());
                } else writeAssignment(entry, detach ? RoomObjects.DETACHED : entry.roomId());
                changed.add(entry);
            }
            EditorDocument.write(file, text);
        } catch (IOException | RuntimeException error) {
            for (var entry : changed) {
                try { EditorDocument.write(entry.file(), entry.original()); }
                catch (IOException rollback) { error.addSuppressed(rollback); }
            }
            throw error;
        }
    }

    private String encode() {
        world.validate();
        var root = new JsonReader().parse(original);
        if (root.getInt("version") == 1) {
            var legacy = root;
            legacy.remove("__type");
            var blueprintId = legacy.remove("id").asInt();
            legacy.addChild("id", new JsonValue(initialRoom));
            legacy.addChild("blueprint_id", new JsonValue(blueprintId));
            root = SaveDataJson.toTree(SaveMapper.document(new WorldSave()));
            root.get("name").set(world.name);
            root.get("rooms").addChild(legacy);
        }
        var rooms = root.get("rooms");
        for (int i = rooms.size - 1; i >= 0; i--) {
            int id = rooms.get(i).getInt("id");
            if (world.rooms.stream().noneMatch(r -> r.id == id)) rooms.remove(i);
        }
        for (int i = 0; i < world.rooms.size(); i++) {
            var state = world.rooms.get(i);
            if (i == rooms.size) {
                rooms.addChild(SaveDataJson.toTree(state.toSaveData()));
            } else {
                var room = rooms.get(i);
                var metadata = SaveDataJson.toTree(state.toSaveData());
                for (String field : List.of("spawn_points", "exits", "placements")) {
                    room.remove(field);
                    room.addChild(field, metadata.remove(field));
                }
                room.remove("force_inactive");
                room.addChild("force_inactive", new JsonValue(state.forceInactive));
                room.remove("room_mode");
                room.addChild("room_mode", new JsonValue(state.mode.name()));
            }
        }
        var text = root.prettyPrint(JsonWriter.OutputType.json, 120);
        SaveMapper.document(SaveDataJson.fromJson(text), WorldSave.class);
        return text;
    }
}
