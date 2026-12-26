package official.sketchbook.engine.world_gen.blueprint.room;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import official.sketchbook.engine.dataSavingSys.SaveContext;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.world_gen.model.PlayableRoom;

/** Position in room pixels, resolved by the blueprint's existing @OnInstantiate factory. */
public final class SpawnPoint implements EmbeddedSaveData {
    @SaveField(identifier = true) public String id = "spawn";
    @SaveField public float x, y, z;

    public <T> T spawn(PhysicalGameObjectDataManager manager, PlayableRoom room, Object blueprint, Class<T> type) {
        return new SaveContext(manager, room, new Vector2(x,y), new Vector3(x,y,z)).instantiate(blueprint, type);
    }
}
