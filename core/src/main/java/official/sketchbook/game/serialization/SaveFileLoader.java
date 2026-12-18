package official.sketchbook.game.serialization;

import com.badlogic.gdx.Gdx;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;
import java.util.UUID;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.game.gameObject_related.vehicle.Submarine;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDoor;
import official.sketchbook.game.util.constants.WorldConstants.PlayerConstants;
import static official.sketchbook.PhysicsConfiguration.toMeters;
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

import static official.sketchbook.game.gameObject_related.player.Player.State.PLAYER_FILE;
import static official.sketchbook.game.world_gen.serialization.world.WorldSave.WORLD_FILE;


/** Carrega a sala antes dos objetos. */
public class SaveFileLoader {

    private static final String DEFAULT_ROOM = "flooded_test_room.json";

    private static final int SPAWN_X = 400, SPAWN_Y = 414;
    private String sessionPath;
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
        loadSaveFile(null,false);
    }

    public void loadSaveFile(SubmarineBlueprint blueprint, boolean test) {
        PlayableRoom room = loadCurrentRoom();
        loadPlayer(room);
        if (blueprint==null) loadVehicles(room);
        else {
            sessionPath = (test ? "editor_tests/" : "blueprint_runs/") + UUID.randomUUID() + "/";
            var instance=submarinePersistence.convertToSubmarine(blueprint,room,SPAWN_X,SPAWN_Y);
            if (test) {
                objectManager.followPreview(instance);
                placeBesideEntrance(instance);
            }
            saveManager.save(sessionPath+"vehicles/",test ? "test_state.json" : "submarine_state.json",
                SubmarineState.capture(instance));
        }
    }

    // Só no teste: aproxima o jogador da primeira porta lateral, sem regravar seu estado.
    private void placeBesideEntrance(Submarine instance) {
        for (var node : instance.getSections()) {
            for (var device : node.getVehicleComponentList()) {
                if (!(device instanceof VehicleDoor door) || !door.canInteract()) continue;
                var panel = door.fixData;
                float x = panel.globalOffsetX + panel.offsetX;
                float y = panel.globalOffsetY + panel.offsetY;
                float distance = (PlayerConstants.WIDTH + panel.width)/2 + 3;
                var local = new Vector2(toMeters(x + Math.copySign(distance,x)),toMeters(y));
                var player = objectManager.mainPlayer.getBody();
                player.setTransform(node.getBody().getWorldPoint(local),0);
                player.setLinearVelocity(0,0);
                return;
            }
        }
    }

    private PlayableRoom loadCurrentRoom() {
        world = saveManager.loadOrNull(SerializationPaths.getCurrentSaveFilePath(), WORLD_FILE, WorldSave.class);
        if (world == null) {
            // Slots antigos ainda podem ter uma sala editada no diretório externo.
            String json = Gdx.files.internal("world/" + DEFAULT_ROOM).readString("UTF-8");
            world = SaveMapper.document(SaveDataJson.fromJson(json), WorldSave.class);
            var legacy = saveManager.loadOrNull(SerializationPaths.Blueprints.BP_ROOMS, DEFAULT_ROOM, RoomBlueprint.class);
            if (legacy != null) world.setBlueprint(legacy);
        }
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
        saveManager.save(sessionPath==null ? SerializationPaths.getCurrentSaveFilePath() : sessionPath, WORLD_FILE, world);
    }

    private void loadPlayer(PlayableRoom room) {
        Player.State state = saveManager.load(SerializationPaths.SaveCategories.entities(), PLAYER_FILE, Player.State.class);
        objectManager.mainPlayer = new SaveContext(objectManager, room).instantiate(state, Player.class);
    }

    public void savePlayer() {
        saveManager.save(sessionPath==null ? SerializationPaths.SaveCategories.entities() : sessionPath+"entities/", PLAYER_FILE, objectManager.mainPlayer.captureState());
    }

    private void loadVehicles(PlayableRoom room) {
        submarinePersistence.loadSubmarineWithFallback("walrus", room, SPAWN_X, SPAWN_Y);
    }
}
