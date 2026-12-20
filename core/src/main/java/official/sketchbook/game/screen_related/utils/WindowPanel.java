package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.viewport.Viewport;
import official.sketchbook.Main;

/** Janela Scene2D que usa o ciclo de vida de Window como uma tela do jogo. */
public abstract class WindowPanel extends MenuPanel implements Window {
    private boolean disposed;

    protected WindowPanel(Main app) {
        super(app);
    }

    protected WindowPanel(Main app, Viewport viewport, int fontSize) {
        super(app, viewport, fontSize);
    }

    @Override
    public final void render(float delta) {
        if (disposed) return;
        update(delta);
        postUpdate();
        if (canRender()) {
            updateVisuals(delta);
            render((SpriteBatch) stage.getBatch());
        }
    }

    @Override public void update(float delta) {}
    @Override public void postUpdate() {}
    @Override public void updateVisuals(float delta) { stage.act(delta); }
        @Override
    public void render(SpriteBatch batch) {
        if (batch.isDrawing()) stage.getRoot().draw(batch, 1f);
        else drawPanel();
    }
    @Override public int getRenderIndex() { return 0; }
    @Override public boolean canRender() { return !disposed; }

    @Override public boolean isDisposed() { return disposed; }
    @Override public void setDisposed(boolean disposed) { this.disposed = disposed; }
    @Override public void dispose() { Window.super.dispose(); }
    @Override public void executeDispose() { disposeGraphics(); }
    @Override public void disposeGraphics() { super.dispose(); }
    @Override public void nullifyReferences() {}
}
