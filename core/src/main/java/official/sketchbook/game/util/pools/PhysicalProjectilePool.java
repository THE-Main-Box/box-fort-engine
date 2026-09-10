package official.sketchbook.game.util.pools;

import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.engine.data_management.RenderableObjectManager;
import official.sketchbook.engine.obj_tree.projectile_related.models.PhysicalProjectile;
import official.sketchbook.game.projectile_related.factories.ProjectileFactory;

public class PhysicalProjectilePool<T extends PhysicalProjectile> extends ProjectilePool<T> {
    private World world;

    public PhysicalProjectilePool(
        RenderableObjectManager renderTree,
        World world,
        Class<T> projectileType
    ) {
        super(
            renderTree,
            projectileType
        );
        this.world = world;
    }

    @Override
    protected T newObject() {
        return ProjectileFactory.createByType(projectileType, this, world);
    }

    @Override
    protected void nullifyReferences() {
        super.nullifyReferences();
        world = null;
    }

    public World getWorld() {
        return world;
    }
}
