package official.sketchbook.game.world_gen.generation_strategies;

import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;
import official.sketchbook.game.gameObject_related.liquid.model.RoomLiquid;
import official.sketchbook.game.gameObject_related.liquid.util.LiquidRegion;
import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import official.sketchbook.engine.world_gen.util.LayerGenerationResolver;
import official.sketchbook.engine.world_gen.util.TileClusterUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import official.sketchbook.engine.simulation.liquid.WaveSurface;
import static official.sketchbook.game.util.constants.WorldConstants.Liquid.*;

/**
 * Resolver de gera??o de l?quido para UMA camada. Agrupa tiles adjacentes
 * do mesmo id (via TileClusterUtil) em clusters, converte cada cluster em
 * um LiquidRegion (em pixels, considerando a posi??o da sala e o tamanho
 * de tile) e instancia um ?nico RoomLiquid com todas as regi?es encontradas.
 * <p>
 * N?o acessa WorldConstants.TILE_SIZE_PX diretamente ? tileSizePx ? sempre
 * recebido de fora (construtor), pra n?o acoplar o engine a uma constante
 * do lado do jogo.
 * <p>
 * Uma inst?ncia desta classe ? configurada para UM id de l?quido espec?fico
 * (ex: "water" no id 2) ? se a sala tiver m?ltiplos tipos de l?quido em
 * camadas diferentes, cada camada recebe sua pr?pria inst?ncia registrada
 * sob um estilo de gera??o distinto.
 */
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

    @Override
    public void resolve(PhysicalPlayableRoom room, int layer) {
        List<LiquidRegion> regionList = new ArrayList<>();
        List<LiquidRegion> exposed = new ArrayList<>();
        for (var cluster : room.getTileClusters(layer)) {
            if (room.getGridDataAt(layer, cluster.y, cluster.x) == liquidTileId) {
                if (!dynamic) {
                    regionList.add(toLiquidRegion(room, cluster));
                    continue;
                }
                // Separa trechos cobertos por outra região na mesma camada.
                int above = cluster.y + cluster.height;
                int end = cluster.x + cluster.width;
                for (int x = cluster.x; x < end;) {
                    int start = x;
                    boolean free = exposedAt(room, layer, above, x++);
                    while (x < end && free == exposedAt(room, layer, above, x)) x++;
                    var region = toLiquidRegion(room, new TileClusterUtil.ClusterRect(
                        start, cluster.y, x - start, cluster.height));
                    regionList.add(region);
                    if (free) exposed.add(region);
                }
            }
        }

        if (regionList.isEmpty()) return;

        connectSurfaces(exposed);
        new RoomLiquid(worldDataManager, room, liquidData, regionList);
    }

    private boolean exposedAt(PhysicalPlayableRoom room, int layer, int y, int x) {
        return y == room.gridHeight || room.getGridDataAt(layer, y, x) == 0;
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

    private LiquidRegion toLiquidRegion(PhysicalPlayableRoom room, TileClusterUtil.ClusterRect cluster) {
        float x = room.getRoomXPos() + (cluster.x * tileSizePx);
        float y = room.getRoomYPos() + (cluster.y * tileSizePx);
        float width = cluster.width * tileSizePx;
        float height = cluster.height * tileSizePx;

        return new LiquidRegion(x, y, width, height);
    }
}
