package official.sketchbook.game.dataManager_related;

import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.Batch;
import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import official.sketchbook.game.world_gen.serialization.world.*;

import java.util.HashMap;
import java.util.Map;

/** Same merged rectangles as physics. Liquids keep their own renderer. */
final class RoomTiles {
    private final Map<Integer, Map<Integer, Color>> colors = new HashMap<>();
    private Texture pixel;
    private int size;

    void configure(RoomState room) {
        colors.clear();
        size = room.tileSize;
        for (var data : room.generators) {
            if (!(GenerationStyle.read(data) instanceof GenerationStyle.Structure solid)) continue;
            var palette = new HashMap<Integer, Color>();
            for (var t : solid.tiles) palette.put(t.id, new Color(t.red/255f,t.green/255f,t.blue/255f,1));
            colors.put(solid.style, palette);
        }
    }

    void draw(Batch batch, PhysicalPlayableRoom room) {
        if (room == null || colors.isEmpty()) return;
        if (pixel == null) {
            var map = new Pixmap(1,1,Pixmap.Format.RGBA8888);
            map.setColor(Color.WHITE);
            map.fill();
            pixel = new Texture(map);
            map.dispose();
        }
        float prior = batch.getPackedColor();
        for (int z = 0; z < room.getLayerCount(); z++) {
            var palette = colors.get(room.getLayerGenerationStyle(z));
            if (palette == null) continue;
            for (var r : room.getTileClusters(z)) {
                var color = palette.get(room.getGridDataAt(z,r.y,r.x));
                if (color == null) continue;
                batch.setColor(color);
                batch.draw(pixel,room.getRoomXPos()+r.x*size,room.getRoomYPos()+r.y*size,r.width*size,r.height*size);
            }
        }
        batch.setPackedColor(prior);
    }

    void dispose() { if (pixel != null) pixel.dispose(); }
}
