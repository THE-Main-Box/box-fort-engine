package official.sketchbook.game.world_gen.serialization.player;

import com.badlogic.gdx.math.Vector3;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.OnInstantiate;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.game.gameObject_related.player.Player;

@Editable(kind = Editable.Kind.STATE, name = "Player")
@SaveType("player_state")
public final class PlayerState {
    @SaveField public PlayerBlueprint player;
    @SaveField public float x;
    @SaveField public float y;
    @SaveField public float z;

    public static PlayerState capture(Player player) {
        var state = new PlayerState();
        var pos = player.getTransform().pos;
        state.player = PlayerBlueprint.capture(player);
        state.x = pos.x;
        state.y = pos.y;
        state.z = pos.z;
        return state;
    }

    public static PlayerState fromSave(SaveData data) {
        // Saves antigos usavam o mesmo __type da BP e campos no nível da posição.
        if (SaveMapper.key(PlayerBlueprint.class).equals(data.getTypeKey())) {
            var state = new PlayerState();
            state.player = SaveMapper.document(data, PlayerBlueprint.class);
            state.x = data.getFloatRequired("x");
            state.y = data.getFloatRequired("y");
            state.z = data.getFloatRequired("z");
            return state;
        }
        return SaveMapper.document(data, PlayerState.class);
    }

    @OnInstantiate
    public Player instantiate(PhysicalGameObjectDataManager manager, PlayableRoom room) {
        return player.instantiate(manager, room, new Vector3(x, y, z));
    }
}
