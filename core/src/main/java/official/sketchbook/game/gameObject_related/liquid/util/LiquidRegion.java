package official.sketchbook.game.gameObject_related.liquid.util;

import official.sketchbook.engine.simulation.liquid.WaveSurface;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.engine.components.coordinates.AxisData;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.render.OptmizedRenderableObjectII;

public class LiquidRegion implements OptmizedRenderableObjectII {

    private boolean
        inScreen = true;

    /// Condensação de dados de coordenadas de dimensões
    private final Transform transform;
    private WaveSurface surface;

    public void setSurface(WaveSurface surface) {
        this.surface = surface;
    }
    public WaveSurface getSurface() { return surface; }
    public float getSurfaceY(float worldX) {
        return surface == null ? getY() + getHeight() : surface.getSurfaceY(worldX);
    }

    public LiquidRegion(float x, float y, float width, float height) {
        transform = new Transform(
            new AxisData(
                x,
                y,
                0
            ),
            new AxisData(
                width,
                height,
                0
            ),
            new AxisData(),
            false,
            false,
            false
        );

    }

    public float getX() {
        return transform.pos.x;
    }

    public float getY() {
        return transform.pos.y;
    }

    public float getWidth() {
        return transform.dimensions.x;
    }

    public float getHeight() {
        return transform.dimensions.y;
    }

    @Override
    public int getRenderIndex() {
        return (int) transform.pos.z;
    }

    @Override
    public void updateVisuals(float delta) {

    }

    @Override
    public void render(SpriteBatch batch) {

    }

    @Override
    public boolean canRender() {
        return true;
    }

    @Override
    public boolean isInScreen() {
        return inScreen;
    }

    @Override
    public void setInScreen(boolean inScreen) {
        this.inScreen = inScreen;
    }

    public Transform getTransform() {
        return transform;
    }

    @Override
    public void disposeGraphics() {

    }
}
