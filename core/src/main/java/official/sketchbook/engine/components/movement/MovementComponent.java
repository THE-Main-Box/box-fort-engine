package official.sketchbook.engine.components.movement;


import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.MovableObjectII;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.objects.MovementDataComponent;

public class MovementComponent implements Component {

    /// Referencia ao objeto capaz de se mover
    private MovableObjectII mob;

    public final MovementDataComponent dataComponent;

    /// Esta variavel determina se a velocidade é aplicada no objeto de forma direta
    public final boolean autoApplyMovement;

    private boolean disposed = false;

    public MovementComponent(
        MovableObjectII mob,
        float xMaxMoveSpeed,
        float yMaxMoveSpeed,
        float rMaxMoveSpeed,
        float xMaxSpeed,
        float yMaxSpeed,
        float rMaxSpeed,
        float xDeceleration,
        float yDeceleration,
        float rDeceleration,
        boolean canMoveX,
        boolean canMoveY,
        boolean canRotate,
        boolean canAccelerateX,
        boolean canAccelerateY,
        boolean canAccelerateR,
        boolean canDeAccelerateX,
        boolean canDeAccelerateY,
        boolean canDeAccelerateR,
        boolean autoApplyMovement,
        boolean gravityAffected
    ) {
        this.mob = mob;

        this.dataComponent = new MovementDataComponent(
            xMaxMoveSpeed,
            yMaxMoveSpeed,
            rMaxMoveSpeed,
            xMaxSpeed,
            yMaxSpeed,
            rMaxSpeed,
            xDeceleration,
            yDeceleration,
            rDeceleration,
            canMoveX,
            canMoveY,
            canRotate,
            canAccelerateX,
            canAccelerateY,
            canAccelerateR,
            canDeAccelerateX,
            canDeAccelerateY,
            canDeAccelerateR,
            gravityAffected
        );

        this.autoApplyMovement = autoApplyMovement;
    }

    @Override
    public void update(float delta) {

        dataComponent.updateAndConstraintAllAxis(delta);

        if (autoApplyMovement) {
            applyMovementToMob(delta);
        }
    }

    @Override
    public void postUpdate() {

    }

    @Override
    public void initObject() {

    }

    protected void applyMovementToMob(float delta) {
        mob.getTransform().pos.x += dataComponent
            .xAxis.velocity * delta
        ;

        mob.getTransform().pos.y += dataComponent.
            yAxis.velocity * delta;

        mob.getTransform().rotation.z = (
            mob.getTransform().rotation.z +
                dataComponent.
                    rAxis.velocity * delta
        );

    }

    @Override
    public void executeDispose() {
        dataComponent.dispose();
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    public void nullifyReferences() {
        this.mob = null;
    }

}
