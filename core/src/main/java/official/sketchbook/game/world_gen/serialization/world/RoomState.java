package official.sketchbook.game.world_gen.serialization.world;

import official.sketchbook.engine.world_gen.blueprint.room.SpawnPoint;
import official.sketchbook.engine.world_gen.blueprint.room.RoomExit;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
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
import java.util.Set;
import java.util.HashSet;
import official.sketchbook.game.world_gen.generation_strategies.LiquidGenerationStrategy;

@SaveType("room_state")
public final class RoomState implements EmbeddedSaveData {
    @SaveField(value = "room_mode", required = false) public RoomMode mode = RoomMode.INACTIVE;
    @SaveField(value = "force_inactive", required = false) public boolean forceInactive;

    public boolean legacyLayout;

    @Override public void load(SaveData data) {
        legacyLayout = !data.has("exits") && !data.has("spawn_points");
        EmbeddedSaveData.super.load(data);
    }

    /** A simulação automática não altera o modo escolhido no arquivo. */
    public RoomMode effectiveMode(boolean hasGlobal) {
        if (mode == RoomMode.ACTIVE) return mode;
        if (forceInactive) return RoomMode.INACTIVE;
        return hasGlobal ? RoomMode.SIMULATED : mode;
    }

    @SaveField(value = "blueprint_id", required = false) public int blueprintId;

    @SaveField public int version = 1;
    @SaveField(required = false) public java.util.List<SaveData> placements = new java.util.ArrayList<>();
    @SaveField(value = "spawn_points", required = false) public java.util.List<SpawnPoint> spawns = new java.util.ArrayList<>();
    @SaveField(required = false) public java.util.List<RoomExit> exits = new java.util.ArrayList<>();
    @SaveField public int id;
    @SaveField(identifier = true) public String name;
    @SaveField("tile_size") public int tileSize;
    @SaveField("layer_generation_styles") public int[] styles;
    @SaveField public GridChunks grid;
    @SaveField public List<SaveData> generators = new ArrayList<>();

    public SpawnPoint spawn(String key) {
        for (var spawn : spawns) if (spawn.id.equals(key)) return spawn;
        throw new IllegalArgumentException("Unknown spawn " + key + " in room " + id);
    }

    public void validate() {
        var names = new HashSet<String>();
        for (var point : spawns)
            if (point.id.isBlank() || !names.add(point.id) || !Float.isFinite(point.z)
                || !(point.x >= 0 && point.y >= 0 && point.x < grid.width()*tileSize && point.y < grid.height()*tileSize))
                throw new IllegalArgumentException("Invalid spawn " + point.id);
        names.clear();
        for (var exit : exits)
            if (exit.id.isBlank() || !names.add(exit.id) || exit.targetRoom <= 0 || exit.targetSpawn.isBlank()
                || !(exit.x >= 0 && exit.y >= 0 && exit.width > 0 && exit.height > 0
                && exit.x + exit.width <= grid.width()*tileSize && exit.y + exit.height <= grid.height()*tileSize))
                throw new IllegalArgumentException("Invalid exit " + exit.id);
        for (var data : placements) RoomPlacement.validate(this, data);
        validateDimensions();
        var definitions = definitions(null);
        var decoded = grid.decode();
        for (int i = 0; i < styles.length; i++) {
            if (styles[i] == -1) continue;
            var bound = requireStyle(definitions, styles[i]);
            for (var rect : decoded.clusters().get(i)) {
                validateTile(bound, i, styles[i], rect.x, rect.y, decoded.grid()[i][rect.y][rect.x]);
            }
        }
    }

    public void addStyle(GenerationStyle style) {
        generators.add(SaveMapper.document(style));
    }

    public void setBlueprint(RoomBlueprint bp) {
        GridChunks packed = GridChunks.compress(worldGrid(bp));
        if (packed.width() != bp.gridWidth || packed.height() != bp.gridHeight) {
            throw new LocalToPersistenceDataCoherenceException("Dimensões do blueprint incompatíveis com a grid");
        }
        if (bp.layerGenerationStyles == null || bp.layerGenerationStyles.length != packed.layerCount()) {
            throw new LocalToPersistenceDataCoherenceException("A grid exige um estilo por camada");
        }
        if (bp.generators != null) generators = new ArrayList<>(bp.generators);
        placements = new ArrayList<>(bp.placements);
        spawns = new ArrayList<>(bp.spawns);
        exits = new ArrayList<>(bp.exits);
        blueprintId = bp.id;
        name = bp.name;
        styles = bp.layerGenerationStyles.clone();
        grid = packed;
    }

