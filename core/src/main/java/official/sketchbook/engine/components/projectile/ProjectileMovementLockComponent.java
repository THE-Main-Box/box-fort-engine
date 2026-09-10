package official.sketchbook.engine.components.projectile;


import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.util.enumerators.Direction;

public class ProjectileMovementLockComponent implements Component {

    /// Flags de configuração
    public boolean
        autoApplyLock,
        stickToAnyCollision,    //Se deve parar de se mover ao colidir de qualquer direção
        stickToUpCollision,     //Se deve parar de se mover ao colidir pra cima
        stickToDownCollision,   //Se deve parar de se mover ao colidir pra baixo
        stickToLeftCollision,   //Se deve parar de se mover ao colidir pra esquerda
        stickToRightCollision;  //Se deve parar de se mover ao colidir pra direita

    /// Flag de estado original
    private final boolean
        gravityAffected,
        canMoveX,
        canMoveY,
        canRotate;

    /// Flag auxiliar
    private boolean stuck;

    private MovementComponent moveC;
    private ProjectileControllerComponent controllerC;

    private boolean disposed = false;

    public ProjectileMovementLockComponent(
        ProjectileControllerComponent controllerC,
        MovementComponent moveC
    ) {
        this.controllerC = controllerC;
        this.moveC = moveC;

        this.gravityAffected = moveC.dataComponent.gravityAffected;

        this.canMoveX = moveC.
            dataComponent.xAxis.canMove;

        this.canMoveY = moveC.
            dataComponent.yAxis.canMove;

        this.canRotate = moveC.
            dataComponent.rAxis.canMove;

        this.autoApplyLock = true;
    }

    @Override
    public void update(float delta) {
        if (!autoApplyLock) return;
        updateConstraints();
    }

    @Override
    public void postUpdate() {

    }

    @Override
    public void initObject() {

    }

    public void updateConstraints() {
        unlockMovement();

        if (controllerC.isColliding()) {
            constraintMovement();
        }

    }

    private void constraintMovement() {
        Direction colDir = controllerC.lastCollisionStartBuffer.lastDirection;

        if (shouldLockMovement(colDir)) {
            lockMovement();
        }

    }

    /// Usa a pipeline de movimento para impedir a movimentação do projétil
    public void lockMovement() {
        //Se já estivermos presos não adianta chamar novamente
        if (stuck) return;

        moveC.dataComponent.
            xAxis.canMove = false;

        moveC.dataComponent.
            yAxis.canMove = false;

        moveC.dataComponent.
            rAxis.canMove = false;

        moveC.dataComponent.gravityAffected = false;  //Impede que a gravidade afete o projétil

        //Reseta todas as velocidades para que não haja movimento residual
        moveC.dataComponent.
            xAxis.resetMovement();

        moveC.dataComponent.
            yAxis.resetMovement();

        moveC.dataComponent.
            rAxis.resetMovement();

        //Marca que estamos travados sem poder nos mover
        stuck = true;
    }

    /// Usa a pipeline de movimento para permitir novamente que o projétil se mova
    public void unlockMovement() {
        //Se já estivermos livres não adianta chamar novamente
        if (!stuck) return;

        //Passa as configurações originais de movimentação
        moveC.dataComponent.
            xAxis.canMove = canMoveX;

        moveC.dataComponent.
            yAxis.canMove = canMoveY;

        moveC.dataComponent.
            rAxis.canMove = canRotate;

        moveC.dataComponent.
            gravityAffected = gravityAffected;

        //Marca que não estamos mais travados e que podemos nos mover
        stuck = false;
    }

    @Override
    public void executeDispose() {

    }

    public void nullifyReferences() {
        moveC = null;
        controllerC = null;
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    /// Verifica se devemos ou não travar os eixos do projétil com base nos valores passados
    public boolean shouldLockMovement(Direction colDir) {
        return stickToAnyCollision
            ||  //Se tivermos batido pra cima e tivermos uma constraint
            colDir.isUp() && stickToUpCollision
            ||  //Se tivermos batido pra baixo e tivermos uma constraint
            colDir.isDown() && stickToDownCollision
            ||  //Se tivermos batido a esquerda e tivermos uma constraint
            colDir.isLeft() && stickToLeftCollision
            ||//Se tivermos batido a direita e tivermos uma constraint
            colDir.isRight() && stickToRightCollision;
    }
}
