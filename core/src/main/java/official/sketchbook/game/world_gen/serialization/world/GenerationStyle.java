package official.sketchbook.game.world_gen.serialization.world;

import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.util.exceptions.LocalToPersistenceDataCoherenceException;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.model.TilePhysicsConfig;
import official.sketchbook.engine.world_gen.util.LayerGenerationResolver;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;
import official.sketchbook.game.util.enumerators.CollisionLayers;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.game.world_gen.generation_strategies.LiquidGenerationStrategy;
import official.sketchbook.game.world_gen.generation_strategies.StandardTileGenerationStrategy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static official.sketchbook.engine.util.exceptions.LocalToPersistenceDataCoherenceException.resolve;

/** Um estilo liga uma configuração persistida ao gerador local e aos IDs aceitos por ele. */
public abstract class GenerationStyle {
    private static final List<Class<? extends GenerationStyle>> TYPES = List.of(Structure.class, Liquid.class);

    @SaveField public int style;

    public record Bound(LayerGenerationResolver resolver, Set<Integer> tiles) {}

    public abstract Bound bind(PhysicalGameObjectDataManager manager, int pixels);

    public static GenerationStyle read(SaveData data) {
        // Normaliza saves antigos antes de ler e persistir o gerador novamente.
        if ("liquid".equals(data.getTypeKey()) && data.has("wave_speed_px")) {
            if (!data.has("propagation_speed")) data.put("propagation_speed", data.getFloatRequired("wave_speed_px"));
            data.raw().remove("wave_speed_px");
        }
        for (var type : TYPES) {
            if (SaveMapper.key(type).equals(data.getTypeKey())) return SaveMapper.document(data, type);
        }
        throw new LocalToPersistenceDataCoherenceException("Gerador desconhecido: " + data.getTypeKey());
    }

    @SaveType("structure")
    public static final class Structure extends GenerationStyle {
        @SaveField public List<Tile> tiles = new ArrayList<>();

        @Override
        public Bound bind(PhysicalGameObjectDataManager manager, int pixels) {
            var ids = new HashSet<Integer>();
            var configs = new ArrayList<TilePhysicsConfig>();
            for (Tile tile : tiles) {
                if (tile.id == 0 || !ids.add(tile.id)) {
                    throw new LocalToPersistenceDataCoherenceException("Estilo " + style + ": tile reservada ou repetida " + tile.id);
                }
                configs.add(tile.config(pixels));
            }
            return new Bound(new StandardTileGenerationStrategy(pixels, configs), ids);
        }
    }

    public static final class Tile implements EmbeddedSaveData {
        @SaveField(identifier = true) public int id;
        @SaveField(required = false) public int red = 82;
        @SaveField(required = false) public int green = 110;
        @SaveField(required = false) public int blue = 132;
        @SaveField("object_type") public String objectType;
        @SaveField public List<String> category = new ArrayList<>();
        @SaveField public List<String> mask = new ArrayList<>();
        @SaveField(required = false) public boolean mergeable = true;
        @SaveField(value = "own_body", required = false) public boolean ownBody;
        @SaveField(required = false) public boolean sensor;
        @SaveField(required = false) public float density;
        @SaveField(required = false) public float restitution;
        @SaveField(required = false) public float friction;

        @Override
        public void load(SaveData data) {
            // O formato anterior aceitava uma única categoria em texto.
            if (data.raw().get("category") instanceof String value) {
                data = SaveData.of(new java.util.LinkedHashMap<>(data.raw()));
                data.putStringList("category", List.of(value));
            }
            EmbeddedSaveData.super.load(data);
        }

        private static int bits(List<String> layers, String path) {
            int bits = 0;
            for (String layer : layers) bits |= resolve(CollisionLayers.class, layer, path).bit();
            return bits;
        }

        private TilePhysicsConfig config(int pixels) {
            String path = "tile " + id + ".";
            var type = resolve(ObjectType.class, objectType, path + "object_type");
            int categoryBit = bits(category, path + "category");
            int maskBits = bits(mask, path + "mask");
            return new TilePhysicsConfig(id, mergeable, ownBody, type,
                (w, h) -> new FixtureData(density, restitution, friction, 0, 0, 0, 0, 0,
                    w * pixels, h * pixels, categoryBit, maskBits, false, sensor));
        }
    }

    @SaveType("liquid")
    public static final class Liquid extends GenerationStyle {
        @SaveField(value = "room_scope", required = false) public RoomObjectScope scope = RoomObjectScope.LOCAL;
        @SaveField("tile_id") public int tileId;
        @SaveField public int id;
        @SaveField(identifier = true) public String name;
        @SaveField public float density;
        @SaveField public float drag;
        @SaveField(required = false) public float viscosity = LiquidData.WATER_VISCOSITY;
        @SaveField(value = "dynamic_surface", required = false) public boolean dynamicSurface;
        @SaveField(value = "propagation_speed", required = false) public float propagationSpeed = LiquidData.DEFAULT_PROPAGATION_SPEED;
        @SaveField(value = "wave_impact_multiplier", required = false) public float waveImpactMultiplier = 1f;
        @SaveField(required = false) public int red = 30;
        @SaveField(required = false) public int green = 128;
        @SaveField(required = false) public int blue = 195;
        @SaveField(required = false) public float opacity = 1f;
        @SaveField(required = false) public LiquidData.Gradient gradient;
        @SaveField(value = "wave_damping", required = false) public float waveDamping = -1f;

        @Override
        public Bound bind(PhysicalGameObjectDataManager manager, int pixels) {
            if (tileId == 0) throw new LocalToPersistenceDataCoherenceException("Tile 0 reservada para vazio");
            return new Bound(new LiquidGenerationStrategy(manager, material(), tileId, pixels, dynamicSurface), Set.of(tileId));
        }

        public LiquidData material() {
            var liquid = new LiquidData(name, id, density, drag, propagationSpeed, waveDamping,
                waveImpactMultiplier, red, green, blue, opacity, gradient, viscosity);
            liquid.scope = scope;
            return liquid;
        }
    }
}
