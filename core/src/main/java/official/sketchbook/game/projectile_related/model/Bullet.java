package official.sketchbook.game.projectile_related.model;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.physics.MovableObjectPhysicsComponent;
import official.sketchbook.engine.components.projectile.ProjectileControllerComponent;
import official.sketchbook.engine.components.sys_utils.management.ComponentManager;
import official.sketchbook.engine.obj_tree.projectile_related.models.PhysicalProjectile;
import official.sketchbook.engine.util.enumerators.ObjectType;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.util.constants.WorldConstants;
import official.sketchbook.game.util.pools.ProjectilePool;

import static official.sketchbook.PhysicsConfiguration.PPM;
import static official.sketchbook.engine.util.enumerators.CollisionLayers.ENVIRONMENT;
import static official.sketchbook.engine.util.enumerators.CollisionLayers.PROJECTILES;

public class Bullet extends PhysicalProjectile {

    public Bullet(ProjectilePool<?> ownerPool, World world) {
        super(ownerPool, world);

        initComponents();
    }

    @Override
    protected void initComponents() {
        this.reset = true;
        /*Iniciamos o componente de movimento, ele lida com a movimentação do projétil,
         * então precisa existir antes do sistema de física*/
        initMovementComponent();
        /*Iniciamos o controller, ele que irá determinar algumas informações extremamente importantes,
         *então ele precisa ter prioridade na atualização*/
        initController();
        /*Iniciamos o pseudoComponente de transform, ele não é um compoentne de fato,
         *mas armazena dados de coordenadas e dimensão,
         *importante e precisa ser um dos primeiros a ser criado*/
        initTransformC();

        /*Iniciamos o componetne de física, ele que aplica tudo na body*/
        initPhysicsComponent();
    }

    @Override
    protected void initController() {
        this.controllerC = new ProjectileControllerComponent(this);

        componentManager.add(
            controllerC,
            true,
            true
        );
    }

    private void initMovementComponent() {
        this.moveC = new MovementComponent(
            this,
            WorldConstants.ProjectileConstants.PROJECTILE_MAX_MOVE_SPEED_X,
            WorldConstants.ProjectileConstants.PROJECTILE_MAX_MOVE_SPEED_Y,
            WorldConstants.ProjectileConstants.PROJECTILE_MAX_MOVE_SPEED_R,
            WorldConstants.ProjectileConstants.PROJECTILE_MAX_SPEED_X,
            WorldConstants.ProjectileConstants.PROJECTILE_MAX_SPEED_Y,
            WorldConstants.ProjectileConstants.PROJECTILE_MAX_SPEED_R,
            WorldConstants.ProjectileConstants.PROJECTILE_DECELERATION_X,
            WorldConstants.ProjectileConstants.PROJECTILE_DECELERATION_Y,
            WorldConstants.ProjectileConstants.PROJECTILE_DECELERATION_R,
            true,
            true,
            true,
            true,
            true,
            true,
            false,
            false,
            false,
            false,
            true
        );

        componentManager.add(
            moveC,
            true,
            false
        );
    }

    private void initTransformC() {
        this.transform = new Transform();
        this.transform.dimensions.x = 5;
        this.transform.dimensions.y = 5;
    }

    @Override
    protected void initPhysicsComponent() {
        this.physicsC = new MovableObjectPhysicsComponent(
            this,
            PROJECTILES.bit(),
            ENVIRONMENT.bit(),
            0.5f,
            1f,
            1f
        );

//        physicsC.autoApplyMovement = false;

        componentManager.add(
            physicsC,
            true,
            true
        );
    }

    /// Criamos a body do projétil
    private void createBody() {
        if (body != null) return;

        this.body = BodyCreatorHelper.createCircle(
            this.world,
            new Vector2(
                this.transform.pos.x,
                this.transform.pos.y
            ),
            this.transform.dimensions.x,
            BodyDef.BodyType.DynamicBody,
            physicsC.getDensity(),
            physicsC.getFrict(),
            physicsC.getRest(),
            physicsC.getCategoryBit(),
            physicsC.getMaskBit()
        );

        body.setActive(false);
        body.setBullet(true);
        body.setUserData(
            new GameObjectTag(ObjectType.PROJECTILE, this)
        );
    }

    @Override
    protected void executeProjectileActivation(float x, float y, float rotation) {
        super.executeProjectileActivation(x, y, rotation);

        this.createBody();

        this.body.setTransform(
            (
                (x + transform.dimensions.x / 2) / PPM
            ),
            (
                (y + transform.dimensions.y / 2) / PPM
            ),
            rotation
        );

        this.body.setActive(true);
    }

    @Override
    protected void executeUpdate(float delta) {
    }

    @Override
    protected void executePostUpdate() {
    }

    @Override
    public void onCollisionDetection() {
//        System.out.println("entrando em colisao");

//        if(controllerC.lastCollisionStartBuffer.lastDirection.isXAxis()){
//            moveC.reverseX();
//            moveC.reverseR();
//        }
//
//        if(controllerC.lastCollisionStartBuffer.lastDirection.isYAxis()){
//            moveC.reverseY();
//        }
    }

    @Override
    public void onEndCollisionDetection() {
//        System.out.println("saindo de colisao");
    }


    public void onObjectAndBodyPosSync() {

    }

    @Override
    public Transform getTransform() {
        return transform;
    }

    @Override
    protected void executeProjectileDestruction() {

    }

    @Override
    protected void executeReset() {
        this.body.setActive(false);
    }

    @Override
    protected void disposeGeneralData() {

    }

    @Override
    protected void disposeCriticalData() {

    }

    @Override
    public void initObject() {

    }


    @Override
    public void executeDispose() {

    }
}
