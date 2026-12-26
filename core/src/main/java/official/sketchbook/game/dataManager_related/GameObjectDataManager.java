package official.sketchbook.game.dataManager_related;

import official.sketchbook.game.damage.CollisionDamage;
import official.sketchbook.game.damage.DamageBuffer;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.JsonReader;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.engine.camera_related.OrthographicCameraManager;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.util.contact_listener.ContactUtils;
import official.sketchbook.engine.util.contact_listener.listeners.*;
import official.sketchbook.engine.util.pools.GlobalProjectilePool;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.engine.world_gen.util.PlayableRoomManager;
import official.sketchbook.engine.world_gen.util.RoomRetentionPool;
import official.sketchbook.game.gameObject_related.player.Player;

import official.sketchbook.game.util.contact_listeners.LiquidContactListener;
import official.sketchbook.game.util.contact_listeners.MovableObjectContactListener;
import official.sketchbook.game.util.contact_listeners.ProjectileContactListener;
import official.sketchbook.game.util.contact_listeners.VehicleContactListener;

import static official.sketchbook.game.projectile_related.factories.ProjectilePoolFactory.applyFactories;
import static official.sketchbook.game.util.constants.WorldConstants.DEFAULT_ROOM_CLEANUP_TIME;

public class GameObjectDataManager extends PhysicalGameObjectDataManager {

    /// Buffers para camera
    private float
        cachedCamX,
        cachedCamY,
        cachedCamWidth,
        cachedCamHeight;

    private GlobalProjectilePool globalProjectilePool;

    /// Gerenciador de salas do mundo
    private PlayableRoom currentRoom;
    private PlayableRoomManager roomManager;
    private RoomRetentionPool roomRetentionPool;

    private boolean trackingPlayer = true;
    private final RoomTiles tiles = new RoomTiles();
    public void setTilePalette(official.sketchbook.game.world_gen.serialization.world.RoomState state) {
        tiles.configure(state);
    }

    private NodeDrawing terrain;

    @Override protected void drawRenderableObjects(SpriteBatch batch) {
        tiles.draw(batch, (official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom) currentRoom);
        if (terrain!=null) terrain.drawImages(batch,currentRoom.getRoomXPos(),currentRoom.getRoomYPos(),0,1);
        super.drawRenderableObjects(batch);
    }

    private void loadTerrain(int id) {
        if (terrain!=null) terrain.dispose();
        terrain=null;
        var file=Gdx.files.external(SerializationPaths.ROOT+SerializationPaths.Blueprints.BP_ROOT
            +SerializationPaths.Blueprints.TERRAIN+id+".json");
        if (!file.exists()) return;
        try {
            var data=new JsonReader().parse(file);
            if (!"terrain".equals(data.getString("__type")) || data.getInt("room_id")!=id) return;
            var layer=new NodeDrawing();
            layer.build(data.get("nodes").get(0));
            terrain=layer;
        } catch (RuntimeException error) {
            Gdx.app.error("Terrain",file.path(),error);
        }
    }

    /// Câmera do jogo (referência, não é owned)
    private OrthographicCameraManager gameCamera;

    /// Referência ao jogador principal (pode expandir para múltiplos)
    public Player mainPlayer;

    public final DamageBuffer damage = new DamageBuffer();
    public final CollisionDamage impacts = new CollisionDamage(damage,new CollisionDamage.Settings(6f,4f));

    public GameObjectDataManager(
        World physicsWorld,
        int velIterations,
        int posIterations
    ) {
        super(physicsWorld, velIterations, posIterations);
        if (contactListeners!=null) {
            contactListeners.observeSolver(impacts);
            contactListeners.observeSolver(new MovableObjectContactListener());
        }
    }

    private void initPools() {
        globalProjectilePool = new GlobalProjectilePool();
        RayCastPool.getInstance(physicsWorld);
        applyFactories(globalProjectilePool, renderTree, physicsWorld);
    }

    @Override
    protected void setupSystems() {
        super.setupSystems();

        initPools();

        //Inicializa o manager de salas
        roomManager = new PlayableRoomManager();
        roomRetentionPool = new RoomRetentionPool(DEFAULT_ROOM_CLEANUP_TIME);
    }

    @Override
    protected void setupContactListeners() {
        ContactUtils.handleContactListener(
            this.contactListeners,
            false,
            ContactUtils.keys.VEHICLE_LISTENER,
            new VehicleContactListener()
        );

        ContactUtils.handleContactListener(
            this.contactListeners,
            false,
            ContactUtils.keys.SELF_LISTENER,
            new SelfListenedPhysicalObjectContactListener()
        );

        ContactUtils.handleContactListener(
            this.contactListeners,
            false,
            ContactUtils.keys.PROJECTILE_LISTENER,
            new ProjectileContactListener()
        );

        ContactUtils.handleContactListener(
            this.contactListeners,
            false,
            ContactUtils.keys.LIQUID_LISTENER,
            new LiquidContactListener()
        );
    }

