package official.sketchbook.game.world_gen.generation_strategies;

import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import official.sketchbook.engine.world_gen.model.TilePhysicsConfig;
import official.sketchbook.engine.world_gen.util.LayerGenerationResolver;
import official.sketchbook.engine.world_gen.util.TileClusterUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static official.sketchbook.PhysicsConfiguration.toMeters;


public class StandardTileGenerationStrategy implements LayerGenerationResolver {
    private final int tileSizePx;
    private final Map<Integer, TilePhysicsConfig> configByTileId;

    public StandardTileGenerationStrategy(int tileSizePx, List<TilePhysicsConfig> configs) {
        this.tileSizePx = tileSizePx;
        this.configByTileId = new HashMap<>();
        for (TilePhysicsConfig config : configs) {
            configByTileId.put(config.tileId, config);
        }
    }

    @Override
    public void resolve(PhysicalPlayableRoom room, int layer) {
        for (var rect : room.getTileClusters(layer)) {
            var config = configByTileId.get(room.getGridDataAt(layer, rect.y, rect.x));
            if (config == null) continue;
            if (config.mergeable) {
                createCluster(room, rect, config);
            } else {
                for (int y = rect.y; y < rect.y + rect.height; y++) {
                    for (int x = rect.x; x < rect.x + rect.width; x++) {
                        createCluster(room, new TileClusterUtil.ClusterRect(x, y, 1, 1), config);
                    }
                }
            }
        }
    }

    private void createCluster(PhysicalPlayableRoom room, TileClusterUtil.ClusterRect cluster, TilePhysicsConfig config) {
        FixtureData fixture = config.fixtureFactory.create(cluster.width, cluster.height);
        Body body = config.ownBodyPerCluster
            ? createIndependentBody(room, cluster)
            : room.getOrCreateSharedStaticBody();
        attachFixture(body, fixture, cluster, config);
    }

    private Body createIndependentBody(PhysicalPlayableRoom room, TileClusterUtil.ClusterRect cluster) {
        BodyDef bodyDef = new BodyDef();
        bodyDef.type = BodyDef.BodyType.StaticBody;
        bodyDef.position.set(
            toMeters(room.getRoomXPos() + (cluster.x * tileSizePx)),
            toMeters(room.getRoomYPos() + (cluster.y * tileSizePx))
        );

        Body body = room.getPhysicsWorld().createBody(bodyDef);

        if (room.nativeBodies == null) room.nativeBodies = new java.util.ArrayList<>();
        room.nativeBodies.add(body);

        return body;
    }

    private void attachFixture(
        Body targetBody,
        FixtureData fixtureData,
        TileClusterUtil.ClusterRect cluster,
        TilePhysicsConfig config
    ) {
        float clusterCenterOffsetX = (cluster.width * tileSizePx) / 2f;
        float clusterCenterOffsetY = (cluster.height * tileSizePx) / 2f;

        float offsetX, offsetY;

        if (config.ownBodyPerCluster) {
            offsetX = clusterCenterOffsetX;
            offsetY = clusterCenterOffsetY;
        } else {
            offsetX = (cluster.x * tileSizePx) + clusterCenterOffsetX;
            offsetY = (cluster.y * tileSizePx) + clusterCenterOffsetY;
        }

        FixtureData positioned = new FixtureData(
            fixtureData.density,
            fixtureData.restitution,
            fixtureData.friction,
            fixtureData.globalOffsetX,
            fixtureData.globalOffsetY,
            fixtureData.offsetX + offsetX,
            fixtureData.offsetY + offsetY,
            fixtureData.radius,
            fixtureData.width,
            fixtureData.height,
            fixtureData.categoryBit,
            fixtureData.maskBit,
            fixtureData.isCircle(),
            fixtureData.isSensor()
        );

        List<Fixture> created = BodyCreatorHelper.createFixturesFromData(positioned, targetBody);

        if (config.objectType == null) return; // sem tipo configurado, não marca

        GameObjectTag tag = new GameObjectTag(config.objectType, null);
        for (Fixture fixture : created) {
            fixture.setUserData(tag);
        }
    }
}
