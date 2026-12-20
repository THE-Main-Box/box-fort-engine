package official.sketchbook.game.screen_related.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.Main;
import official.sketchbook.engine.camera_related.OrthographicCameraManager;
import official.sketchbook.engine.obj_tree.projectile_related.util.Emitter;
import official.sketchbook.engine.screen_related.BaseScreen;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.game.dataManager_related.GameObjectDataManager;
import official.sketchbook.game.projectile_related.model.Bullet;
import official.sketchbook.game.screen_related.objectManagementSystem.GameRenderSystem;
import official.sketchbook.game.screen_related.objectManagementSystem.GameUpdateSystem;
import official.sketchbook.game.screen_related.utils.MenuPanel;

import static official.sketchbook.DebugConfiguration.*;
import static official.sketchbook.GameConfiguration.*;
import static official.sketchbook.Main.GameState.*;
import static official.sketchbook.PhysicsConfiguration.*;

public final class PlayScreen extends BaseScreen {

    private OrthographicCameraManager uiCameraManager;
    private OrthographicCameraManager gameCameraManager;
    private BitmapFont font;
    private MenuPanel pauseMenu;
    private boolean pauseVisible;

    private GameObjectDataManager worldManager;

    private Emitter testEmitter;

    public PlayScreen(Main app) {
        super(app);
    }

    @Override
    protected void initSystems() {
        super.initSystems();

        //Cria as câmeras
        this.uiCameraManager = OrthographicCameraManager.createUiCamera();

        this.gameCameraManager = new OrthographicCameraManager(
            TOTAL_WIDTH_PX,
            TOTAL_HEIGHT_PX
        );

        //Cria o manager do mundo
        this.worldManager = new GameObjectDataManager(
            new World(
                new Vector2(
                    0,
                    -15f
                ),
                true
            ),
            VELOCITY_ITERATIONS,
            POSITION_ITERATIONS
        );

        this.font = new BitmapFont();
        this.font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        pauseMenu = new MenuPanel(app);
        pauseMenu.addButton("Resume", () -> app.setCurrentScreenByGameState(PLAYING));
        pauseMenu.addButton("Reset", app::resetGame);
        pauseMenu.addButton(app.sessionOrigin() == EDITOR ? "Return to Editor" : "Return to Menu",
            () -> app.setCurrentScreenByGameState(app.sessionOrigin()));

        //AGORA passa a câmera ao manager (que já tem seus limites configurados)
        worldManager.setGameCamera(gameCameraManager);

        gameCameraManager.updateRoomLimits(
            worldManager.getCurrentRoom().roomWidthPx,
            worldManager.getCurrentRoom().roomHeightPx
        );

        updateZoom(0.8f);
        gameCameraManager.setZoom(ZOOM);

        //Cria os sistemas de render e update
        this.renderSystem = new GameRenderSystem(
            this,
            worldManager,
            this.app.gameBatch,
            this.gameCameraManager.getCamera(),
            this.app.uiBatch,
            this.uiCameraManager.getCamera()
        );

        this.updateSystem = new GameUpdateSystem(
            worldManager,
            this
        );

        testEmitter = new Emitter(worldManager.getGlobalProjectilePool());
        testEmitter.configure(Bullet.class);
    }

    @Override
    public void updateScreen(float delta) {
        super.updateScreen(delta);

        if (change_of_zoom_allowed) {
            if (Gdx.input.isKeyPressed(
                Input.Keys.U
            )) {
                updateZoom(ZOOM - 0.1f);
                this.gameCameraManager.setZoom(ZOOM);
            }
            if (Gdx.input.isKeyPressed(
                Input.Keys.J
            )) {
                updateZoom(ZOOM + 0.1f);
                this.gameCameraManager.setZoom(ZOOM);
            }
        }

    }

    @Override
    public void render(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            app.setCurrentScreenByGameState(currentState == PAUSED ? PLAYING : PAUSED);
        }
        if (currentState == PAUSED) {
            if (!pauseVisible) {
                pauseVisible = true;
                pauseMenu.show();
            }
            pauseMenu.navigate();
            if (app.getScreen() != this) return;
            if (currentState == PAUSED) {
                pauseMenu.render(delta);
                return;
            }
        }
        if (pauseVisible) {
            pauseVisible = false;
            pauseMenu.hide();
            gameCameraManager.getViewport().apply();
        }
        super.render(delta);
    }

    @Override
    public void updateVisuals(float delta) {

    }


    @Override
    public void drawGame(SpriteBatch batch) {
        //Se não tivermos um mundo físico, nem adianta tentar lidar com isso
        if(!worldManager.isPhysicsWorldExists()) return;

        //Tentamos desenhar as hitboxes
        if (show_hit_boxes) {
            worldManager.renderWorldHitboxes(
                gameCameraManager.getCamera()
            );

            worldManager.renderNotPhysicalObjects(
                gameCameraManager.getCamera()
            );
        }

        RayCastPool rcPool = RayCastPool.getInstance();
        if(show_ray_cast && rcPool != null){

            rcPool.renderDebug(
                gameCameraManager.getCamera().combined.scl(PPM)
            );

            rcPool.freeAllActive();
        }
    }

    @Override
    public void drawUI(SpriteBatch batch) {

        if (worldManager.mainPlayer.getTriggerC().getNearestInteractable()
            instanceof official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDoor door) {
            String key = Input.Keys.toString(official.sketchbook.game.util.values.ControlKeys.interact);
            font.draw(batch, "["+key+"] "+(door.isOpen()?"Fechar porta":"Abrir porta"), 16, 32);
        }
        if (show_fps_ups_metrics) {
            font.draw(                              //Mostra o fps
                batch,
                "FPS: " + getFps(),
                10,
                this.screenHeightInPx - 10
            );
            font.draw(                              //Mostra o ups
                batch,
                "UPS: " + getUps(),
                10,
                this.screenHeightInPx - 30
            );
        }

        if (show_active_game_objects) {
            GameObjectDataManager wm = worldManager;
            font.draw(                              //Mostra a quantidade de objetos ativos
                batch,
                "Objects: " + wm.getObjectList().size(),
                10,
                this.screenHeightInPx - 50
            );

            if(!show_projectile_pool_metrics) return;
            font.draw(
                batch,
                "Projectiles: " + wm.getGlobalProjectilePool().getTotalActiveProjectiles()
                    + " | Inactive_ones: " + wm.getGlobalProjectilePool().getTotalInactiveProjectiles()
                    + " | Pools: " + wm.getGlobalProjectilePool().getTotalPools(),
                10,
                this.screenHeightInPx - 70
            );
        }
    }

    @Override
    public void show() {}

    @Override
    public void dispose() {
        super.dispose();
        pauseMenu.dispose();
        font.dispose();
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        resizeUiCamera(uiCameraManager, width, height);
        pauseMenu.resize(width, height);
        gameCameraManager.getViewport().update(width, height, false);
    }



}
