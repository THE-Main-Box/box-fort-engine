package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.JsonValue;

import java.util.function.Consumer;

/** Matiz, saturação e valor editam os mesmos canais inteiros utilizados pelo JSON. */
final class RgbPicker extends Table {
    private final float[] hsv = new float[3];
    private final Color rgb = new Color(Color.WHITE);
    private final TextField[] fields = new TextField[3];
    private final String[] keys;
    private final JsonValue node;
    private final Label hex;
    private final Consumer<Boolean> change;

    static boolean matches(JsonValue node) {
        return channels(node, "red", "green", "blue") || channels(node, "r", "g", "b");
    }

    private static boolean channels(JsonValue node, String... keys) {
        for (var key : keys) if (!node.has(key) || !node.get(key).isNumber()) return false;
        return true;
    }

    RgbPicker(Skin skin, TextField.TextFieldStyle style, JsonValue node, Consumer<Boolean> change) {
        this.node = node;
        this.change = change;
        keys = node.has("red") ? new String[]{"red","green","blue"} : new String[]{"r","g","b"};
        var labels = new Label.LabelStyle(style.font, Color.WHITE);
        hex = new Label("", labels);
        var palette = new Palette(skin.get("pixel", Texture.class));
        palette.setName("palette");
        add(palette).growX().height(134).row();
        var values = new Table();
        for (int i = 0; i < 3; i++) {
            var input = new TextField(Integer.toString(node.getInt(keys[i])), style);
            input.setName(keys[i]);
            input.setMaxLength(3);
            input.setTextFieldFilter(new TextField.TextFieldFilter.DigitsOnlyFilter());
            input.setProgrammaticChangeEvents(false);
            input.addListener(new ChangeListener() {
                @Override public void changed(ChangeEvent event, Actor actor) { readInputs(true); }
            });
            fields[i] = input;
            values.add(new Label("RGB".substring(i, i+1), labels)).padRight(3);
            values.add(input).growX().minWidth(0).height(26).padRight(6);
        }
        values.add(hex).width(74);
        add(values).growX().padTop(5);
        readInputs(false);
    }

    private void readInputs(boolean edit) {
        boolean valid = true;
        int[] channels = new int[3];
        for (int i = 0; i < 3; i++) {
            String text = fields[i].getText();
            int value = text.isEmpty() ? -1 : Integer.parseInt(text);
            boolean ok = value >= 0 && value <= 255;
            fields[i].setColor(ok ? Color.WHITE : Color.SALMON);
            valid &= ok;
            channels[i] = value;
        }
        if (valid) {
            rgb.set(channels[0]/255f, channels[1]/255f, channels[2]/255f, 1).toHsv(hsv);
            if (edit) store(channels);
            else hex.setText("#" + rgb.toString().substring(0, 6).toUpperCase());
        } else if (edit) change.accept(false);
    }

    private void store(int[] channels) {
        for (int i = 0; i < 3; i++) {
            node.get(keys[i]).set((long) channels[i], null);
            fields[i].setColor(Color.WHITE);
        }
        hex.setText(String.format("#%02X%02X%02X", channels[0], channels[1], channels[2]));
        change.accept(true);
    }

    private final class Palette extends Actor {
        private final Texture pixel;
        private final Color color = new Color(Color.WHITE);
        private final float[] quad = new float[20];
        private boolean hue;

        Palette(Texture pixel) {
            this.pixel = pixel;
            addListener(new InputListener() {
                @Override public boolean touchDown(InputEvent e, float x, float y, int pointer, int button) {
                    e.stop();
                    hue = y <= 22;
                    pick(x, y);
                    return true;
                }
                @Override public void touchDragged(InputEvent e, float x, float y, int pointer) { pick(x, y); }
            });
        }

        private void pick(float x, float y) {
            float u = MathUtils.clamp(x / getWidth(), 0, 1);
            if (hue) hsv[0] = u * 359.99f;
            else {
                hsv[1] = u;
                hsv[2] = MathUtils.clamp((y - 26) / (getHeight() - 26), 0, 1);
            }
            rgb.fromHsv(hsv);
            int[] values = {Math.round(rgb.r*255), Math.round(rgb.g*255), Math.round(rgb.b*255)};
            for (int i = 0; i < 3; i++) fields[i].setText(Integer.toString(values[i]));
            store(values);
        }

        @Override public void draw(Batch batch, float alpha) {
            float w = getWidth(), h = getHeight() - 26;
            float white = Color.WHITE_FLOAT_BITS, black = Color.BLACK.toFloatBits();
            float pure = color.fromHsv(hsv[0],1,1).toFloatBits();
            rect(batch, 0,26,w,h,white,white,pure,pure);
            rect(batch, 0,26,w,h,black,0,0,black);
            for (int i=0;i<6;i++) {
                float a = color.fromHsv(i*60,1,1).toFloatBits();
                float b = color.fromHsv((i+1)*60,1,1).toFloatBits();
                rect(batch,i*w/6,0,w/6,19,a,a,b,b);
            }
            float x = hsv[1]*w, y = hsv[2]*h+26;
            rect(batch,x-5,y-5,10,10,black,black,black,black);
            rect(batch,x-4,y-4,8,8,white,white,white,white);
            float sample = rgb.toFloatBits();
            rect(batch,x-3,y-3,6,6,sample,sample,sample,sample);
            x = hsv[0]*w/360;
            rect(batch,x-2,0,4,19,black,black,black,black);
            rect(batch,x-1,0,2,19,white,white,white,white);
        }

        private void rect(Batch batch, float x,float y,float w,float h,float a,float b,float c,float d) {
            x += getX();
            y += getY();
            quad[0]=quad[5]=x;
            quad[10]=quad[15]=x+w;
            quad[1]=quad[16]=y;
            quad[6]=quad[11]=y+h;
            quad[2]=a; quad[7]=b; quad[12]=c; quad[17]=d;
            batch.draw(pixel,quad,0,20);
        }
    }
}
