package official.sketchbook.game.screen_related;

import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.*;

import java.util.UUID;
import official.sketchbook.game.serialization.SaveFileLoader;
import official.sketchbook.engine.util.serialization.persistance.SaveManager;
import official.sketchbook.engine.world_gen.blueprint.room.GridChunks;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.game.util.helper.body.HullFixtures;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDoor;

import static official.sketchbook.game.util.enumerators.CollisionLayers.*;

final class SubmarineEditorData {
    private static final int PART_WIDTH = 144, PART_HEIGHT = 64, WALL_HEIGHT = 8;
    private static final int NODE_SPACING = PART_WIDTH + PART_HEIGHT + 32;

    static SubmarineBlueprint read(JsonValue root) {
        var bp = SaveMapper.document(SaveDataJson.fromTree(root),SubmarineBlueprint.class);
        if (bp.nodes.isEmpty()) throw new IllegalArgumentException("Add a node");
        var ids=new java.util.HashSet<String>();
        for (var c:bp.palette) {
            if (c.r<0 || c.r>255 || c.g<0 || c.g>255 || c.b<0 || c.b>255)
                throw new IllegalArgumentException("RGB deve estar entre 0 e 255");
        }
        for (var node : bp.nodes) {
            if (!node.exterior.isEmpty()) HullFixtures.polygons(node.exterior);
            for (var config : node.componentDataList) {
                var device=official.sketchbook.game.components_related.vehicle.base.VehicleComponentTypeRegistry.load(config);
                if (!ids.add(device.getId())) throw new IllegalArgumentException("Duplicate device ID");
            }
            if (node.partList.isEmpty()) throw new IllegalArgumentException("Missing part");
            for (var part : node.partList) {
                if (part.baseMass<=0 || part.fixtures.stream().noneMatch(f -> !f.isSensor))
                    throw new IllegalArgumentException("Missing solid wall or mass");
                for (var f : part.fixtures) {
                    if (f.isCircle ? f.radius<=0 : f.width<=0 || f.height<=0)
                        throw new IllegalArgumentException("Invalid fixture dimensions");
                }
                for (var r : part.interiors) if (r.width<=0 || r.height<=0)
                    throw new IllegalArgumentException("Invalid room");
            }
        }
        return bp;
    }

    static JsonValue node(int index) {
        var node = new SubmarineNodeBlueprint();
        node.id = "node_"+UUID.randomUUID().toString().substring(0,8);
        node.offsetX = index * NODE_SPACING;
        var corridor = part(1,0);
        corridor.baseMass = 6f;
        for (int side : new int[]{-1,1}) {
            var end = wall(0);
            end.width = WALL_HEIGHT;
            end.height = PART_HEIGHT - 2 * WALL_HEIGHT;
            end.offsetX = side*(PART_WIDTH-WALL_HEIGHT)/2f;
            corridor.fixtures.add(end);
        }
        node.partList.add(corridor);
        return SaveDataJson.toTree(node.toSaveData());
    }

    static SubmarinePartBlueprint part(int id, float x) {
        var part = new SubmarinePartBlueprint(id,"room"+id,2,0,0,0,0);
        part.offsetX = x;
        part.fixtures.add(wall(-(PART_HEIGHT-WALL_HEIGHT)/2f));
        part.fixtures.add(wall((PART_HEIGHT-WALL_HEIGHT)/2f));
        return part;
    }

    static FixtureDataBlueprint wall(float y) {
        var wall = new FixtureDataBlueprint();
        wall.offsetY = y;
        wall.width = PART_WIDTH;
        wall.height = WALL_HEIGHT;
        wall.friction = 1;
        wall.categoryBit = VEHICLE.bit();
        wall.maskBit = VEHICLE_PASSENGER.bit();
        return wall;
    }

    private static JsonValue door() {
        var solid = wall(0);
        solid.width = WALL_HEIGHT;
        solid.height = PART_HEIGHT-2*WALL_HEIGHT;
        var trigger = wall(0);
        trigger.width = 40;
        trigger.height = solid.height;
        trigger.isSensor = true;
        trigger.categoryBit = INTERACTABLE.bit();
        trigger.maskBit = INTERACTABLE_TRIGGERER.bit();
        return SaveDataJson.toTree(new VehicleDoor("door_"+UUID.randomUUID(),solid.toFixtureData(0,0),
            trigger.toFixtureData(0,0),3f,false).toSaveData());
    }

    // O fundo serve de guia. Só a camada de imagens é gravada.
    private static JsonValue terrain() {
        var world=SaveFileLoader.readWorld(new SaveManager());
        var root=new JsonValue(JsonValue.ValueType.object);
        root.addChild("__type",new JsonValue("terrain"));
        root.addChild("room_id",new JsonValue(world.id));
        root.addChild("tag",new JsonValue("Terreno "+world.id));
        root.addChild("path",new JsonValue(SerializationPaths.Blueprints.TERRAIN+world.id+".json"));
        var nodes=new JsonValue(JsonValue.ValueType.array);
        var node=new JsonValue(JsonValue.ValueType.object);
        node.addChild("images",new JsonValue(JsonValue.ValueType.array));
        nodes.addChild(node);
        root.addChild("nodes",nodes);
        var preview=new JsonValue(JsonValue.ValueType.array);
        var grid=world.grid.decompress();
        int size=world.tileSize;
        for (int z=0;z<grid.length;z++) {
            int style=world.styles[z];
            if (world.generators.stream().noneMatch(g->"structure".equals(g.getTypeKey())
                && g.getInt("style",-1)==style)) continue;
            for (var rect:GridChunks.clusters(grid[z])) {
                var r=new JsonValue(JsonValue.ValueType.object);
                r.addChild("offset_x",new JsonValue((rect.x+rect.width*.5)*size));
                r.addChild("offset_y",new JsonValue((rect.y+rect.height*.5)*size));
                r.addChild("width",new JsonValue(rect.width*size));
                r.addChild("height",new JsonValue(rect.height*size));
                preview.addChild(r);
            }
        }
        root.addChild("preview",preview);
        return root;
    }

    static JsonValue create(String type, int index) {
        return switch (type) {
            case "terrain" -> terrain();
            case "door" -> door();
            case "node" -> node(index);
            case "part" -> SaveDataJson.toTree(part(index, (index-1)*PART_WIDTH).toSaveData());
            case "wall" -> SaveDataJson.toTree(wall(0).toSaveData());
            default -> {
                var bp = new SubmarineBlueprint();
                bp.tag = "submarine_"+index;
                var root = SaveDataJson.toTree(SaveMapper.document(bp));
                root.get("nodes").addChild(node(0));
                yield root;
            }
        };
    }
}
