package official.sketchbook.game.gameObject_related.player;

import official.sketchbook.game.components_related.inventory.InventoryComponent;
import official.sketchbook.game.components_related.player.BreathingComponent;
import official.sketchbook.game.components_related.interfaces.inventory.InventoryHolder;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.game.damage.DamageReceiver;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import official.sketchbook.game.items.GrapplingHook;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import official.sketchbook.engine.animation_rendering_related.SpriteSheetDataHandler;
import official.sketchbook.engine.animation_rendering_related.TwoDObjectAnimationPlayer;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.RoomTraveler;
import official.sketchbook.engine.components.interfaces.update.StaticResourceDisposable;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.physics.MovableObjectPhysicsComponent;
import official.sketchbook.engine.components.physics.PhysicsComponent;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.obj_tree.animated_renderable_game_object.AnimatedRenderableRoomGameObject;
import official.sketchbook.game.components_related.physics.StepUpComponent;
import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.game.components_related.interact.InteractTriggerComponent;
import official.sketchbook.game.components_related.interfaces.interaction.InteractionTriggerer;
import official.sketchbook.game.components_related.interfaces.liquid.MovableLiquidObjectII;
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

import static official.sketchbook.game.components_related.player.PlayerAnimationInitializerComponent.initAnimations;
import static official.sketchbook.game.util.path.GameAssetsPaths.EntitiesAssetsPaths.PLAYER_SHEET_PATH;

