package official.sketchbook.engine.components.sys_utils.management;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.interfaces.render.RenderableObjectII;

import java.util.ArrayList;
import java.util.List;

public class RenderAndComponentManager extends ComponentManager {
    private final List<RenderableObjectII>
        toRender;

    private boolean
        graphicsDisposed = false;

    public RenderAndComponentManager() {
        super();
        toRender = new ArrayList<>();
    }

    public void updateVisuals(float deltaTime) {
        for (int i = toRender.size() - 1; i >= 0; i--) {
            toRender.get(i).updateVisuals(deltaTime);
        }
    }

    public void render(SpriteBatch batch) {
        for (int i = toRender.size() - 1; i >= 0; i--) {
            toRender.get(i).render(batch);
        }
    }

    @Override
    public <T extends Component> void remove(
        Class<T> type,
        boolean removeFromUpdateList,
        boolean removeFromPostUpdateList,
        boolean autoDispose
    ) {
        super.remove(type, removeFromUpdateList, removeFromPostUpdateList, autoDispose);

        for (int i = toRender.size() - 1; i >= 0; i--) {
            RenderableObjectII c = toRender.get(i);
            if (type.isInstance(c)) {
                if (autoDispose) c.disposeGraphics();
                toRender.remove(i);
            }
        }
    }

    public void addToRender(Component component) {
        if (!(component instanceof RenderableObjectII)) return;
        this.toRender.add(
            (RenderableObjectII) component
        );
    }

    public void disposeGraphics() {
        if (graphicsDisposed) return;

        for (RenderableObjectII object : toRender) {
            object.disposeGraphics();
        }

        toRender.clear();

        graphicsDisposed = true;
    }
}
