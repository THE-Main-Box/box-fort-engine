package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.ui.Table;

/** O Stage hospedeiro é responsável pelos recursos gráficos compartilhados. */
public abstract class DockedWindow extends Table implements Window {
    private boolean disposed;

    @Override public void act(float delta) {
        update(delta);
        postUpdate();
        updateVisuals(delta);
    }

    @Override public void updateVisuals(float delta) { super.act(delta); }
    @Override public void update(float delta) {}
    @Override public void postUpdate() {}
    @Override public void render(SpriteBatch batch) { if (canRender()) draw(batch, 1f); }
    @Override public int getRenderIndex() { return getZIndex(); }
    @Override public boolean canRender() { return isVisible() && !disposed; }
    @Override public boolean isDisposed() { return disposed; }
    @Override public void setDisposed(boolean value) { disposed = value; }
    @Override public void executeDispose() { remove(); disposeGraphics(); }
    @Override public void disposeGraphics() { clearChildren(); }
    @Override public void nullifyReferences() {}
}
