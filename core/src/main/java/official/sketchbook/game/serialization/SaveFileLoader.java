package official.sketchbook.game.serialization;

import official.sketchbook.engine.util.serialization.persistance.SavableIO;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.game.gameObject_related.vehicle.Submarine;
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

    private final Map<Player, SaveData> placedPlayers = new IdentityHashMap<>();
    private final Map<Submarine, SaveData> placedSubs = new IdentityHashMap<>();

    public boolean hasGlobal(RoomState room) {
        return RoomObjects.hasGlobal(objects, worldFile, room);
    }

    public void loadRoom(RoomState state, GameObjectDataManager manager) {
        var prepared = state.prepare(manager);
        manager.setCurrentRoom(prepared.room(), state.blueprintId);
        prepared.generate();
        var room = prepared.room();
        manager.setTilePalette(state);
        var persistence = new SubmarinePersistence(saveManager, manager);
        for (var entry : objects) {
            if (!entry.in(worldFile, state.id)) continue;
            String file = entry.file().name();
            if (entry.kind() == RoomObjects.Kind.PLAYER && playerFiles.values().stream().anyMatch(file::equals)) continue;
            place(state, manager, persistence, SaveDataJson.fromJson(entry.original()), file);
        }
        for (var data : state.placements) {
            if (!placedPlayers.containsValue(data)) place(state, manager, persistence, data, null);
        }
        if (defaults && playerFiles.isEmpty() && state == world.active() && manager.mainPlayer == null) {
            var bp = saveManager.load(SerializationPaths.Blueprints.BP_ENTITIES, PLAYER_FILE, PlayerBlueprint.class);
            manager.mainPlayer = new SaveContext(manager, room, new Vector3(PLAYER_X, PLAYER_Y, 0)).instantiate(bp, Player.class);
            playerFiles.put(manager.mainPlayer, PLAYER_FILE);
        }
        if (defaults && placedSubs.isEmpty() && state == world.active() && objects.stream().noneMatch(e -> e.kind() == RoomObjects.Kind.SUBMARINE)) {
            persistence.loadSubmarineWithFallback(DEFAULT_SUBMARINE, room, SUB_X, SUB_Y);
        }
    }

    private void place(RoomState state, GameObjectDataManager manager, SubmarinePersistence persistence,
                       SaveData data, String file) {
        var room = manager.getCurrentRoom();
        if (data.has("player") || SaveMapper.key(PlayerBlueprint.class).equals(data.getTypeKey())) {
            var player = PlayerState.fromSave(data);
            var instance = player.spawnPoint.isBlank()
                ? new SaveContext(manager, room).instantiate(player, Player.class)
                : state.spawn(player.spawnPoint).spawn(manager, room, player.player, Player.class);
            if (file == null) placedPlayers.put(instance, data);
            else playerFiles.put(instance, file);
            if (manager.mainPlayer == null) manager.mainPlayer = instance;
            else instance.getControllerC().setInputEnabled(false);
        } else {
            var vehicle = SaveMapper.document(data, SubmarineState.class);
            if (!vehicle.spawnPoint.isBlank()) {
                var point = state.spawn(vehicle.spawnPoint);
                vehicle.spawnX = point.x;
                vehicle.spawnY = point.y;
            }
            if (file == null) placedSubs.put(persistence.convertToSubmarine(vehicle, room), data);
            else persistence.convertToSubmarine(vehicle, room, file);
        }
    }

    private void updatePlacement(SaveData data, SaveData snapshot, int roomId) {
        for (var room : world.rooms) if (room.id != roomId) room.placements.removeIf(item -> item == data);
        var target = world.room(roomId).placements;
        if (target.stream().noneMatch(item -> item == data)) target.add(data);
        data.raw().clear();
        data.raw().putAll(snapshot.raw());
    }

    public boolean hasPlacedPlayers() { return !placedPlayers.isEmpty(); }

    public static WorldSave readWorld(SaveManager saveManager) {
        var world = saveManager.loadOrNull(SerializationPaths.getCurrentSaveFilePath(), SaveSlots.worldFile().name(), WorldSave.class);
        if (world == null && SaveSlots.assembled()) throw new IllegalStateException("World state required");
        if (world == null) return initialWorld(saveManager);
        InitialStates.upgradeLayout(world);
        return world;
    }

    private static WorldSave initialWorld(SaveManager saves) {
        return InitialStates.world(saves.loadOrNull(SerializationPaths.Blueprints.BP_ROOMS, DEFAULT_ROOM, RoomBlueprint.class));
    }

    static void writeInitialStates(String slot) {
        var saves = new SaveManager();
        var world = initialWorld(saves);
        saves.save(slot, WORLD_FILE, world);
        if (world.active().placements.stream().noneMatch(p -> p.has("player"))) {
            var player = InitialStates.player(saves.load(SerializationPaths.Blueprints.BP_ENTITIES, PLAYER_FILE, PlayerBlueprint.class));
            player.worldFile = WORLD_FILE;
            player.roomId = world.active().id;
            saves.save(SerializationPaths.SaveCategories.entities(slot), PLAYER_FILE, player);
        }
        if (world.active().placements.stream().noneMatch(p -> p.has("submarine"))) {
            var vehicle = InitialStates.submarine(saves.load(SerializationPaths.Blueprints.Vehicles.BP_SUB,
                SubmarineBlueprint.fileName(DEFAULT_SUBMARINE), SubmarineBlueprint.class));
            vehicle.worldFile = WORLD_FILE;
            vehicle.roomId = world.active().id;
            saves.save(SerializationPaths.SaveCategories.vehicles(slot), SubmarineState.fileName(DEFAULT_SUBMARINE), vehicle);
        }
    }

    public void saveWorld() {
        placedPlayers.forEach((player, data) -> updatePlacement(data, SaveMapper.document(player.captureState()),
            player.getOwnerRoom().getRoomId()));
        placedSubs.forEach((sub, data) -> updatePlacement(data, SaveMapper.document(SubmarineState.capture(sub)),
            sub.getOwnerRoom().getRoomId()));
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
