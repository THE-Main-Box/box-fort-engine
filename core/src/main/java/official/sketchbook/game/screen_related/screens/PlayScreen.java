package official.sketchbook.game.screen_related.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.game.dataManager_related.RoomSession;
import official.sketchbook.game.screen_related.utils.FreeCamera;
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
import official.sketchbook.game.screen_related.windows.ControllerHud;
import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleControllerComponent;

import static official.sketchbook.DebugConfiguration.*;
import static official.sketchbook.GameConfiguration.*;
import static official.sketchbook.Main.GameState.*;
import static official.sketchbook.PhysicsConfiguration.*;

public final class PlayScreen extends BaseScreen {

    private OrthographicCameraManager uiCameraManager;
    private OrthographicCameraManager gameCameraManager;
    private BitmapFont font;
    private MenuPanel pauseMenu;
    private ControllerHud terminal;
    private boolean pauseVisible;

    private GameObjectDataManager worldManager;

    private RoomSession rooms;
    private boolean freeCamera;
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

        rooms = new RoomSession();

        this.font = new BitmapFont();
        this.font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        terminal = new ControllerHud(app);
        pauseMenu = new MenuPanel(app);
        pauseMenu.addButton("Resume", () -> app.setCurrentScreenByGameState(PLAYING));
        pauseMenu.addButton("Reset", app::resetGame);
        pauseMenu.addButton(app.sessionOrigin() == EDITOR ? "Return to Editor" : "Return to Menu",
            () -> app.setCurrentScreenByGameState(app.sessionOrigin()));

        updateZoom(0.8f);
        gameCameraManager.setZoom(ZOOM);

        bindRoom();

        //Cria os sistemas de render e update
        this.renderSystem = new GameRenderSystem(
            this,
            rooms,
            this.app.gameBatch,
            this.gameCameraManager.getCamera(),
            this.app.uiBatch,
            this.uiCameraManager.getCamera()
        );

        this.updateSystem = new GameUpdateSystem(
            rooms,
            this
        );

    }

    private void bindRoom() {
        worldManager = rooms.active();
        var room = worldManager.getCurrentRoom();
        worldManager.setGameCamera(gameCameraManager);
        gameCameraManager.updateRoomLimits(room.roomWidthPx, room.roomHeightPx);
        gameCameraManager.getCamera().position.set(room.roomWidthPx / 2f, room.roomHeightPx / 2f, 0);
        gameCameraManager.getCamera().update();
        freeCamera = worldManager.mainPlayer == null;
        worldManager.setTrackingPlayer(!freeCamera);
        if (testEmitter != null) testEmitter.dispose();
        testEmitter = new Emitter(worldManager.getGlobalProjectilePool());
        testEmitter.configure(Bullet.class);
    }

    @Override
    public void updateScreen(float delta) {
        super.updateScreen(delta);

        if (freeCamera) FreeCamera.move(gameCameraManager.getCamera(), delta);
        if (freeCamera || change_of_zoom_allowed) {
            if (Gdx.input.isKeyPressed(
                Input.Keys.U
            )) {
                updateZoom(Math.max(.1f, ZOOM - 1.5f * delta));
                this.gameCameraManager.setZoom(ZOOM);
            }
            if (Gdx.input.isKeyPressed(
                Input.Keys.J
            )) {
                updateZoom(Math.min(12f, ZOOM + 1.5f * delta));
                this.gameCameraManager.setZoom(ZOOM);
            }
        }

    }

    @Override
    public void render(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (terminal.open()) terminal.close();
            else app.setCurrentScreenByGameState(currentState == PAUSED ? PLAYING : PAUSED);
        }
        if (currentState == PAUSED) {
            terminal.close();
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
        if (rooms.size() > 1 && (Gdx.input.isKeyJustPressed(Input.Keys.PAGE_UP)
            || Gdx.input.isKeyJustPressed(Input.Keys.PAGE_DOWN))) {
            terminal.close();
            rooms.cycle(Gdx.input.isKeyJustPressed(Input.Keys.PAGE_DOWN) ? 1 : -1);
        }
        if (worldManager != rooms.active()) bindRoom();
        if (worldManager.mainPlayer != null && Gdx.input.isKeyJustPressed(Input.Keys.F6)) {
            terminal.close();
            freeCamera = !freeCamera;
            worldManager.setTrackingPlayer(!freeCamera);
        }
        super.render(delta);
        var player = worldManager.mainPlayer;
        if (player != null && !freeCamera && !terminal.open()) {
            var request = player.getControllerC().takeTerminalRequest();
            if (request != null && request == player.getTriggerC().getNearestInteractable()) terminal.open(player,request);
        }
        if (terminal.open()) {
            terminal.render(delta);
            gameCameraManager.getViewport().apply();
        }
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

        RayCastPool rcPool = RayCastPool.getInstance(worldManager.getPhysicsWorld());
        if (show_ray_cast) {

            rcPool.renderDebug(
                gameCameraManager.getCamera().combined.scl(PPM)
            );

        }
        rcPool.freeAllActive();
    }

    @Override
    public void drawUI(SpriteBatch batch) {

        if (freeCamera || rooms.size() > 1) {
            font.draw(batch, rooms.roomLabel() + (freeCamera ? "   Free cam  WASD / U J" : "")
                + (rooms.size() > 1 ? "   PgUp / PgDn" : ""), 16, 54);
        }
        if (!freeCamera && worldManager.mainPlayer != null && worldManager.mainPlayer.getTriggerC().getNearestInteractable()
            instanceof official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDoor door) {
            String key = Input.Keys.toString(official.sketchbook.game.util.values.ControlKeys.interact);
            font.draw(batch, "["+key+"] "+(door.isOpen()?"Fechar porta":"Abrir porta"), 16, 32);
        }
        if (!terminal.open() && !freeCamera && worldManager.mainPlayer != null
            && worldManager.mainPlayer.getTriggerC().getNearestInteractable() instanceof VehicleControllerComponent) {
            String key = Input.Keys.toString(official.sketchbook.game.util.values.ControlKeys.interact);
            font.draw(batch,"["+key+"] Terminal",16,32);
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
        terminal.close();
        terminal.dispose();
        testEmitter.dispose();
        super.dispose();
        pauseMenu.dispose();
        font.dispose();
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        resizeUiCamera(uiCameraManager, width, height);
        pauseMenu.resize(width, height);
        terminal.resize(width,height);
        gameCameraManager.getViewport().update(width, height, false);
    }



}
