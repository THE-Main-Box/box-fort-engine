package official.sketchbook.game.screen_related.objectManagementSystem;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.engine.data_management.BaseGameObjectDataManager;
import official.sketchbook.engine.screen_related.BaseScreen;
import official.sketchbook.engine.screen_related.SingleThreadRenderSystem;

public class GameRenderSystem extends SingleThreadRenderSystem {
    /// Referência ao gerenciador de objetos de jogo
    private final BaseGameObjectDataManager gameObjectManager;
    /// Flag para determinar se podemos acessar o gerenciador de objetos
    private final boolean canAccessWorldManager;

    public GameRenderSystem(
        BaseScreen screen,
        BaseGameObjectDataManager gameObjectManager,
        SpriteBatch gameBatch,
        Camera gameCamera,
        SpriteBatch uiBatch,
        Camera uiCamera
    ) {
        super(screen, gameBatch, gameCamera, uiBatch, uiCamera);

        this.gameObjectManager = gameObjectManager;

        //Podemos apenas iterar pelo manager, caso ele exista
        this.canAccessWorldManager = gameObjectManager != null;
    }

    @Override
    protected void executeSelfUpdateVisuals(float delta) {
        //Se pudermos acessar o manager de gameObjects
        // iremos tentar atualizar os visuais dos objetos que podem ser renderizados
        if (canAccessWorldManager && delta > 0) {
            gameObjectManager.updateVisuals(delta);
        }
    }

    @Override
    protected void executeSelfDrawMethod(SpriteBatch batch) {
        //Precisamos atualizar a camera e a projection matrix antes de inicializar o batch
        gameCamera.update();
        batch.setProjectionMatrix(gameCamera.combined);

        //Caso possamos acessar o manager de objetos fazemos a preparação para renderizar tal
        if (canAccessWorldManager) {
            batch.begin();
            gameObjectManager.render(batch);
            batch.end();
        }
    }
}
