package official.sketchbook.game.projectile_related.factories;

import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.engine.data_management.RenderableObjectManager;
import official.sketchbook.engine.obj_tree.projectile_related.models.BaseProjectile;
import official.sketchbook.engine.util.pools.GlobalProjectilePool;
import official.sketchbook.game.projectile_related.model.Bullet;
import official.sketchbook.game.util.pools.PhysicalProjectilePool;

import java.util.HashMap;

public class ProjectilePoolFactory {

    private ProjectilePoolFactory() {}

    @SuppressWarnings("unchecked")
    public static void applyFactories(GlobalProjectilePool pool, RenderableObjectManager renderTree, World world) {
        var factories = new HashMap<Class<? extends BaseProjectile>, GlobalProjectilePool.ProjectilePoolFactory<?>>();
        factories.put(Bullet.class, type -> new PhysicalProjectilePool(renderTree, world, type));
        pool.setFactories(factories);
    }
}
