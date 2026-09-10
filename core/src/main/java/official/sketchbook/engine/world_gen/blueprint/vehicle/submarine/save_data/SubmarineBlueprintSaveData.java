package official.sketchbook.engine.world_gen.blueprint.vehicle.submarine.save_data;


import official.sketchbook.engine.util.exceptions.SaveDataException;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveDataInstance;
import official.sketchbook.engine.world_gen.blueprint.vehicle.submarine.SubmarineBlueprint;
import official.sketchbook.engine.world_gen.blueprint.vehicle.submarine.SubmarineNodeBlueprint;

import java.util.List;

public class SubmarineBlueprintSaveData extends SaveDataInstance<SubmarineBlueprint> {
    public static final String TYPE_KEY = "submarine_blueprint";

    private String tag;
    private List<SubmarineNodeBlueprint> nodes;

    @Override
    public void loadFields(SaveData data) {
        tag = data.getStringRequired("tag");
        nodes = data.getEmbeddedList("nodes", SubmarineNodeBlueprint.class);
    }

    @Override
    protected SubmarineBlueprint executeInstantiation() throws SaveDataException {
        SubmarineBlueprint bp = new SubmarineBlueprint();
        bp.tag = tag;
        bp.nodes = this.nodes;
        return bp;
    }

    @Override
    public SaveData save(SubmarineBlueprint instance) {
        SaveData data = new SaveData();
        data.put("tag", instance.tag);
        data.putEmbeddedList("nodes", instance.nodes);
        return data;
    }
}
