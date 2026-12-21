package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;

/** Compatibilidade com portas já vinculadas a peças por mount_part_id. */
public final class WallDoor {
    private WallDoor() {}

    /** Mantém a abertura alinhada durante edições de pose, inclusive em arquivos reabertos. */
    public record Pose(float x, float y, float angle) {
        public static Pose of(JsonValue part) {
            return new Pose(part.getFloat("offset_x",0),part.getFloat("offset_y",0),part.getFloat("rotation",0));
        }

        public void follow(JsonValue part) {
            var next = of(part);
            if (equals(next)) return;
            var node = part.parent.parent;
            if (!node.has("component_list")) return;
            for (var device : node.get("component_list")) {
                if (!device.has("mount_part_id") || device.getInt("mount_part_id") != part.getInt("id")) continue;
                for (var f : device) {
                    if (!f.isObject() || !f.name.endsWith("fix_data")) continue;
                    float turn = next.angle-angle;
                    var pos = new Vector2(f.getFloat("offset_x")-x,f.getFloat("offset_y")-y)
                        .rotateDeg(turn).add(next.x,next.y);
                    f.get("offset_x").set(pos.x,null);
                    f.get("offset_y").set(pos.y,null);
                    if (!f.has("rotation")) f.addChild("rotation",new JsonValue(0.0));
                    f.get("rotation").set(f.getFloat("rotation")+turn,null);
                }
            }
        }
    }
}
