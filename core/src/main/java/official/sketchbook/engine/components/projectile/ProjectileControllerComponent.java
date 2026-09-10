package official.sketchbook.engine.components.projectile;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.sys_utils.management.ComponentManager;
import official.sketchbook.engine.obj_tree.projectile_related.models.BaseProjectile;
import official.sketchbook.engine.obj_tree.projectile_related.util.CollisionDataBuffer;
import official.sketchbook.engine.util.enumerators.Direction;
import official.sketchbook.engine.util.helper.object.GameObjectTag;

public class ProjectileControllerComponent implements Component {
    private BaseProjectile projectile;

    /// Flags de configuração de projétil
    public boolean
        moveOnStart,            //Se devemos aplicar a movimentação no projétil ao ativar ele
        continuousDetection;    //Se a detecção de colisão é contínua

    /// Flags de estado auxiliares
    private boolean colliding;

    public CollisionDataBuffer
        lastCollisionEndBuffer,       //Buffer da última saída de colisão
        lastCollisionStartBuffer;     //Buffer da última entrada de colisão

    private boolean disposed = false;
    private boolean reset = false;

    private MovementComponent moveC;

    private ComponentManager componentManager;
    private ProjectileMovementLockComponent lockC;

    /// Valores velocidade a ser aplicada no lançamento
    public float
        launchSpeedX,       //Valor de movimento no eixo X em pixels
        launchSpeedY,       //Valor de movimento no eixo Y em pixels
        launchSpeedR;       //Valor de rotação em radianos por segundo

    public ProjectileControllerComponent(BaseProjectile projectile) {
        this.projectile = projectile;

        this.lastCollisionStartBuffer = new CollisionDataBuffer();
        this.lastCollisionEndBuffer = new CollisionDataBuffer();

        this.moveC = projectile.getMoveC();

        this.componentManager = new ComponentManager();
        this.lockC = new ProjectileMovementLockComponent(
            this,
            projectile.getMoveC()
        );

        componentManager.add(
            lockC,
            true,
            false
        );

    }

    @Override
    public void update(float delta) {
        componentManager.update(delta);
    }


    @Override
    public void postUpdate() {
        componentManager.postUpdate();

        moveC.dataComponent.xAxis.cleanAcceleration();
        moveC.dataComponent.yAxis.cleanAcceleration();
        moveC.dataComponent.rAxis.cleanAcceleration();
    }

    @Override
    public void initObject() {

    }

    /// Insere a velocidade de disparo na pipeline de aceleração
    public void launch() {
        moveC.dataComponent.xAxis.setMovement(launchSpeedX);
        moveC.dataComponent.yAxis.setMovement(launchSpeedY);
        moveC.dataComponent.rAxis.setMovement(launchSpeedR);
    }

    /// Ativa o controlador
    public void start() {
        //Caso queiramos começar a nos mover logo após ativar o projétil
        if (moveOnStart) {
            //Mandamos para a pipeline de lançamento do projétil
            projectile.launch();
        }

        this.reset = false;
    }

    public void reset() {
        if (reset) return;

        lastCollisionStartBuffer.reset();
        lastCollisionEndBuffer.reset();

        this.colliding = false;

        this.reset = true;
    }

    public void markStartOfCollision(
        GameObjectTag targetTag,
        Direction collDir,
        Vector2 selfPos,
        Vector2 targetPos,
        Vector2 collisionNormal
    ) {
        this.lastCollisionStartBuffer.buff(
            targetTag,
            collDir,
            selfPos,
            targetPos,
            collisionNormal
        );

        this.lastCollisionEndBuffer.reset();

        this.colliding = true;

        this.projectile.onCollisionDetection();
    }

    public void markEndOfCollision(
        GameObjectTag targetTag,
        Direction collDir,
        Vector2 selfPos,
        Vector2 targetPos,
        Vector2 collisionNormal
    ) {
        this.lastCollisionEndBuffer.buff(
            targetTag,
            collDir,
            selfPos,
            targetPos,
            collisionNormal
        );

        this.lastCollisionStartBuffer.reset();

        this.colliding = false;

        this.projectile.onEndCollisionDetection();
    }

    @Override
    public void dispose() {
        if (!reset || disposed) return;
        executeDispose();
        nullifyReferences();
        disposed = true;
    }

    @Override
    public void executeDispose() {
        componentManager.dispose();
    }

    public void nullifyReferences() {
        projectile = null;
        moveC = null;
        componentManager = null;
        lockC = null;

        lastCollisionStartBuffer = null;
        lastCollisionEndBuffer = null;
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    public boolean isColliding() {
        return colliding;
    }

    public boolean isContinuousDetection() {
        return continuousDetection;
    }

    public ProjectileMovementLockComponent getLockC() {
        return lockC;
    }
}
