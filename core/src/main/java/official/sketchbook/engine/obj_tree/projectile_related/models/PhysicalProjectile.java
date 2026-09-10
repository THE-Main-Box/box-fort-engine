package official.sketchbook.engine.obj_tree.projectile_related.models;

import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.PhysicalObjectII;
import official.sketchbook.engine.components.physics.MovableObjectPhysicsComponent;
import official.sketchbook.engine.components.physics.PhysicsComponent;
import official.sketchbook.game.util.pools.ProjectilePool;

import static official.sketchbook.PhysicsConfiguration.PPM;
import static official.sketchbook.PhysicsConfiguration.toMeters;

public abstract class PhysicalProjectile extends BaseProjectile implements PhysicalObjectII {
    protected World world;
    protected Body body;

    protected MovableObjectPhysicsComponent physicsC;

    public PhysicalProjectile(
        ProjectilePool<?> ownerPool,
        World world
    ) {
        super(ownerPool);
        this.world = world;
    }

    @Override
    public void launch() {
        super.launch();

        //Se o componente de física já estiver lidando com a aplicação da movimentação retornamos
        if (physicsC.autoApplyMovement) return;

        //Caso aidna precisemos lidar com a movimentação de forma manual, realizamos aqui
        physicsC.applyTrajectoryImpulse(
            toMeters(controllerC.launchSpeedY),
            toMeters(controllerC.launchSpeedX)
        );
    }

    /// Inicia os dados importantes da body e a body
    protected abstract void initPhysicsComponent();

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
        physicsC = null;
        body = null;
    }

    public PhysicsComponent getPhysicsC() {
        return physicsC;
    }

    public Body getBody() {
        return body;
    }

}
