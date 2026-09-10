package official.sketchbook.engine.obj_tree.animated_renderable_game_object;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.sun.org.apache.xml.internal.dtm.Axis;
import official.sketchbook.engine.components.coordinates.AxisData;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.render.OptmizedRenderableObjectII;
import official.sketchbook.engine.components.objects.TwoDAnimationRenderingComponent;
import official.sketchbook.engine.data_management.BaseGameObjectDataManager;
import official.sketchbook.engine.obj_tree.GameObject;

public abstract class AnimatedRenderableGameObject extends GameObject implements OptmizedRenderableObjectII {

    protected Transform transform;
    protected TwoDAnimationRenderingComponent animationRenderC;

    private boolean graphicsDisposed = false;

    public AnimatedRenderableGameObject(
        BaseGameObjectDataManager worldDataManager,
        float x,
        float y,
        float z,
        float rotation,
        float width,
        float height,
        boolean xAxisInverted,
        boolean yAxisInverted
    ) {
        super(worldDataManager);
        this.transform = new Transform(
            new AxisData(
                x,
                y,
                z
            ),
            new AxisData(
                width,
                height,
                0
            ),
            new AxisData(
                0,
                0,
                rotation
            ),
            xAxisInverted,
            yAxisInverted,
            false
        );

        animationRenderC = new TwoDAnimationRenderingComponent();

        initObject();
    }

    @Override
    public void updateVisuals(float delta) {
        this.animationRenderC.updateVisuals(delta);

    }

    @Override
    public void render(SpriteBatch batch) {
        this.animationRenderC.render(batch);
    }

    @Override
    public Transform getTransform() {
        return transform;
    }

    public TwoDAnimationRenderingComponent getAnimationRenderC() {
        return animationRenderC;
    }

    @Override
    public int getRenderIndex() {
        return (int) transform.pos.z;
    }

    @Override
    public void executeDispose() {
        super.executeDispose();
        animationRenderC.dispose();

    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();

        animationRenderC = null;
        transform = null;
    }

    public final void disposeGraphics(){
        if(graphicsDisposed) return;
        executeDisposeGraphics();
        graphicsDisposed = true;
    }

    protected abstract void executeDisposeGraphics();

}
