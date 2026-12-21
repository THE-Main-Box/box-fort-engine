package official.sketchbook.game.dataManager_related;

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
                if (!global && !room.forceInactive) {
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
    }

    public void saveWorld() {
        for (var room : loader.world.rooms) {
            var manager = loaded.get(room.id);
            if (manager != null) room.capture((PhysicalPlayableRoom) manager.getCurrentRoom(), manager);
        }
        loader.saveWorld();
    }

    public void savePlayer() {
        loader.savePlayers();
    }

    @Override public void dispose() {
        for (var manager : loaded.values()) {
            manager.disposeGraphics();
            manager.dispose();
        }
        loaded.clear();
    }
}
