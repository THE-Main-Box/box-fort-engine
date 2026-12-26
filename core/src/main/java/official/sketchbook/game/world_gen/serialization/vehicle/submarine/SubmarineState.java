package official.sketchbook.game.world_gen.serialization.vehicle.submarine;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.dataSavingSys.OnInstantiate;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.game.gameObject_related.vehicle.Submarine;

import static official.sketchbook.PhysicsConfiguration.toPixels;

@Editable(kind = Editable.Kind.STATE, name = "Submarine")
@SaveType("submarine_state")
public class SubmarineState {
    // Zero indica a sala ativa no início da sessão (compatibilidade com saves antigos).
    @SaveField(value = "world_file", required = false) public String worldFile;
    @SaveField(value = "room_id", required = false) public int roomId;
    @SaveField(value = "spawn_point", required = false) public String spawnPoint = "";
    @SaveField(required = false) public float scale = 1;
    @SaveField public SubmarineBlueprint submarine;
    @SaveField("spawn_x") public float spawnX;
    @SaveField("spawn_y") public float spawnY;

    public static String fileName(String tag) {
        return tag + "_state.json";
    }

    public SubmarineState() {}

    public SubmarineState(SubmarineBlueprint submarine, float spawnX, float spawnY) {
        this.submarine = submarine;
        this.spawnX = spawnX;
        this.spawnY = spawnY;
    }

    public static SubmarineState capture(Submarine submarine) {
        Vector2 origin = submarine.getSections().get(0).getBody().getPosition();
        var state = new SubmarineState(SubmarineBlueprint.capture(submarine), toPixels(origin.x), toPixels(origin.y));
        state.roomId = submarine.getOwnerRoom().getRoomId();
        return state;
    }

    @OnInstantiate
    public Submarine instantiate(PhysicalGameObjectDataManager manager, PlayableRoom room) {
        return ScaledSubmarine.apply(submarine, scale).instantiate(manager, room, new Vector2(spawnX, spawnY));
    }
}
