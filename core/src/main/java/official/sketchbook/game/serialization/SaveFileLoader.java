package official.sketchbook.game.serialization;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector3;
import official.sketchbook.game.world_gen.serialization.world.WorldSave;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.dataSavingSys.SaveContext;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.engine.util.serialization.persistance.SaveManager;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarinePersistence;
import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.game.dataManager_related.GameObjectDataManager;
import official.sketchbook.game.gameObject_related.player.Player;

import official.sketchbook.engine.util.serialization.persistance.SavableIO;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;

import static official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint.PLAYER_FILE;
import static official.sketchbook.game.world_gen.serialization.world.WorldSave.WORLD_FILE;


/** Carrega a sala antes dos objetos. */
public class SaveFileLoader {

    private static final String DEFAULT_ROOM = "flooded_test_room.json";

    private static final int PLAYER_SPAWN_X = 300, PLAYER_SPAWN_Y = 264;
    private static final int SPAWN_X = 400, SPAWN_Y = 414;
    private WorldSave world;
    private final GameObjectDataManager objectManager;
    private final SaveManager saveManager;
    private final SubmarinePersistence submarinePersistence;

    public SaveFileLoader(GameObjectDataManager objectManager) {
        this.objectManager = objectManager;
        this.saveManager = new SaveManager();
        this.submarinePersistence = new SubmarinePersistence(saveManager, objectManager);
    }

    public void loadSaveFile() {
        PlayableRoom room = loadCurrentRoom();
        loadPlayer(room);
        loadVehicles(room);
    }

    public static WorldSave readWorld(SaveManager saveManager) {
        var world = saveManager.loadOrNull(SerializationPaths.getCurrentSaveFilePath(), WORLD_FILE, WorldSave.class);
        if (world == null) {
            // Slots antigos ainda podem ter uma sala editada no diretório externo.
            String json = Gdx.files.internal("world/" + DEFAULT_ROOM).readString("UTF-8");
            world = SaveMapper.document(SaveDataJson.fromJson(json), WorldSave.class);
            var legacy = saveManager.loadOrNull(SerializationPaths.Blueprints.BP_ROOMS, DEFAULT_ROOM, RoomBlueprint.class);
            if (legacy != null) world.setBlueprint(legacy);
        }
        return world;
    }

    private PlayableRoom loadCurrentRoom() {
        world=readWorld(saveManager);
        var prepared = world.prepare(objectManager);
        objectManager.setCurrentRoom(prepared.room());
        prepared.generate();
        return prepared.room();
    }

    public void saveWorld() {
        if (!(objectManager.getCurrentRoom() instanceof PhysicalPlayableRoom room)) {
            throw new IllegalStateException("Nenhuma sala física ativa");
        }
        world.capture(room, objectManager);
        saveManager.save(SerializationPaths.getCurrentSaveFilePath(), WORLD_FILE, world);
    }

    private void loadPlayer(PlayableRoom room) {
        var data = SavableIO.load(SerializationPaths.SaveCategories.entities(), PLAYER_FILE);
        if (data != null) {
            objectManager.mainPlayer = new SaveContext(objectManager, room)
                .instantiate(PlayerState.fromSave(data), Player.class);
            return;
        }
        var bp = saveManager.load(SerializationPaths.Blueprints.BP_ENTITIES, PLAYER_FILE, PlayerBlueprint.class);
        var spawn = new Vector3(PLAYER_SPAWN_X, PLAYER_SPAWN_Y, 0);
        objectManager.mainPlayer = new SaveContext(objectManager, room, spawn).instantiate(bp, Player.class);
    }

    public void savePlayer() {
        saveManager.save(SerializationPaths.SaveCategories.entities(), PLAYER_FILE, objectManager.mainPlayer.captureState());
    }

    private void loadVehicles(PlayableRoom room) {
        submarinePersistence.loadSubmarineWithFallback("walrus", room, SPAWN_X, SPAWN_Y);
    }
}
