package official.sketchbook.game.gameObject_related.liquid.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Disposable;
import official.sketchbook.engine.simulation.liquid.WaveSurface;
import official.sketchbook.game.gameObject_related.liquid.util.LiquidRegion;

/** Reutiliza textura e vértices entre as regiões de um mesmo líquido. */
final class LiquidRenderer implements Disposable {
    private final Color blend = new Color(), surfaceTint = new Color();
    private Texture whitePixel;
    private float[] strip;

    // Um quad por intervalo, usando o SpriteBatch já aberto pelo GameRenderSystem.
    void draw(SpriteBatch batch, LiquidRegion region, LiquidData liquidData) {
        if (whitePixel == null) {
            Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            pixel.setColor(Color.WHITE);
            pixel.fill();
            whitePixel = new Texture(pixel);
            pixel.dispose();
        }
        WaveSurface surface = region.getSurface();
        float left = region.getX();
        float right = left + region.getWidth();
        boolean flat = surface == null || !surface.isActive();
        int wave = flat ? 0 : surface.segmentAt(left) + 1;
        int end = flat ? 0 : surface.segmentAt(right) + 1;
        int columns = region.columns();
        int capacity = (columns + end - wave + 1) * 40;
        if (strip == null || strip.length < capacity) strip = new float[capacity];
        float bottom = region.getY();
        float color = liquidData.bottomColor;
        float crest = tint(liquidData, region.exposure(left));
        int n = 0, column = 1;
        float x = left, y = region.getSurfaceY(x);
        float shade = Math.min(y, region.shadowY(x));
        while (x < right) {
            float edge = column >= columns ? right : left + region.getWidth() * column / columns;
            float waveX = wave < end ? surface.x(wave) : right;
            float nextX = Math.min(edge, waveX);
            if (nextX == edge) column++;
            if (nextX == waveX) wave++;
            if (nextX <= x) continue;
            float nextY = region.getSurfaceY(nextX);
            float nextCrest = tint(liquidData, region.exposure(nextX));
            float nextShade = Math.min(nextY, region.shadowY(nextX));
            if (shade > bottom || nextShade > bottom) {
                n = vertex(n, x, bottom, color);
                n = vertex(n, x, shade, color);
                n = vertex(n, nextX, nextShade, color);
                n = vertex(n, nextX, bottom, color);
            }
            n = vertex(n, x, shade, color);
            n = vertex(n, x, y, crest);
            n = vertex(n, nextX, nextY, nextCrest);
            n = vertex(n, nextX, nextShade, color);
            x = nextX;
            y = nextY;
            shade = nextShade;
            crest = nextCrest;
        }
        batch.draw(whitePixel, strip, 0, n);
    }

    private float tint(LiquidData data, float exposure) {
        if (exposure <= 0) return data.bottomColor;
        if (exposure >= 1) return data.surfaceColor;
        Color.abgr8888ToColor(blend, data.bottomColor);
        Color.abgr8888ToColor(surfaceTint, data.surfaceColor);
        return blend.lerp(surfaceTint, exposure).toFloatBits();
    }

    private int vertex(int index, float x, float y, float color) {
        strip[index] = x;
        strip[index + 1] = y;
        strip[index + 2] = color;
        return index + 5; // UV constantes em (0, 0)
    }

    @Override
    public void dispose() {
        if (whitePixel != null) whitePixel.dispose();
        whitePixel = null;
        strip = null;
    }
}
