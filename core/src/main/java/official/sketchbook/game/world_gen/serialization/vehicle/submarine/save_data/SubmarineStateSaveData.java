package official.sketchbook.game.world_gen.serialization.vehicle.submarine.save_data;


import official.sketchbook.engine.util.exceptions.SaveDataException;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveDataInstance;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineState;

public class SubmarineStateSaveData extends SaveDataInstance<SubmarineState> {
    public static final String TYPE_KEY = "submarine_state";

    private SubmarineBlueprint submarine;
    private float spawnX, spawnY;

    @Override
    public void loadFields(SaveData data) {
        submarine = data.getEmbedded("submarine", SubmarineBlueprint.class);
        spawnX = data.getFloatRequired("spawn_x");
        spawnY = data.getFloatRequired("spawn_y");
    }

    @Override
    protected SubmarineState executeInstantiation() throws SaveDataException {
        return new SubmarineState(submarine, spawnX, spawnY);
    }

    @Override
    public SaveData save(SubmarineState instance) {
        return new SaveData()
            .putEmbedded("submarine", instance.submarine)
            .put("spawn_x", instance.spawnX)
            .put("spawn_y", instance.spawnY);
    }
}
