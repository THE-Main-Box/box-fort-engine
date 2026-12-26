package official.sketchbook.engine.world_gen.blueprint.room;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.persistance.SaveDataArrayUtil;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

@Editable(kind = Editable.Kind.BLUEPRINT, name = "Room")
@SaveType("room_blueprint")
public class RoomBlueprint implements EmbeddedSaveData {
    @SaveField(required = false) public java.util.List<SaveData> placements = new java.util.ArrayList<>();
    @SaveField(value = "spawn_points", required = false) public java.util.List<SpawnPoint> spawns = new java.util.ArrayList<>();
    @SaveField(required = false) public java.util.List<RoomExit> exits = new java.util.ArrayList<>();
    @SaveField public int id;
    @SaveField(required = false) public String name;
    @SaveField("grid_width") public int gridWidth;
    @SaveField("grid_height") public int gridHeight;
    @SaveField("layer_generation_styles") public int[] layerGenerationStyles;
    @SaveField(required = false) public java.util.List<SaveData> generators;
    public int[][][] grid;

    public RoomBlueprint() {}

    @Override
    public SaveData toSaveData() {
        var data = EmbeddedSaveData.super.toSaveData();
        if (grid != null) data.put("grid", packedGrid());
        return data;
    }

    // A largura de cada camada da BP pode diferir da largura da sala.
    public SaveData packedGrid() {
        if (grid.length == 0 || grid.length != layerGenerationStyles.length) {
            throw new IllegalArgumentException("Número de camadas incompatível");
        }
        var layers = new java.util.ArrayList<SaveData>();
        for (var layer : grid) layers.add(GridChunks.compress(new int[][][]{layer}).toSaveData());
        return new SaveData().putList("packed_layers", layers);
    }

    @Override
    public void load(SaveData data) {
        EmbeddedSaveData.super.load(data);
        var stored = data.getSaveDataOrNull("grid");
        if (stored == null) grid = null;
        else if (stored.has("items")) grid = SaveDataArrayUtil.fromSaveData3D(stored);
        else if (stored.has("packed_layers")) {
            var layers = stored.getEmbeddedList("packed_layers", GridChunks.class);
            if (layers.isEmpty() || layers.size() != layerGenerationStyles.length) {
                throw new IllegalArgumentException("Número de camadas incompatível");
            }
            grid = new int[layers.size()][][];
            long cells = 0;
            for (int i = 0; i < grid.length; i++) {
                var layer = layers.get(i);
                cells += (long) layer.width() * layer.height();
                if (layer.layerCount() != 1 || cells > 16_777_216) {
                    throw new IllegalArgumentException("Camada inválida");
                }
                grid[i] = layer.decompress()[0];
            }
        } else grid = data.getEmbedded("grid", GridChunks.class).decompress();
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
