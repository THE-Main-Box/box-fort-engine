package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDoor;

import java.util.UUID;

import static official.sketchbook.game.util.enumerators.CollisionLayers.*;

/** Divide uma parede retangular no referencial da peça e instala uma porta no referencial do nó. */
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

    public static boolean supports(JsonValue wall) {
        return wall != null && wall.parent != null && "fixtures".equals(wall.parent.name)
            && !wall.getBoolean("is_sensor",false) && !wall.getBoolean("is_circle",false)
            && wall.getFloat("width",0)>0 && wall.getFloat("height",0)>0;
    }

    public static JsonValue ceiling(JsonValue part) {
        JsonValue best = null;
        if (part.has("fixtures")) for (var wall : part.get("fixtures")) {
            if (!supports(wall) || wall.getFloat("height") >= wall.getFloat("width")) continue;
            if (best == null || wall.getFloat("offset_y",0) > best.getFloat("offset_y",0)) best = wall;
        }
        return best;
    }

    public static float length(JsonValue wall) {
        return Math.max(wall.getFloat("width"),wall.getFloat("height"));
    }

    public static JsonValue install(JsonValue wall, float opening) {
        if (!supports(wall) || !(opening > 0 && opening <= length(wall)-2))
            throw new IllegalArgumentException("Choose an opening smaller than the wall");
        var part = wall.parent.parent;
        var node = SubmarineEdits.ancestor(part,"nodes");
        boolean horizontal = wall.getFloat("width") >= wall.getFloat("height");
        float axis = wall.getFloat("rotation",0) + (horizontal ? 0 : 90);
        float rotation = part.getFloat("rotation",0);
        float side = (length(wall)-opening)/2;
        var local = new Vector2(wall.getFloat("offset_x"),wall.getFloat("offset_y"));
        var position = local.cpy().rotateDeg(rotation).add(part.getFloat("offset_x",0),part.getFloat("offset_y",0));
        var panel = new FixtureDataBlueprint();
        panel.width = opening;
        panel.height = Math.min(wall.getFloat("width"),wall.getFloat("height"));
        panel.offsetX = position.x;
        panel.offsetY = position.y;
        panel.rotation = axis + rotation;
        panel.categoryBit = VEHICLE.bit();
        panel.maskBit = VEHICLE_PASSENGER.bit();
        panel.friction = wall.getFloat("friction",0);
        var sensor = new FixtureDataBlueprint();
        sensor.width = opening+8;
        sensor.height = panel.height+48;
        sensor.offsetX = position.x;
        sensor.offsetY = position.y;
        sensor.rotation = panel.rotation;
        sensor.isSensor = true;
        sensor.categoryBit = INTERACTABLE.bit();
        sensor.maskBit = INTERACTABLE_TRIGGERER.bit();
        var door = new VehicleDoor("door_"+UUID.randomUUID().toString().substring(0,8),
            panel.toFixtureData(0,0), sensor.toFixtureData(0,0), 3f,false);
        door.mountPartId = part.getInt("id");
        var data = SaveDataJson.toTree(door.toSaveData());
        var other = new JsonReader().parse(wall.toJson(JsonWriter.OutputType.json));
        var shift = new Vector2((side+opening)/2,0).rotateDeg(axis);
        String dimension = horizontal ? "width" : "height";
        wall.get(dimension).set((double)side,null);
        other.get(dimension).set((double)side,null);
        wall.get("offset_x").set(local.x-shift.x,null);
        wall.get("offset_y").set(local.y-shift.y,null);
        other.get("offset_x").set(local.x+shift.x,null);
        other.get("offset_y").set(local.y+shift.y,null);
        SubmarineEdits.append(part,"fixtures",other);
        return SubmarineEdits.append(node,"component_list",data);
    }
}
