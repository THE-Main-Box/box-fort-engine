package official.sketchbook.game.world_gen.generation_strategies;

import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;
import official.sketchbook.game.gameObject_related.liquid.model.RoomLiquid;
import official.sketchbook.game.gameObject_related.liquid.util.LiquidRegion;
import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import official.sketchbook.engine.world_gen.util.LayerGenerationResolver;
import official.sketchbook.game.gameObject_related.liquid.util.LiquidColumns;
import java.util.Map;
import java.util.Set;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import official.sketchbook.engine.simulation.liquid.WaveSurface;
import static official.sketchbook.game.util.constants.WorldConstants.Liquid.*;

/** Uma camada de líquido, com ondas apenas nos trechos expostos ao ar. */
public class LiquidGenerationStrategy implements LayerGenerationResolver {

    private final PhysicalGameObjectDataManager worldDataManager;
    private final LiquidData liquidData;
    private final int liquidTileId;
    private final int tileSizePx;
    private final boolean dynamic;

    public LiquidGenerationStrategy(
        PhysicalGameObjectDataManager worldDataManager,
        LiquidData liquidData,
        int liquidTileId,
        int tileSizePx
    ) {
        this(worldDataManager, liquidData, liquidTileId, tileSizePx, false);
    }

    public LiquidGenerationStrategy(PhysicalGameObjectDataManager worldDataManager, LiquidData liquidData,
                                    int liquidTileId, int tileSizePx, boolean dynamic) {
        this.dynamic = dynamic;
        this.worldDataManager = worldDataManager;
        this.liquidData = liquidData;
        this.liquidTileId = liquidTileId;
        this.tileSizePx = tileSizePx;
    }

    private Map<Integer, Set<Integer>> solidTiles = Map.of();

    public void setSolidTiles(Map<Integer, Set<Integer>> solidTiles) {
        this.solidTiles = solidTiles;
    }

    @Override
    public void resolve(PhysicalPlayableRoom room, int layer) {
        var regions = LiquidColumns.build(room, layer, liquidTileId, tileSizePx, solidTiles);
        if (regions.isEmpty()) return;
        if (dynamic) {
            var exposed = new ArrayList<LiquidRegion>();
            for (var region : regions) if (region.exposed()) exposed.add(region);
            connectSurfaces(exposed);
        }
        new RoomLiquid(worldDataManager, room, liquidData, regions);
    }

    private void connectSurfaces(List<LiquidRegion> regions) {
        regions.sort(Comparator.comparingDouble((LiquidRegion r) -> r.getY() + r.getHeight())
            .thenComparingDouble(LiquidRegion::getX));
        for (int i = 0; i < regions.size();) {
            LiquidRegion first = regions.get(i);
            float level = first.getY() + first.getHeight();
            float end = first.getX();
            float limit = MAX_AMPLITUDE_PX;
            int start = i;
            while (i < regions.size()) {
                LiquidRegion r = regions.get(i);
                if (r.getX() != end || r.getY() + r.getHeight() != level) break;
                limit = Math.min(limit, r.getHeight() * 0.9f);
                end += r.getWidth();
                i++;
            }
            var wave = new WaveSurface(first.getX(), level, end - first.getX(), WAVE_SPACING_PX,
                limit, liquidData.propagationSpeed, liquidData.waveDamping);
            for (int j = start; j < i; j++) regions.get(j).setSurface(wave);
        }
    }

}
