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
        int start = flat ? 0 : surface.segmentAt(left);
        int end = flat ? 1 : surface.segmentAt(right) + 1;
        int capacity = (end - start) * 20;
        if (strip == null || strip.length < capacity) strip = new float[capacity];
        float bottom = region.getY();
        float color = liquidData.bottomColor;
        float crest = liquidData.surfaceColor;
        int n = 0;
        float x = left, y = region.getSurfaceY(left);
        for (int i = start; i < end && x < right; i++) {
            // Só a extremidade recortada da região precisa interpolar a altura.
            float nextX = flat ? right : Math.min(right, surface.x(i + 1));
            float nextY = nextX == right ? region.getSurfaceY(right) : surface.y(i + 1);
            n = vertex(n, x, bottom, color);
            n = vertex(n, x, y, crest);
            n = vertex(n, nextX, nextY, crest);
            n = vertex(n, nextX, bottom, color);
            x = nextX;
            y = nextY;
        }
        batch.draw(whitePixel, strip, 0, n);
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
