package official.sketchbook.engine.obj_tree.animated_renderable_game_object;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.engine.components.coordinates.AxisData;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.render.OptmizedRenderableObjectII;
import official.sketchbook.engine.components.objects.TwoDAnimationRenderingComponent;
import official.sketchbook.engine.data_management.BaseGameObjectDataManager;
import official.sketchbook.engine.obj_tree.BaseRoomGameObject;
import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.world_gen.model.PlayableRoom;

public abstract class AnimatedRenderableRoomGameObject extends BaseRoomGameObject implements OptmizedRenderableObjectII {

    protected final TwoDAnimationRenderingComponent animationRenderC;
    protected Transform transform;

    private boolean graphicsDisposed = false;

    public AnimatedRenderableRoomGameObject(
        BaseGameObjectDataManager worldDataManager,
        PlayableRoom ownerRoom,
        RoomObjectScope roomScope,
        float x,
        float y,
        float z,
        float rotation,
        float width,
        float height,
        boolean xAxisInverted,
        boolean yAxisInverted
    ) {
        super(
            worldDataManager,
            ownerRoom,
            roomScope
        );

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

        this.animationRenderC = new TwoDAnimationRenderingComponent();

    }

    @Override
    public void updateVisuals(float delta) {
        animationRenderC.updateVisuals(delta);
    }

    @Override
    public void render(SpriteBatch batch) {
        animationRenderC.render(batch);
    }

    public final void disposeGraphics(){
        if(graphicsDisposed) return;
        executeDisposeGraphics();
        graphicsDisposed = true;
    }

    protected abstract void executeDisposeGraphics();


    @Override
    public void executeDispose() {
        super.executeDispose();

        this.animationRenderC.dispose();

    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
        this.transform = null;
    }

    public TwoDAnimationRenderingComponent getAnimationRenderC() {
        return animationRenderC;
    }

    @Override
    public int getRenderIndex() {
        return (int) transform.pos.z;
    }

    public Transform getTransform() {
        return transform;
    }

}
