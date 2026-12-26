package official.sketchbook.game.serialization;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;

import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.game.gameObject_related.player.Player;
import official.sketchbook.game.gameObject_related.vehicle.Submarine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** O editor e o jogo resolvem o mesmo vínculo entre arquivo de objeto, mundo e sala. */
public final class RoomObjects {
    public static final int DETACHED = -1;
    private RoomObjects() {}

    public enum Kind {
        PLAYER("Entities",Player.SCOPE), SUBMARINE("Vehicles",Submarine.SCOPE);
        public final RoomObjectScope scope;
        public final String category;
        Kind(String category, RoomObjectScope scope) { this.category = category; this.scope = scope; }
    }

    public static boolean hasGlobal(List<Entry> entries, String world,
                                    official.sketchbook.game.world_gen.serialization.world.RoomState room) {
        for (var data : room.placements) {
            var bp = data.getSaveDataOrNull(data.has("player") ? "player" : "submarine");
            if (bp != null && "GLOBAL".equals(bp.getString("room_scope", "GLOBAL"))) return true;
        }
        return hasGlobal(entries,world,room.id);
    }

    public static boolean hasGlobal(List<Entry> entries, String world, int room) {
        return entries.stream().anyMatch(e -> e.scope == RoomObjectScope.GLOBAL && e.in(world, room));
    }

    public record Entry(FileHandle file, String original, String world, int roomId, Kind kind, RoomObjectScope scope, boolean implicit) {
        public boolean in(String filename, int id) {
            return roomId == id && world.equals(filename);
        }

        public String label() {
            return (kind == Kind.PLAYER ? "Player" : "Submarine") + "  " + file.name();
        }
    }

    public static List<Entry> list(FileHandle file, int initialRoom) {
        var entries = new ArrayList<Entry>();
        var primary = SaveSlots.primaryWorld().name();
        for (var path : List.of(SerializationPaths.SaveCategories.entities(), SerializationPaths.SaveCategories.vehicles())) {
            var files = Gdx.files.external(SerializationPaths.ROOT + path).list(".json");
            Arrays.sort(files, Comparator.comparing(FileHandle::name));
            for (var item : files) {
                if (item.isDirectory()) continue;
                var original = item.readString("UTF-8");
                var data = SaveDataJson.fromJson(original);
                var type = data.getTypeKey();
                Kind kind;
                if (SaveMapper.key(PlayerState.class).equals(type) ||
                    (SaveMapper.key(PlayerBlueprint.class).equals(type) && data.has("x") && data.has("y") && data.has("z"))) {
                    kind = Kind.PLAYER;
                } else if (SaveMapper.key(SubmarineState.class).equals(type)) {
                    kind = Kind.SUBMARINE;
                } else continue;
                var owner = data.getString("world_file", primary);
                int id = data.getInt("room_id", 0);
                boolean implicit = id == 0;
                if (implicit && owner.equals(file.name())) id = initialRoom == 0 ? DETACHED : initialRoom;
                var bp = data.getSaveDataOrNull(kind == Kind.PLAYER ? "player" : "submarine");
                var scope = RoomObjectScope.valueOf((bp == null ? data : bp).getString("room_scope", kind.scope.name()));
                entries.add(new Entry(item, original, owner, id, kind, scope, implicit));
            }
        }
        return entries;
    }
}
