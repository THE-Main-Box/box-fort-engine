package official.sketchbook.engine.world_gen.blueprint.room;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

@Editable(kind = Editable.Kind.BLUEPRINT, name = "World")
@SaveType("room_blueprint")
public class RoomBlueprint implements EmbeddedSaveData {
    @SaveField public int id;
    @SaveField(required = false) public String name;
    @SaveField("grid_width") public int gridWidth;
    @SaveField("grid_height") public int gridHeight;
    @SaveField("layer_generation_styles") public int[] layerGenerationStyles;
    @SaveField(value = "grid", required = false) public int[][][] grid;

    public RoomBlueprint() {}

    @Override
    public void load(SaveData data) {
        EmbeddedSaveData.super.load(data);
        if (name == null || name.isEmpty()) name = data.getString("debug_name", String.valueOf(id));
    }

    public RoomBlueprint(
        int id,
        String name,
        int gridWidth,
        int gridHeight,
        int[] layerGenerationStyles,
        int[][][] grid
    ) {
        this.id = id;
        this.name = (name == null || name.isEmpty())
            ? String.valueOf(id)
            : name;
        this.gridWidth = gridWidth;
        this.gridHeight = gridHeight;
        this.layerGenerationStyles = layerGenerationStyles;
        this.grid = grid; // pode ser null
    }

    public RoomBlueprint(
        String name,
        int gridWidth,
        int gridHeight,
        int[] layerGenerationStyles,
        int[][][] grid
    ) {
        this(
            generateId(),
            name,
            gridWidth,
            gridHeight,
            layerGenerationStyles,
            grid
        );
    }

    public boolean hasGrid() {
        return grid != null;
    }


    /**
     * Gera um id a partir dos ?ltimos d?gitos do timestamp atual (ms) ?
     * curto, sem depend?ncia de estado est?tico compartilhado (nada de
     * contador global), suficiente pra diferenciar blueprints geradas
     * em momentos distintos.
     */
    public static int generateId() {
        return (int) (System.currentTimeMillis() % 1_000_000);
    }
}
