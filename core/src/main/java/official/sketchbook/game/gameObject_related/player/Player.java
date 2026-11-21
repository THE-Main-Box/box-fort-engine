package official.sketchbook.game.gameObject_related.player;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import official.sketchbook.engine.animation_rendering_related.SpriteSheetDataHandler;
import official.sketchbook.engine.animation_rendering_related.TwoDObjectAnimationPlayer;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.MovableObjectII;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.PhysicalGameObjectII;
import official.sketchbook.engine.components.interfaces.update.StaticResourceDisposable;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.physics.MovableObjectPhysicsComponent;
import official.sketchbook.engine.components.physics.PhysicsComponent;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.obj_tree.animated_renderable_game_object.AnimatedRenderableRoomGameObject;
import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.game.components_related.interact.InteractTriggerComponent;
import official.sketchbook.game.components_related.interfaces.interaction.InteractionTriggerer;
import official.sketchbook.game.components_related.interfaces.liquid.PhysicalLiquidInteractableObjectII;
import official.sketchbook.game.components_related.interfaces.physics.JumpCapableObjectII;
import official.sketchbook.game.components_related.interfaces.physics.RoomGroundInteractableObject;
import official.sketchbook.game.components_related.interfaces.vehicle.SubmarinePassenger;
import official.sketchbook.game.components_related.movement.JumpComponent;
import official.sketchbook.game.components_related.physics.RayCastGroundDetectionComponent;
import official.sketchbook.game.components_related.physics.liquid.PhysicalLiquidInteractionComponent;
import official.sketchbook.game.components_related.player.PlayerAnimationControllerComponent;
import official.sketchbook.game.components_related.player.PlayerControllerComponent;
import official.sketchbook.game.components_related.vehicle.passenger.VehiclePassengerPhysicsComponent;
import official.sketchbook.game.util.constants.WorldConstants;
import official.sketchbook.game.util.enumerators.ObjectType;

import static official.sketchbook.DebugConfiguration.jump_from_water;
import static official.sketchbook.game.components_related.player.PlayerAnimationInitializerComponent.initAnimations;
import static official.sketchbook.game.util.path.GameAssetsPaths.EntitiesAssetsPaths.PLAYER_SHEET_PATH;

