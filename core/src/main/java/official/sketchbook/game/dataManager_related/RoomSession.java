package official.sketchbook.game.dataManager_related;

import official.sketchbook.game.gameObject_related.vehicle.Vehicle;
import official.sketchbook.engine.world_gen.blueprint.room.RoomExit;
import official.sketchbook.engine.world_gen.blueprint.room.SpawnPoint;
import official.sketchbook.game.gameObject_related.player.Player;
import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.utils.Disposable;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import official.sketchbook.game.serialization.SaveFileLoader;
import official.sketchbook.game.world_gen.serialization.world.RoomMode;
import official.sketchbook.game.world_gen.serialization.world.RoomState;

import java.util.LinkedHashMap;
import java.util.Map;

import static official.sketchbook.PhysicsConfiguration.*;

/** Uma sessão por world. Cada sala carregada mantém seus objetos e seu próprio Box2D. */
public final class RoomSession implements Disposable {
    private final RoomPassage passage = new RoomPassage();
    private final SaveFileLoader loader = new SaveFileLoader();
    private final Map<Integer, GameObjectDataManager> loaded = new LinkedHashMap<>();
    private RoomState current = loader.world.active();
    private RoomMode onLeave = RoomMode.INACTIVE;

    public RoomSession() {
        try {
            for (var room : loader.world.rooms) {
                if (room.mode != RoomMode.INACTIVE || loader.hasGlobal(room)) load(room);
            }
        } catch (RuntimeException error) {
            dispose();
            throw error;
        }
    }

    private void load(RoomState room) {
        if (loaded.containsKey(room.id)) return;
        var manager = new GameObjectDataManager(new World(new Vector2(0, -15f), true),
            VELOCITY_ITERATIONS, POSITION_ITERATIONS);
        try {
            loader.loadRoom(room, manager);
            manager.setTrackingPlayer(room.mode == RoomMode.ACTIVE);
            loaded.put(room.id, manager);
        } catch (RuntimeException error) {
            manager.disposeGraphics();
            manager.dispose();
            throw error;
        }
    }

    public GameObjectDataManager active() { return loaded.get(current.id); }
    public String roomLabel() { return "#" + current.id + "  " + current.name; }
    public int size() { return loader.world.rooms.size(); }

    /** Pode ser chamado entre steps, inclusive por uma futura regra de proximidade. */
    public void setSimulated(int id, boolean enabled) {
        var room = loader.world.room(id);
        room.forceInactive = !enabled;
        var mode = enabled ? RoomMode.SIMULATED : RoomMode.INACTIVE;
        if (room == current) {
            onLeave = mode;
            return;
        }
        if (enabled) load(room);
        room.mode = mode;
    }

    public void cycle(int direction) {
        var rooms = loader.world.rooms;
        var target = rooms.get(Math.floorMod(rooms.indexOf(current) + direction, rooms.size()));
        activate(target.id, onLeave);
    }

    /** Troca a sala observada entre steps, sem transportar corpos entre mundos físicos. */
    public void activate(int id, RoomMode previousMode) {
        if (current.id == id) return;
        var target = loader.world.room(id);
        load(target);
        passage.clear();
        onLeave = target.mode;
        loader.world.activate(id, previousMode);
        active().setTrackingPlayer(false);
        active().setGameCamera(null);
        current = target;
        active().setTrackingPlayer(true);
    }

    public void update(float delta) {
        for (var room : loader.world.rooms) {
            var manager = loaded.get(room.id);
            if (manager == null) continue;
            var instance = (PhysicalPlayableRoom) manager.getCurrentRoom();
            boolean global = instance.roomGameObjectList.stream().anyMatch(obj ->
                obj.roomScope == official.sketchbook.engine.util.enumerators.RoomObjectScope.GLOBAL);
            var mode = room.effectiveMode(global);
            if (mode == RoomMode.INACTIVE) {
                boolean resident = manager.mainPlayer != null || instance.roomGameObjectList.stream().anyMatch(Vehicle.class::isInstance);
                if (!global && !room.forceInactive && !resident) {
                    room.capture(instance, manager);
                    loaded.remove(room.id);
                    manager.disposeGraphics();
                    manager.dispose();
                }
                continue;
            }
            manager.update(delta);
            manager.postUpdate();
            if (mode == RoomMode.SIMULATED) RayCastPool.getInstance(manager.getPhysicsWorld()).freeAllActive();
        }
        var source = active();
        var player = source.mainPlayer;
        if (player == null || !source.controlsPlayer() || player.roomScope != RoomObjectScope.GLOBAL
            || player.getSurvivalMetricsC().depleted("life")) {
            passage.clear();
            return;
        }
        var exit = passage.poll(player, current.exits);
        if (exit != null) transfer(source, player, exit);
    }

    private void transfer(GameObjectDataManager source, Player player, RoomExit exit) {
        var target = loader.world.room(exit.targetRoom);
        var point = target.spawn(exit.targetSpawn);
        load(target);
        var destination = loaded.get(target.id);
        if (destination.mainPlayer != null) return;
        var spawn = new SpawnPoint();
        spawn.x = point.x;
        spawn.y = point.y;
        spawn.z = point.z;
        if (exit.matchHeight) {
            float relative = toPixels(player.getBody().getPosition().y) / source.getCurrentRoom().roomHeightPx;
            float desired = relative * destination.getCurrentRoom().roomHeightPx;
            for (int offset = 0; offset < destination.getCurrentRoom().roomHeightPx; offset += target.tileSize) {
                if (free(destination, spawn.x, desired + offset)) { spawn.y = desired + offset; break; }
                if (free(destination, spawn.x, desired - offset)) { spawn.y = desired - offset; break; }
            }
        }
        if (!free(destination, spawn.x, spawn.y)) return;
        var snapshot = player.captureState().player;
        var next = spawn.spawn(destination, destination.getCurrentRoom(), snapshot, Player.class);
        next.getBody().setLinearVelocity(player.getBody().getLinearVelocity());
        loader.replacePlayer(player, next);
        passage.clear();
        source.removeTransferredPlayer();
        destination.mainPlayer = next;
        activate(target.id, onLeave);
        passage.arrived();
    }

    private static boolean free(GameObjectDataManager manager, float x, float y) {
        float half = official.sketchbook.game.util.constants.WorldConstants.PlayerConstants.WIDTH / 2f;
        var room = manager.getCurrentRoom();
        if (x < half || y < half || x + half > room.roomWidthPx || y + half > room.roomHeightPx) return false;
        boolean[] clear = {true};
        manager.getPhysicsWorld().QueryAABB(fixture -> {
            if (!fixture.isSensor() && fixture.getFilterData().maskBits != 0) clear[0] = false;
            return clear[0];
        }, toMeters(x-half), toMeters(y-half), toMeters(x+half), toMeters(y+half));
        return clear[0];
    }

    public void saveWorld() {
        for (var room : loader.world.rooms) {
            var manager = loaded.get(room.id);
            if (manager != null) room.capture((PhysicalPlayableRoom) manager.getCurrentRoom(), manager);
        }
        loader.savePlayers();
        loader.saveWorld();
    }

    public void savePlayer() {
        loader.savePlayers();
    }

    @Override public void dispose() {
        passage.clear();
        for (var manager : loaded.values()) {
            manager.disposeGraphics();
            manager.dispose();
        }
        loaded.clear();
    }
}
