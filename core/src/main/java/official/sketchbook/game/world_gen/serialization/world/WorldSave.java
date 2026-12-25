package official.sketchbook.game.world_gen.serialization.world;

import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@Editable(kind = Editable.Kind.STATE, name = "World")
@SaveType("world")
public final class WorldSave implements EmbeddedSaveData {
    public static final String WORLD_FILE = "world.json";

    @SaveField public int version = 2;
    @SaveField(identifier = true) public String name = "World";
    @SaveField public List<RoomState> rooms = new ArrayList<>();

    public static RoomState legacyRoom(SaveData data) {
        var room = new RoomState();
        room.load(data);
        room.blueprintId = room.id;
        return room;
    }

    @Override public void load(SaveData data) {
        if (data.getIntRequired("version") == 1) {
            var room = legacyRoom(data);
            name = room.name;
            add(room);
        } else {
            EmbeddedSaveData.super.load(data);
        }
        validate();
    }

    public void add(RoomState room) {
        room.id = Math.addExact(rooms.stream().mapToInt(r -> r.id).max().orElse(0), 1);
        room.mode = rooms.isEmpty() ? RoomMode.ACTIVE : RoomMode.INACTIVE;
        rooms.add(room);
    }

    public RoomState active() {
        return rooms.stream().filter(r -> r.mode == RoomMode.ACTIVE).findFirst()
            .orElseThrow(() -> new IllegalStateException("Add a room to the world"));
    }

    public RoomState room(int id) {
        return rooms.stream().filter(r -> r.id == id).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown room " + id));
    }

    public void activate(int id, RoomMode previousMode) {
        if (previousMode == null || previousMode == RoomMode.ACTIVE) {
            throw new IllegalArgumentException("Choose a background mode");
        }
        var next = room(id);
        active().mode = previousMode;
        next.mode = RoomMode.ACTIVE;
    }

    public void validate() {
        if (version != 2) throw new IllegalArgumentException("Unsupported world version");
        var ids = new HashSet<Integer>();
        int active = 0;
        for (var room : rooms) {
            if (room.id <= 0 || !ids.add(room.id)) throw new IllegalArgumentException("Invalid room ID");
            if (room.mode == RoomMode.ACTIVE) active++;
            room.validate();
            for (var exit : room.exits) {
                if (room.id == exit.targetRoom) throw new IllegalArgumentException("Exit targets its own room");
                room(exit.targetRoom).spawn(exit.targetSpawn);
            }
        }
        if (!rooms.isEmpty() && active != 1) throw new IllegalArgumentException("Choose exactly one active room");
    }
}