public class Player extends AnimatedRenderableRoomGameObject
    implements
    StaticResourceDisposable,
    MovableObjectII,
    PhysicalGameObjectII,
    RoomGroundInteractableObject,
    JumpCapableObjectII,
    PhysicalLiquidInteractableObjectII,
    SubmarinePassenger,
    InteractionTriggerer {

    private boolean inScreen = true;

    public static boolean sheetDisposed = false;
    public static Texture playerSheet;

    /// Controlador estatico do player
    private static PlayerControllerComponent controllerC;
    /// Componente de movimento
    private MovementComponent moveC;
    /// Componente de aplica��o de movimento ao corpo f�sico
    private MovableObjectPhysicsComponent physicsC;
    /// Componente de detec��o de colis�o com rayCast
    private RayCastGroundDetectionComponent groundDetection;
    /// Componente de pulo
    private JumpComponent jumpC;

    private PhysicalLiquidInteractionComponent liquidInteractionC;

    private InteractTriggerComponent triggerC;

    /// Corpo f�sico
    private Body body;

    public Player(
        PhysicalGameObjectDataManager worldDataManager,
        PlayableRoom ownerRoom,
        float x,
        float y,
        float z,
        float rotation,
        float width,
        float height,
        boolean mirrorX,
        boolean mirrorY
    ) {
        super(
            worldDataManager,
            ownerRoom,
            RoomObjectScope.GLOBAL,
            x,
            y,
            z,
            rotation,
            width,
            height,
            mirrorX,
            mirrorY
        );

        this.animationRenderC.isRenderDimensionEqualsToObject = false;

        initMovementComponent();
        initPhysicsComponent();

        this.initObject();
    }

    @Override
    public void initObject() {
        initControllerComponent();
        initAnimationControllerComponent();
        initJumpComponent();
        initRenderingComponent();
        initGroundDetectionComponent();
        initTriggerComponent();
    }

    private void initTriggerComponent() {
        this.triggerC = new InteractTriggerComponent(this);
        this.componentManager.add(triggerC, true, false);
    }

    private void initAnimationControllerComponent() {
        this.componentManager.add(new PlayerAnimationControllerComponent(this), true, false);
    }

    private void initJumpComponent() {
        jumpC = new JumpComponent(
            this,
            WorldConstants.PlayerConstants.JUMP_FORCE,
            WorldConstants.PlayerConstants.FALL_SPEED_AFTER_JUMP_CANCEL,
            WorldConstants.PlayerConstants.COYOTE_T,
            WorldConstants.PlayerConstants.JUMP_BUFF_T,
            0.2f,
            1f,
            1,
            true
        );

        this.componentManager.add(jumpC, true, true);
    }

    private void initGroundDetectionComponent() {
        this.groundDetection = new RayCastGroundDetectionComponent(
            this,
            RayCastPool.getInstance(),
            ObjectType.ENVIRONMENT,
            ObjectType.VEHICLE
        );
        this.componentManager.add(groundDetection, false, true);
    }

    private void initControllerComponent() {
        if (controllerC == null || controllerC.player == null) {
            controllerC = new PlayerControllerComponent(this);
        } else {
            controllerC.player.componentManager.remove(
                PlayerControllerComponent.class,
                true,
                false,
                false
            );

            controllerC.player = this;
        }

        this.componentManager.add(controllerC, true, false);
    }

    private void initMovementComponent() {
        this.moveC = new MovementComponent(
            this,
            WorldConstants.PlayerConstants.MAX_MOVE_SPEED_X,
            WorldConstants.PlayerConstants.MAX_MOVE_SPEED_Y,
            WorldConstants.PlayerConstants.MAX_MOVE_SPEED_R,
            WorldConstants.PlayerConstants.MAX_SPEED_X,
            WorldConstants.PlayerConstants.MAX_SPEED_Y,
            WorldConstants.PlayerConstants.MAX_SPEED_R,
            WorldConstants.PlayerConstants.X_DECELERATION,
            WorldConstants.PlayerConstants.Y_DECELERATION,
            WorldConstants.PlayerConstants.R_DECELERATION,
            true,
            true,
            false,
            true,
            true,
            true,
            true,
            true,
            false,
            false,
            true
        );

        this.componentManager.add(moveC, true, false);
    }

    private void initPhysicsComponent() {
        this.physicsC = new VehiclePassengerPhysicsComponent(
            this,
            WorldConstants.PlayerConstants.categoryBit,
            WorldConstants.PlayerConstants.maskBit,
            0,
            2f,
            0f
        );

        this.createBody();

        //TO-DO: Adicionar sistema de massa e de volume para que alterem os dados de flutuação,
        // e uma flag para escolher se devemos ou não permitir detectar esses dados automaticamente da body física

        //TO-DO: Adicionar uma flag e um sistema para lidar com flutuabilidade neutra,
        // ignorando totalmente o sistema de massa e flutuabildiade,
        // indo direto para aplicar uma flutuabilidade neutra de acordo com o liquido presente
        this.liquidInteractionC = new PhysicalLiquidInteractionComponent(this);

        this.liquidInteractionC.setForceNeutralFloatEffect(true);

        this.componentManager.add(liquidInteractionC, true, true);
        this.componentManager.add(physicsC, true, true);
    }

    private void initRenderingComponent() {
        if (playerSheet == null) {
            playerSheet = new Texture(PLAYER_SHEET_PATH);
        }

        TwoDObjectAnimationPlayer aniPlayer = new TwoDObjectAnimationPlayer();
        SpriteSheetDataHandler sheetHandler = new SpriteSheetDataHandler(
            transform.pos.x,
            transform.pos.y,
            8,
            0,
            5,
            4,
            1,
            1,
            transform.mirrorX,
            transform.mirrorY,
            true,
            true,
            playerSheet
        );

        initAnimations(aniPlayer);

        this.animationRenderC.addNewLayer(sheetHandler, aniPlayer, transform);
    }

    private void createBody() {
        body = BodyCreatorHelper.createCapsuleBody(
            this.getPhysicalManager().getPhysicsWorld(),
            new Vector2(
                this.transform.pos.x,
                this.transform.pos.y
            ),
            this.transform.rotation.z,
            this.transform.dimensions.x,
            this.transform.dimensions.y,
            BodyDef.BodyType.DynamicBody,
            physicsC.getDensity(),
            physicsC.getFrict(),
            physicsC.getRest(),
            physicsC.getCategoryBit(),
            physicsC.getMaskBit()
        );

        this.body.setLinearDamping(0);

        this.body.setUserData(new GameObjectTag(ObjectType.ENTITY, this));
    }

    @Override
    public void onObjectAndBodyPosSync() {
    }

    @Override
    protected void executeUpdate(float delta) {

    }

    @Override
    protected void executePostUpdate() {

    }

    @Override
    public void updateVisuals(float delta) {
        super.updateVisuals(delta);
    }

    @Override
    public void onLiquidExit() {
    }

    @Override
    public void onLiquidEnter() {
    }

    @Override
    public void inLiquidUpdate() {
    }

    public PlayerControllerComponent getControllerC() {
        return controllerC;
    }

    public MovementComponent getMoveC() {
        return moveC;
    }

    @Override
    public JumpComponent getJumpC() {
        return jumpC;
    }


    @Override
    public boolean canJump() {
        if (jumpC.isCoyoteJumpAvailable() || isOnGround()) return true;

//        return this.jumpC.isCoyoteJumpAvailable() || this.isOnGround();
        return jump_from_water
            && liquidInteractionC.isInLiquid()
            && liquidInteractionC.isCanInteract();

    }

    @Override
    public Body getBody() {
        return body;
    }

    @Override
    public PhysicsComponent getPhysicsC() {
        return physicsC;
    }

    @Override
    public PhysicalGameObjectDataManager getPhysicalManager() {
        return (PhysicalGameObjectDataManager) this.objectManager;
    }

    @Override
    public PhysicalLiquidInteractionComponent getLiquidInteractionC() {
        return liquidInteractionC;
    }

    @Override
    public VehiclePassengerPhysicsComponent getVehiclePassengerPhysicsC() {
        return (VehiclePassengerPhysicsComponent) physicsC;
    }

    @Override
    public InteractTriggerComponent getTriggerC() {
        return triggerC;
    }

    @Override
    public Vector2 getCoordinatesInMeters() {
        return this.body.getPosition();
    }

    @Override
    public boolean isOnGround() {
        return groundDetection.isOnGround();
    }

    public RayCastGroundDetectionComponent getGroundDetectionC() {
        return groundDetection;
    }

    @Override
    public boolean canRender() {
        return !this.isPendingRemoval();
    }

    @Override
    public boolean isInScreen() {
        return inScreen;
    }

    public void setInScreen(boolean inScreen) {
        this.inScreen = inScreen;
    }

    @Override
    public boolean isContributing() {
        return this.isOnGround();
    }

    @Override
    public void executeDispose() {
        super.executeDispose();

    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
        body = null;
        moveC = null;
        jumpC = null;
        groundDetection = null;
        triggerC = null;
    }

    public static void disposeStaticResources() {
        controllerC.dispose();
        controllerC = null;
        disposeSheet();
    }


    @Override
    protected void executeDisposeGraphics() {
    }

    private static void disposeSheet() {
        if (sheetDisposed) return;
        playerSheet.dispose();
        playerSheet = null;
        sheetDisposed = true;
    }

    // ============================================================
    // SISTEMA DE SAVE
    // ============================================================

    /**
     * Extrai o estado atual do Player como SaveData. volume N�O entra
     * de prop�sito ? j� � recalculado a partir da geometria do body em
     * toda instancia��o (calculateVolume(body) no construtor); salvar
     * um valor derivado da f�sica arrisca ficar dessincronizado do
     * body real se a geometria mudar entre vers�es do jogo.
     */
    public SaveData save() {
        return new SaveData()
            .put("x", transform.pos.x)
            .put("y", transform.pos.y)
            .put("z", transform.pos.z)
            .put("mirror_x", transform.mirrorX)
            .put("mirror_y", transform.mirrorY)
            .put("rotation", transform.rotation.z)
            .put("mass", liquidInteractionC.getMass())
            .put("volume", liquidInteractionC.getVolume())
            .put("can_interact", liquidInteractionC.isCanInteract());
    }


}
