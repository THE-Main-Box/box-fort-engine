package official.sketchbook.game.world_gen.serialization.world;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.util.exceptions.LocalToPersistenceDataCoherenceException;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.blueprint.room.GridChunks;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import official.sketchbook.engine.world_gen.util.LayerGenerationRegistry;
import official.sketchbook.engine.world_gen.util.RoomGenerator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@Editable(kind = Editable.Kind.STATE, name = "World")
@SaveType("world")
public final class WorldSave {

    public static final String WORLD_FILE = "world.json";

    @SaveField public int version = 1;
    @SaveField public int id;
    @SaveField public String name;
    @SaveField("tile_size") public int tileSize;
    @SaveField("layer_generation_styles") public int[] styles;
    @SaveField public GridChunks grid;
    @SaveField public List<SaveData> generators = new ArrayList<>();

    public void addStyle(GenerationStyle style) {
        generators.add(SaveMapper.document(style));
    }

    public void setBlueprint(RoomBlueprint bp) {
        GridChunks packed = GridChunks.compress(bp.grid);
        if (packed.width() != bp.gridWidth || packed.height() != bp.gridHeight) {
            throw new LocalToPersistenceDataCoherenceException("Dimensões do blueprint incompatíveis com a grid");
        }
        if (bp.layerGenerationStyles == null || bp.layerGenerationStyles.length != packed.layerCount()) {
            throw new LocalToPersistenceDataCoherenceException("A grid exige um estilo por camada");
        }
        id = bp.id;
        name = bp.name;
        styles = bp.layerGenerationStyles.clone();
        grid = packed;
    }

    public RoomBlueprint toBlueprint() {
        return new RoomBlueprint(id, name, grid.width(), grid.height(), styles.clone(), grid.decompress());
    }

    public void capture(PhysicalPlayableRoom room, PhysicalGameObjectDataManager manager) {
        if (id != room.getRoomId()) throw new LocalToPersistenceDataCoherenceException("Sala diferente do save");
        bind(room, manager);
        grid = room.compressGrid();
        styles = new int[room.getLayerCount()];
        for (int z = 0; z < styles.length; z++) styles[z] = room.getLayerGenerationStyle(z);
    }

    /** A sala precisa ser associada ao manager antes de gerar objetos de cada camada. */
    public record Prepared(PhysicalPlayableRoom room, LayerGenerationRegistry registry) {
        public void generate() {
            RoomGenerator.generate(room, registry);
        }
    }

    public Prepared prepare(PhysicalGameObjectDataManager manager) {
        if (version != 1) throw new LocalToPersistenceDataCoherenceException("Versão de mundo não suportada: " + version);
        if (tileSize <= 0 || (long) tileSize * Math.max(grid.width(), grid.height()) > Integer.MAX_VALUE) {
            throw new LocalToPersistenceDataCoherenceException("Tamanho de tile inválido: " + tileSize);
        }
        if (styles.length != grid.layerCount()) {
            throw new LocalToPersistenceDataCoherenceException("A grid exige um estilo por camada");
        }
        var room = new PhysicalPlayableRoom(id, 0, 0, manager.getPhysicsWorld());
        room.initRoomGrid(grid.decode(), tileSize);
        for (int z = 0; z < styles.length; z++) room.setLayerGenerationStyle(z, styles[z]);
        return new Prepared(room, bind(room, manager));
    }

    private LayerGenerationRegistry bind(PhysicalPlayableRoom room, PhysicalGameObjectDataManager manager) {
        var registry = new LayerGenerationRegistry();
        var definitions = new HashMap<Integer, GenerationStyle.Bound>();
        for (SaveData document : generators) {
            var generator = GenerationStyle.read(document);
            int style = generator.style;
            if (style < 0 || registry.has(style)) {
                throw new LocalToPersistenceDataCoherenceException("Estilo reservado ou repetido: " + style);
            }
            var bound = generator.bind(manager, tileSize);
            definitions.put(style, bound);
            registry.register(style, bound.resolver());
        }

        for (int z = 0; z < room.getLayerCount(); z++) {
            int style = room.getLayerGenerationStyle(z);
            if (style == -1) continue;
            var bound = definitions.get(style);
            if (bound == null) {
                throw new LocalToPersistenceDataCoherenceException("Camada " + z + ": estilo ausente " + style);
            }
            for (var rect : room.getTileClusters(z)) {
                int tile = room.getGridDataAt(z, rect.y, rect.x);
                if (!bound.tiles().contains(tile)) {
                    throw new LocalToPersistenceDataCoherenceException("Camada " + z + ", estilo " + style
                        + ": tile desconhecida " + tile + " em (" + rect.x + ", " + rect.y + ")");
                }
            }
        }
        return registry;
    }
}