    // O mundo físico exige uma resolução comum. Expande apenas a cópia destinada ao save.
    private static int[][][] worldGrid(RoomBlueprint bp) {
        if (bp.grid == null || bp.grid.length == 0 || bp.gridWidth <= 0 || bp.gridHeight <= 0
            || (long) bp.gridWidth * bp.gridHeight > 16_777_216 / bp.grid.length) {
            throw new LocalToPersistenceDataCoherenceException("Dimensões de sala inválidas");
        }
        var layers = bp.grid.clone();
        for (int z = 0; z < layers.length; z++) {
            var layer = bp.grid[z];
            if (layer.length != bp.gridHeight || layer[0].length == 0 || bp.gridWidth % layer[0].length != 0) {
                throw new LocalToPersistenceDataCoherenceException("Resolução incompatível na camada " + z);
            }
            int scale = bp.gridWidth / layer[0].length;
            if (scale == 1) continue;
            layers[z] = new int[bp.gridHeight][bp.gridWidth];
            for (int y = 0; y < bp.gridHeight; y++) {
                if (layer[y].length != layer[0].length) {
                    throw new LocalToPersistenceDataCoherenceException("Camada irregular: " + z);
                }
                for (int x = 0; x < bp.gridWidth; x++) layers[z][y][x] = layer[y][x / scale];
            }
        }
        return layers;
    }

    public RoomBlueprint toBlueprint() {
        var bp = new RoomBlueprint(blueprintId, name, grid.width(), grid.height(), styles.clone(), grid.decompress());
        bp.placements = new ArrayList<>(placements);
        bp.spawns = new ArrayList<>(spawns);
        bp.exits = new ArrayList<>(exits);
        bp.generators = new ArrayList<>(generators);
        return bp;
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

    private void validateDimensions() {
        if (version != 1) throw new LocalToPersistenceDataCoherenceException("Versão de sala não suportada: " + version);
        if (tileSize <= 0 || (long) tileSize * Math.max(grid.width(), grid.height()) > Integer.MAX_VALUE) {
            throw new LocalToPersistenceDataCoherenceException("Tamanho de tile inválido: " + tileSize);
        }
        if (styles.length != grid.layerCount()) {
            throw new LocalToPersistenceDataCoherenceException("A grid exige um estilo por camada");
        }
    }

    public Prepared prepare(PhysicalGameObjectDataManager manager) {
        validateDimensions();
        var room = new PhysicalPlayableRoom(id, 0, 0, manager.getPhysicsWorld());
        room.initRoomGrid(grid.decode(), tileSize);
        for (int z = 0; z < styles.length; z++) room.setLayerGenerationStyle(z, styles[z]);
        return new Prepared(room, bind(room, manager));
    }

    private HashMap<Integer, GenerationStyle.Bound> definitions(PhysicalGameObjectDataManager manager) {
        var definitions = new HashMap<Integer, GenerationStyle.Bound>();
        var solids = new HashMap<Integer, Set<Integer>>();
        for (SaveData document : generators) {
            var generator = GenerationStyle.read(document);
            int style = generator.style;
            if (style < 0 || definitions.containsKey(style)) {
                throw new LocalToPersistenceDataCoherenceException("Estilo reservado ou repetido: " + style);
            }
            definitions.put(style, generator.bind(manager, tileSize));
            if (generator instanceof GenerationStyle.Structure structure) {
                var ids = new HashSet<Integer>();
                for (var tile : structure.tiles) if (!tile.sensor) ids.add(tile.id);
                solids.put(style, ids);
            }
        }
        for (var bound : definitions.values()) {
            if (bound.resolver() instanceof LiquidGenerationStrategy liquid) liquid.setSolidTiles(solids);
        }
        return definitions;
    }

    private GenerationStyle.Bound requireStyle(HashMap<Integer, GenerationStyle.Bound> definitions, int style) {
        var bound = definitions.get(style);
        if (bound == null) throw new LocalToPersistenceDataCoherenceException("Estilo ausente: " + style);
        return bound;
    }

    private void validateTile(GenerationStyle.Bound bound, int z, int style, int x, int y, int tile) {
        if (!bound.tiles().contains(tile)) {
            throw new LocalToPersistenceDataCoherenceException("Camada " + z + ", estilo " + style
                + ": tile desconhecida " + tile + " em (" + x + ", " + y + ")");
        }
    }

    private LayerGenerationRegistry bind(PhysicalPlayableRoom room, PhysicalGameObjectDataManager manager) {
        var registry = new LayerGenerationRegistry();
        var definitions = definitions(manager);
        definitions.forEach((style, bound) -> registry.register(style, bound.resolver()));
        for (int z = 0; z < room.getLayerCount(); z++) {
            int style = room.getLayerGenerationStyle(z);
            if (style == -1) continue;
            var bound = requireStyle(definitions, style);
            for (var rect : room.getTileClusters(z)) {
                validateTile(bound, z, style, rect.x, rect.y, room.getGridDataAt(z, rect.y, rect.x));
            }
        }
        return registry;
    }
}
