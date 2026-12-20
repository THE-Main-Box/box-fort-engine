package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.JsonValue;

/** Superfície à esquerda e fundo à direita, com as opacidades do próprio líquido. */
final class GradientPreview extends Actor {
    private final Texture pixel;
    private final JsonValue liquid;
    private final float[] quad = new float[20];

    GradientPreview(Skin skin, JsonValue liquid) {
        this.pixel = skin.get("pixel", Texture.class);
        this.liquid = liquid;
    }

    @Override public void draw(Batch batch, float parentAlpha) {
        var gradient = liquid.get("gradient");
        var base = gradient.getBoolean("same_color_gradient_shadow") ? liquid : gradient;
        float opacity = liquid.getFloat("opacity") * parentAlpha;
        quad[0] = quad[5] = getX();
        quad[10] = quad[15] = getX() + getWidth();
        quad[1] = quad[16] = getY();
        quad[6] = quad[11] = getY() + getHeight();
        quad[2] = quad[7] = pack(liquid, 1, opacity * gradient.getFloat("surface_opacity", 1));
        quad[12] = quad[17] = pack(base, gradient.getFloat("gradient_shadow_scale"),
            opacity * gradient.getFloat("bottom_opacity", 1));
        batch.draw(pixel, quad, 0, 20);
    }

    private float pack(JsonValue node, float scale, float alpha) {
        return Color.toFloatBits(Math.round(node.getInt("red") * scale), Math.round(node.getInt("green") * scale),
            Math.round(node.getInt("blue") * scale), Math.round(255 * alpha));
    }
}
