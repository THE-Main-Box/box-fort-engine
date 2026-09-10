package official.sketchbook.engine.screen_related;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ScreenUtils;
import official.sketchbook.engine.components.interfaces.render.RenderSystem;

public abstract class SingleThreadRenderSystem implements RenderSystem {
    /// Referência à tela dona
    protected final BaseScreen screen;

    /// Referência à camera a ser usada para renderizar as coisas
    protected final Camera
        gameCamera,
        uiCamera;

    /// Batchs de renderização
    protected final SpriteBatch
        gameBatch,
        uiBatch;

    /// Flags que determina se podemos renderizar as pipelines correspondentes
    protected final boolean
        renderGame,
        renderUi;

    public SingleThreadRenderSystem(
        BaseScreen screen,
        SpriteBatch gameBatch,
        Camera gameCamera,
        SpriteBatch uiBatch,
        Camera uiCamera
    ) {
        this.screen = screen;
        this.gameBatch = gameBatch;
        this.uiBatch = uiBatch;

        this.uiCamera = uiCamera;
        this.gameCamera = gameCamera;

        /*
         *Podemos apenas renderizar a pipeline correspondente de game ou ui
         *  caso tenhamos um batch sendo passado,
         *  e uma camera para podermos visualizar o que está no batch
         */
        this.renderGame = gameBatch != null && gameCamera != null;
        this.renderUi = uiBatch != null && uiCamera != null;
    }

    /// Loop de desenho, onde realizamos a renderização do que foi marcado para ser renderizado
    @Override
    public void draw(float delta) {

        //Limpa a tela, em preparo para a próxima renderização
        cleanScreen();

        //Atualiza os visuais para preparar pra renderização
        updateVisuals(delta);

        //Tenta renderizar o jogo
        drawGame(gameBatch);

        //Tenta renderizar a ui
        drawUI(uiBatch);

    }


    /// Atualiza dados visuais antes da renderização
    @Override
    public void updateVisuals(float delta) {
        executeSelfUpdateVisuals(delta);

        //Atualiza os visuais da tela
        screen.updateVisuals(delta);

    }

    protected abstract void executeSelfUpdateVisuals(float delta);

    /// Limpa a tela com uma cor em específico
    protected void cleanScreen() {
        ScreenUtils.clear(0.15f, 0.15f, 0.2f, 1f);
    }

    /// Prepara o batch e renderiza o jogo
    protected void drawGame(SpriteBatch batch) {
        //Só prosseguimos se queremos renderizar o jogo e temos os sistemas necessários
        if (!renderGame) return;

        executeSelfDrawMethod(batch);

        //Temos que separar o que é renderizado de jogo e o que é renderizado de tela
        batch.begin();
        screen.drawGame(batch);
        batch.end();
    }

    protected abstract void executeSelfDrawMethod(SpriteBatch batch);

    /// Prepara o batch e renderiza a ui
    protected void drawUI(SpriteBatch batch) {
        if (!renderUi) return;

        uiCamera.update();
        batch.setProjectionMatrix(uiCamera.combined);

        batch.begin();
        screen.drawUI(batch);
        batch.end();
    }
}
