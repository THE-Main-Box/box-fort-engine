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

    public LiquidGenerationStrategy(
        PhysicalGameObjectDataManager worldDataManager,
        LiquidData liquidData,
        int liquidTileId,
        int tileSizePx
    ) {
        this.worldDataManager = worldDataManager;
        this.liquidData = liquidData;
        this.liquidTileId = liquidTileId;
        this.tileSizePx = tileSizePx;
    }

    @Override
    public void resolve(PhysicalPlayableRoom room, int layer) {
        List<LiquidRegion> regionList = new ArrayList<>();
        for (var cluster : room.getTileClusters(layer)) {
            if (room.getGridDataAt(layer, cluster.y, cluster.x) == liquidTileId) {
                regionList.add(toLiquidRegion(room, cluster));
            }
        }

        if (regionList.isEmpty()) return;

        new RoomLiquid(worldDataManager, room, liquidData, regionList);
    }

    private LiquidRegion toLiquidRegion(PhysicalPlayableRoom room, TileClusterUtil.ClusterRect cluster) {
        float x = room.getRoomXPos() + (cluster.x * tileSizePx);
        float y = room.getRoomYPos() + (cluster.y * tileSizePx);
        float width = cluster.width * tileSizePx;
        float height = cluster.height * tileSizePx;

        return new LiquidRegion(x, y, width, height);
    }
}