public class Player extends AnimatedRenderableRoomGameObject
    implements
    DamageReceiver,
    StepUpComponent.User,
    InventoryHolder,
    StaticResourceDisposable,
    RoomTraveler,
    RoomGroundInteractableObject,
    JumpCapableObjectII,
    MovableLiquidObjectII,
    SubmarinePassenger,
    InteractionTriggerer {
    public static final RoomObjectScope SCOPE = RoomObjectScope.GLOBAL;


    private boolean inScreen = true;

    public static boolean sheetDisposed = false;
    public static Texture playerSheet;

    private final SurvivalMetricsComponent survival = new SurvivalMetricsComponent();

    @Override
    public SurvivalMetricsComponent getSurvivalMetricsC() { return survival; }

    private final InventoryComponent inventory = new InventoryComponent(survival, this::getBody, () -> getTransform().mirrorX);
    private final BreathingComponent breathing = new BreathingComponent(survival,
        () -> getLiquidInteractionC().getCachedSubmersionFraction());

    public BreathingComponent getBreathingC() { return breathing; }

    @Override
    public InventoryComponent getInventoryC() { return inventory; }

    private final StepUpComponent stepUp = new StepUpComponent(this::getBody);
    @Override public StepUpComponent getStepUpC() { return stepUp; }

    private PlayerControllerComponent controllerC;
    /// Componente de movimento
    private MovementComponent moveC;
    /// Componente de aplicação de movimento ao corpo físico
    private MovableObjectPhysicsComponent physicsC;
    /// Componente de detecção de colisão com rayCast
    private RayCastGroundDetectionComponent groundDetection;
    /// Componente de pulo
    private JumpComponent jumpC;

    private PhysicalLiquidInteractionComponent liquidInteractionC;

    private InteractTriggerComponent triggerC;

    /// Corpo físico
    private Body body;

    public final float spriteDropPx;
    public final float blueprintScale;
    public String blueprintName;
    private boolean forcedNeutralMass = false;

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
        boolean mirrorY, RoomObjectScope scope
    ) {
        this(worldDataManager, ownerRoom, x, y, z, rotation, width, height, mirrorX, mirrorY, scope,
            WorldConstants.PlayerConstants.SPRITE_DROP_PX);
    }

    public Player(PhysicalGameObjectDataManager worldDataManager, PlayableRoom ownerRoom,
                  float x, float y, float z, float rotation, float width, float height,
                  boolean mirrorX, boolean mirrorY, RoomObjectScope scope, float spriteDropPx) {
        this(worldDataManager, ownerRoom, x, y, z, rotation, width, height, mirrorX, mirrorY, scope,
            spriteDropPx, 1f);
    }

    public Player(PhysicalGameObjectDataManager worldDataManager, PlayableRoom ownerRoom,
                  float x, float y, float z, float rotation, float width, float height,
                  boolean mirrorX, boolean mirrorY, RoomObjectScope scope, float spriteDropPx, float scale) {
        super(
            worldDataManager,
            ownerRoom,
            scope,
            x,
            y,
            z,
            rotation,
            width,
            height,
            mirrorX,
            mirrorY
        );

        this.blueprintScale = scale;
        this.spriteDropPx = spriteDropPx;
        this.animationRenderC.isRenderDimensionEqualsToObject = false;

        initMovementComponent();
        initPhysicsComponent();

        this.initObject();
    }

    @Override
    public void initObject() {
        componentManager.add(survival, true, false);
        componentManager.add(breathing, true, false);
        initControllerComponent();
        componentManager.add(inventory, true, false);
        initAnimationControllerComponent();
        initJumpComponent();
        initRenderingComponent();
        initGroundDetectionComponent();
        initTriggerComponent();
        componentManager.add(stepUp, true, true);
    }

    /** Corpo do veículo em que o player está, ou null fora dele. */
    private Body getReferenceBody() {
        return null; // TODO: ligar ao VehiclePassengerPhysicsComponent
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
            RayCastPool.getInstance(getPhysicalManager().getPhysicsWorld()),
            ObjectType.ENVIRONMENT,
            ObjectType.VEHICLE
        );
        this.componentManager.add(groundDetection, false, true);
    }

    private void initControllerComponent() {
        controllerC = new PlayerControllerComponent(this);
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

        this.body.setFixedRotation(true);
        this.liquidInteractionC = new PhysicalLiquidInteractionComponent(this);
        this.liquidInteractionC.setPayloadSource(inventory::carriedMass);

        this.liquidInteractionC.setForceNeutralFloatEffect(forcedNeutralMass);

        this.componentManager.add(liquidInteractionC, true, true);
        this.componentManager.add(physicsC, true, true);
    }

    private void initRenderingComponent() {
        if (playerSheet == null) {
            playerSheet = new Texture(PLAYER_SHEET_PATH);
            sheetDisposed = false;
        }

        TwoDObjectAnimationPlayer aniPlayer = new TwoDObjectAnimationPlayer();
        // Anchor the frame at the bottom center of the collider without resizing the artwork.
        float frameWidth = (playerSheet.getWidth() / 5) * blueprintScale;
        SpriteSheetDataHandler sheetHandler = new SpriteSheetDataHandler(
            transform.pos.x,
            transform.pos.y,
            (frameWidth - transform.dimensions.x) / 2f,
            spriteDropPx,
            5,
            4,
            blueprintScale,
            blueprintScale,
            transform.mirrorX,
            transform.mirrorY,
            false, // Offsets already in world pixels.
            true,
            playerSheet
        );

        initAnimations(aniPlayer);

        this.animationRenderC.addNewLayer(sheetHandler, aniPlayer, transform);
    }

    @Override
    public void transferTo(PhysicalGameObjectDataManager destination, PlayableRoom room, float x, float y, float z) {
        if (roomScope != RoomObjectScope.GLOBAL || body.getWorld().isLocked()
            || destination.getPhysicsWorld().isLocked() || objectManager == destination)
            throw new IllegalStateException("Invalid room transfer");

        if (inventory.current() instanceof GrapplingHook hook) hook.detach();
        var velocity = body.getLinearVelocity().cpy();
        var oldBody = body;
        oldBody.getWorld().destroyBody(oldBody);
        triggerC.leaveRoom();
        controllerC.leaveRoom();
        ((VehiclePassengerPhysicsComponent) physicsC).leaveRoom();
        liquidInteractionC.leaveRoom();
        groundDetection.bindWorld(RayCastPool.getInstance(destination.getPhysicsWorld()));
        objectManager.transferTo(this, destination);
        objectManager = destination;
        onRoomSwitch(room);
        var position = getTransform().pos;
        position.x = x;
        position.y = y;
        position.z = z;
        createBody();
        body.setFixedRotation(true);
        body.setLinearVelocity(velocity);
        physicsC.postUpdate();
    }

    private void createBody() {
        body = BodyCreatorHelper.createBox(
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
    public float getBaseAcceleration() {
        return WorldConstants.PlayerConstants.MOVE_ACCELERATION;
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
        return liquidInteractionC.isInLiquid() || jumpC.isCoyoteJumpAvailable() || isOnGround() ;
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

    public boolean isForcedNeutralMass() {
        return forcedNeutralMass;
    }

    public void setForcedNeutralMass(boolean forcedNeutralMass) {
        this.forcedNeutralMass = forcedNeutralMass;
        this.liquidInteractionC.setForceNeutralFloatEffect(forcedNeutralMass);
    }

    public boolean isHooked() {
        return getInventoryC().current() instanceof GrapplingHook hook && hook.active();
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
        disposeSheet();
    }


    @Override
    protected void executeDisposeGraphics() {
    }

    private static void disposeSheet() {
        if (sheetDisposed || playerSheet == null) return;
        playerSheet.dispose();
        playerSheet = null;
        sheetDisposed = true;
    }

    // ============================================================
    // SISTEMA DE SAVE
    // ============================================================

    public SaveData save() {
        return SaveMapper.write(captureState());
    }

    public PlayerState captureState() {
        return PlayerState.capture(this);
    }
}