    protected void updateCameraTracking() {
        //Se não temos câmera ou jogador, não fazemos nada
        if (!trackingPlayer || gameCamera == null || mainPlayer == null || mainPlayer.getTransform() == null) return;

        //Rastreia a câmera para a posição do jogador
        gameCamera.trackObjectByOffset(
            mainPlayer.getTransform().pos.x + mainPlayer.getTransform().dimensions.x /2,
            mainPlayer.getTransform().pos.y + mainPlayer.getTransform().dimensions.y /2
        );
    }

    /// Override do update para adicionar lógica de câmera
    @Override
    public void update(float delta) {
        //Atualiza o buffer antes de entrar na pipeline de update
        if (gameCamera != null) updateCameraBoundsCache();

        //Chama o update padrão
        super.update(delta);
        impacts.finishStep();
        damage.update(delta);

        roomRetentionPool.update(delta);

        //Depois de tudo atualizado, move a camera
        updateCameraTracking();
    }

    @Override
    protected void updateGameObjects(float delta) {
        super.updateGameObjects(delta);
        globalProjectilePool.update(delta);
        globalProjectilePool.updatePoolProjectiles(delta);
    }

    @Override
    protected void postUpdateGameObjects() {
        super.postUpdateGameObjects();
        globalProjectilePool.postUpdateProjectiles();
    }


    @Override
    protected void updateRenderableObjectVisuals(float delta) {

        renderTree.forEachObject(
            obj -> obj.updateVisuals(delta),
            cachedCamX,
            cachedCamY,
            cachedCamWidth,
            cachedCamHeight
        );

    }

    /**
     * Atualiza cache de bounds da câmera.
     */
    private void updateCameraBoundsCache() {
        cachedCamX = gameCamera.getCamera().position.x;
        cachedCamY = gameCamera.getCamera().position.y;
        cachedCamWidth = gameCamera.getCamera().viewportWidth * gameCamera.getCamera().zoom;
        cachedCamHeight = gameCamera.getCamera().viewportHeight * gameCamera.getCamera().zoom;
    }



    @Override
    protected void onManagerDestruction() {
        System.out.println("destruindo manager");
    }

    @Override
    protected void disposeGeneralData() {
        if (terrain!=null) terrain.dispose();
        damage.clear();
        tiles.dispose();
        super.disposeGeneralData();

        roomRetentionPool.disposeAllRetained();
        if (currentRoom != null) currentRoom.dispose();

        if (globalProjectilePool != null) globalProjectilePool.dispose();

    }

    @Override
    protected void disposeCriticalData() {
        RayCastPool.getInstance(physicsWorld).dispose();
        super.disposeCriticalData();

    }

    boolean controlsPlayer() { return trackingPlayer; }

    public void setTrackingPlayer(boolean trackingPlayer) {
        this.trackingPlayer = trackingPlayer;
        if (mainPlayer != null) mainPlayer.getControllerC().setInputEnabled(trackingPlayer);
    }

    public PlayableRoom getCurrentRoom() {
        return currentRoom;
    }

    public void setCurrentRoom(PlayableRoom newRoom) {
        setCurrentRoom(newRoom, newRoom == null ? 0 : newRoom.getRoomId());
    }

    public void setCurrentRoom(PlayableRoom newRoom, int terrainId) {
        if (newRoom == null || newRoom == currentRoom) return;

        //Atualizamos as referencias
        PlayableRoom oldRoom = this.currentRoom;

        //Se a sala nova estava retida (jogador voltou antes do timer expirar),
        //resgatamos a mesma inst?ncia em vez de tratar como sala nova
        PlayableRoom reclaimedRoom = roomRetentionPool.reclaim(newRoom.getRoomId());
        if (reclaimedRoom != null) {
            newRoom = reclaimedRoom;
        }

        this.currentRoom = newRoom;
        loadTerrain(terrainId);

        //passamos todos os objetos ainda ativos que s�o de sala para uma valida��o,
        // assim decidindo e agindo,
        // se eles v�o para a pr�xima sala ou se ser�o marcados para serem destru�dos
        roomManager.transitionRoomObjects(
            updatableObjectList,
            oldRoom,
            newRoom
        );

        /*
         * A sala antiga N?O sofre dispose nem cleanUpRoom imediato ? ela entra
         * em reten??o com um timer. Se o jogador voltar antes do timer expirar,
         * ela ? resgatada intacta acima. Se expirar sem retorno, o
         * RoomRetentionPool chama dispose() de verdade nela sozinho.
         */
        if (oldRoom != null) {
            roomRetentionPool.retain(oldRoom);
        }

        if (gameCamera != null) {
            gameCamera.updateRoomLimits(
                currentRoom.roomWidthPx,
                currentRoom.roomHeightPx
            );
        }
    }

    public PlayableRoomManager getRoomManager() {
        return roomManager;
    }

    /// Define a câmera do jogo (chamado por PlayScreen após criar o manager)
    public void setGameCamera(OrthographicCameraManager camera) {
        this.gameCamera = camera;
    }

    public RoomRetentionPool getRoomRetentionPool() {
        return roomRetentionPool;
    }

    public GlobalProjectilePool getGlobalProjectilePool() {
        return globalProjectilePool;
    }
}
