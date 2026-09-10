package official.sketchbook.game.projectile_related.factories;

import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.engine.data_management.RenderableObjectManager;
import official.sketchbook.engine.obj_tree.projectile_related.models.BaseProjectile;
import official.sketchbook.engine.util.pools.GlobalProjectilePool;
import official.sketchbook.game.projectile_related.model.Bullet;
import official.sketchbook.game.util.pools.PhysicalProjectilePool;

import java.util.HashMap;
import java.util.Map;

public class ProjectilePoolFactory {

    public static Map<Class<? extends BaseProjectile>, GlobalProjectilePool.ProjectilePoolFactory<?>> factoryMap;

    static {
        factoryMap = new HashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static void initPoolFactories(RenderableObjectManager renderTree, World physicsWorld){
        factoryMap.put(Bullet.class,
            type -> new PhysicalProjectilePool(renderTree, physicsWorld, type)
        );
    }

    public static void applyFactories(GlobalProjectilePool pool){
        pool.setFactories(factoryMap);
    }

}
