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
    private boolean exposed = true, roofLeft, roofRight;
    private float[] shadow;
    private int offset, columns = 1;

    void setProfile(boolean exposed, float[] shadow, int offset, int columns, boolean roofLeft, boolean roofRight) {
        this.roofLeft = roofLeft;
        this.roofRight = roofRight;
        this.exposed = exposed;
        this.shadow = shadow;
        this.offset = offset;
        this.columns = columns;
    }

    public boolean exposed() { return exposed; }
    public int columns() { return columns; }

    /** Atenua só o lado aberto da borda. A área coberta nunca recebe a cor de superfície. */
    public float exposure(float x) {
        if (!exposed) return 0;
        if (!roofLeft && !roofRight) return 1;
        float index = offset + (x - getX()) * columns / getWidth();
        float distance = Math.min(roofLeft ? index : Float.MAX_VALUE,
            roofRight ? shadow.length - 1 - index : Float.MAX_VALUE);
        float t = com.badlogic.gdx.math.MathUtils.clamp(distance / 4f, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public float shadowY(float x) {
        if (shadow == null) return getY();
        float index = com.badlogic.gdx.math.MathUtils.clamp((x - getX()) * columns / getWidth(), 0, columns);
        int i = Math.min((int) index, columns - 1);
        return com.badlogic.gdx.math.MathUtils.lerp(shadow[offset + i], shadow[offset + i + 1], index - i);
    }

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
