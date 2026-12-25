package official.sketchbook.game.serialization;

import official.sketchbook.engine.util.serialization.persistance.SavableIO;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import com.badlogic.gdx.math.Vector3;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;
import official.sketchbook.game.world_gen.serialization.world.RoomState;
import official.sketchbook.engine.dataSavingSys.SaveContext;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.engine.util.serialization.persistance.SaveManager;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarinePersistence;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;
import official.sketchbook.game.dataManager_related.GameObjectDataManager;
import official.sketchbook.game.gameObject_related.player.Player;

import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;

import static official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint.PLAYER_FILE;
import static official.sketchbook.game.serialization.InitialStates.*;
import static official.sketchbook.game.world_gen.serialization.world.WorldSave.WORLD_FILE;


/** Carrega a sala antes dos objetos. */
public class SaveFileLoader {

    private static final String DEFAULT_SUBMARINE = "walrus";
    private final SaveManager saveManager = new SaveManager();
    private final String worldFile = SaveSlots.worldFile().name();
    private final boolean defaults = !SaveSlots.assembled() && !SaveSlots.worldFile().exists();
    public final WorldSave world = readWorld(saveManager);
    private final List<RoomObjects.Entry> objects = RoomObjects.list(SaveSlots.worldFile(), world.active().id);
    private final Map<Player, String> playerFiles = new IdentityHashMap<>();

    public void replacePlayer(Player previous, Player next) {
        var file = playerFiles.remove(previous);
        if (file != null) playerFiles.put(next, file);
    }

    public boolean hasGlobal(RoomState room) {
        return RoomObjects.hasGlobal(objects, worldFile, room.id);
    }

    public void loadRoom(RoomState state, GameObjectDataManager manager) {
        var prepared = state.prepare(manager);
        manager.setCurrentRoom(prepared.room(), state.blueprintId);
        prepared.generate();
        var room = prepared.room();
        var persistence = new SubmarinePersistence(saveManager, manager);
        for (var entry : objects) {
            if (!entry.in(worldFile, state.id)) continue;
            var data = SaveDataJson.fromJson(entry.original());
            if (entry.kind() == RoomObjects.Kind.PLAYER) {
                if (playerFiles.values().stream().anyMatch(entry.file().name()::equals)) continue;
                var player = PlayerState.fromSave(data);
                var instance = player.spawnPoint.isBlank()
                    ? new SaveContext(manager, room).instantiate(player, Player.class)
                    : state.spawn(player.spawnPoint).spawn(manager, room, player.player, Player.class);
                playerFiles.put(instance, entry.file().name());
                if (manager.mainPlayer == null) manager.mainPlayer = instance;
                else instance.getControllerC().setInputEnabled(false);
            } else if (entry.kind() == RoomObjects.Kind.SUBMARINE) {
                var vehicle = SaveMapper.document(data, SubmarineState.class);
                if (!vehicle.spawnPoint.isBlank()) {
                    var point = state.spawn(vehicle.spawnPoint);
                    vehicle.spawnX = point.x;
                    vehicle.spawnY = point.y;
                }
                persistence.convertToSubmarine(vehicle, room, entry.file().name());
            }
        }
        if (defaults && playerFiles.isEmpty() && state == world.active() && manager.mainPlayer == null) {
            var bp = saveManager.load(SerializationPaths.Blueprints.BP_ENTITIES, PLAYER_FILE, PlayerBlueprint.class);
            manager.mainPlayer = new SaveContext(manager, room, new Vector3(PLAYER_X, PLAYER_Y, 0)).instantiate(bp, Player.class);
            playerFiles.put(manager.mainPlayer, PLAYER_FILE);
        }
        if (defaults && state == world.active() && objects.stream().noneMatch(e -> e.kind() == RoomObjects.Kind.SUBMARINE)) {
            persistence.loadSubmarineWithFallback(DEFAULT_SUBMARINE, room, SUB_X, SUB_Y);
        }
    }

    public static WorldSave readWorld(SaveManager saveManager) {
        var world = saveManager.loadOrNull(SerializationPaths.getCurrentSaveFilePath(), SaveSlots.worldFile().name(), WorldSave.class);
        if (world == null && SaveSlots.assembled()) throw new IllegalStateException("World state required");
        if (world == null) return initialWorld(saveManager);
        InitialStates.upgradeCoast(world);
        return world;
    }

    private static WorldSave initialWorld(SaveManager saves) {
        return InitialStates.world(saves.loadOrNull(SerializationPaths.Blueprints.BP_ROOMS, DEFAULT_ROOM, RoomBlueprint.class));
    }

    static void writeInitialStates(String slot) {
        var saves = new SaveManager();
        var world = initialWorld(saves);
        var player = InitialStates.player(saves.load(SerializationPaths.Blueprints.BP_ENTITIES, PLAYER_FILE, PlayerBlueprint.class));
        var submarine = saves.load(SerializationPaths.Blueprints.Vehicles.BP_SUB,
            SubmarineBlueprint.fileName(DEFAULT_SUBMARINE), SubmarineBlueprint.class);
        var vehicle = InitialStates.submarine(submarine);

        player.worldFile = vehicle.worldFile = WORLD_FILE;
        player.roomId = vehicle.roomId = world.active().id;
        saves.save(slot, WORLD_FILE, world);
        saves.save(SerializationPaths.SaveCategories.entities(slot), PLAYER_FILE, player);
        saves.save(SerializationPaths.SaveCategories.vehicles(slot), SubmarineState.fileName(DEFAULT_SUBMARINE), vehicle);
    }

    public void saveWorld() {
        world.validate();
        // Legacy vehicles without an explicit room follow the active room on reload.
        for (var entry : objects) {
            if (!entry.implicit() || entry.kind() != RoomObjects.Kind.SUBMARINE || !entry.world().equals(worldFile)) continue;
            var data = SavableIO.load(SerializationPaths.SaveCategories.vehicles(), entry.file().name());
            if (data == null || data.getInt("room_id", 0) != 0) continue;
            data.raw().put("room_id", entry.roomId());
            SavableIO.save(SerializationPaths.SaveCategories.vehicles(), entry.file().name(), data);
        }
        saveManager.save(SerializationPaths.getCurrentSaveFilePath(), worldFile, world);
    }

    public void savePlayers() {
        playerFiles.forEach((player, file) -> {
            var state = player.captureState();
            state.worldFile = worldFile;
            saveManager.save(SerializationPaths.SaveCategories.entities(), file, state);
        });
    }
}
