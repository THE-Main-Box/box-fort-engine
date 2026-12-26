package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.serialization.editor.RoomScene;
import official.sketchbook.game.world_gen.serialization.world.GenerationStyle;
import java.util.IdentityHashMap;
import java.util.Map;

/** Preview in native layer coordinates. Cache colors independently from scene objects. */
final class TilePreview {
    private final RoomCanvas canvas;
    private final Texture pixel;
    private final Color tint=new Color();
    private RoomScene scene;
    private record Water(Color bottom, Color surface, int base, int top) {}
    private final Map<JsonValue, Water> liquids = new IdentityHashMap<>();

    TilePreview(RoomCanvas canvas,Texture pixel) {
        this.canvas=canvas;
        this.pixel=pixel;
    }

    void bind(RoomScene scene) {
        this.scene=scene;
        liquids.clear();
        if (scene!=null) for (int layer=0;layer<scene.cells.length;layer++) {
            var g=scene.generator(layer);
            if (g==null || !g.has("tile_id")) continue;
            try {
                var style=(GenerationStyle.Liquid)GenerationStyle.read(SaveDataJson.fromTree(g));
                var liquid=style.material();
                var bottom=new Color();
                var surface=new Color();
                Color.abgr8888ToColor(bottom,liquid.bottomColor);
                Color.abgr8888ToColor(surface,liquid.surfaceColor);
                int base=scene.height, top=0;
                for (int y=0;y<scene.height;y++) for (int id:scene.cells[layer][y]) if (id==style.tileId) {
                    base=Math.min(base,y);
                    top=y+1;
                    break;
                }
                liquids.put(g,new Water(bottom,surface,base,top));
            } catch (IllegalArgumentException invalid) {
                // A partially typed value is validated when committing the document.
            }
        }
    }

    void drawLayer(Batch batch,int z,float x,float y,float unit,float ox,float oy) {
        var g=scene.generator(z);
        if (g==null) return;
        var cells=scene.cells[z];
        float w=unit*scene.width/cells[0].length;
        int start=Math.max(0,(int)(-ox/w)), end=Math.min(cells[0].length,MathUtils.ceil((canvas.getWidth()-ox)/w));
        for (int row=Math.max(0,(int)(-oy/unit));row<cells.length && row*unit<canvas.getHeight()-oy;row++) {
            for (int col=start;col<end;) {
                int id=cells[row][col], first=col++;
                while (col<end && cells[row][col]==id) col++;
                if (id==0) continue;
                var swatch=g;
                if (g.has("tiles")) for (var t:g.get("tiles")) if(t.getInt("id")==id) {swatch=t;break;}
                color(swatch,tint);
                var liquid=liquids.get(g);
                if (liquid!=null) {
                    float t=MathUtils.clamp((row+.5f-liquid.base)/Math.max(1,liquid.top-liquid.base),0,1);
                    tint.set(liquid.bottom).lerp(liquid.surface,t);
                }
                batch.setColor(tint);
                batch.draw(pixel,x+first*w,y+row*unit,(col-first)*w,unit);
            }
        }
    }

    static Color color(JsonValue v, Color out) {
        boolean water=v.has("tile_id");
        return out.set(v.getInt("red",water?30:82)/255f,v.getInt("green",water?128:110)/255f,
            v.getInt("blue",water?195:132)/255f,v.getFloat("opacity",1));
    }

}
