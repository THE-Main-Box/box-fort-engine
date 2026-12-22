package official.sketchbook.game.serialization.editor;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonWriter;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.engine.world_gen.blueprint.embedded.InteriorBlueprint;
import official.sketchbook.game.components_related.interfaces.interaction.WireInput;
import official.sketchbook.game.components_related.interfaces.interaction.WiringTriggerer;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarineBlueprint;
import official.sketchbook.game.components_related.vehicle.base.VehicleComponentTypeRegistry;
import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleControllerComponent;
import official.sketchbook.game.components_related.vehicle.pieces.physical.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.UUID;
import java.util.List;
import official.sketchbook.game.util.helper.body.HullFixtures;

import static official.sketchbook.PhysicsConfiguration.toMeters;
import static official.sketchbook.game.util.enumerators.CollisionLayers.*;

public final class SubmarineEdits {
    private SubmarineEdits() {}

    public static void validateConnections(SubmarineBlueprint submarine) {
        var ids = new HashMap<String,Class<?>>();
        for (var node : submarine.nodes) {
            var local = new HashMap<String,Class<?>>();
            for (var data : node.componentDataList) {
                var type = VehicleComponentTypeRegistry.modelFor(data.getTypeKey());
                if (type == null) continue;
                var id = VehicleComponentTypeRegistry.load(data).getId();
                if (id == null || id.isBlank() || ids.putIfAbsent(id,type) != null) throw new IllegalArgumentException("Invalid or duplicate ID: " + id);
                local.put(id,type);
            }
            for (var wire : node.wiringData.getList("wirings")) {
                String source = wire.getString("triggerer_id","");
                if (!WiringTriggerer.class.isAssignableFrom(local.getOrDefault(source,Void.class)))
                    throw new IllegalArgumentException("Invalid trigger: " + source);
                var targets = wire.getStringList("target_ids");
                for (var id : wire.getStringList("door_target_ids"))
                    if (!targets.contains(id) || local.get(id) != VehicleDockDoorComponent.class)
                        throw new IllegalArgumentException("Invalid dock door: " + id);
                var inputs = wire.getSaveData("inputs");
                for (var id : targets) {
                    var ports = WireInput.ports(local.get(id));
                    String input = inputs.getString(id,null);
                    if (source.equals(id) || ports.isEmpty() || input != null && !ports.contains(WireInput.valueOf(input)))
                        throw new IllegalArgumentException("Invalid wire target: " + id);
                }
            }
        }
        for (var node : submarine.nodes) for (var component : node.componentDataList)
            for (var group : component.getList("groups")) for (var id : group.getStringList("target_ids")) {
                if (!ids.containsKey(id)) throw new IllegalArgumentException("Unknown group target: " + id);
                if (ids.get(id) == VehicleBallastTankComponent.class) {
                    var config = group.getSaveData("configs").getSaveDataOrNull(id);
                    if (config != null) VehicleBallastTankComponent.BallastConfig.read(config);
                }
            }
    }

    public static JsonValue ancestor(JsonValue value, String list) {
        for (var v = value; v != null && v.parent != null; v = v.parent)
            if (list.equals(v.parent.name)) return v;
        return null;
    }

    public static JsonValue append(JsonValue owner, String key, JsonValue value) {
        if (!owner.has(key)) owner.addChild(key, new JsonValue(JsonValue.ValueType.array));
        owner.get(key).addChild(value);
        return value;
    }

    public static JsonValue node(JsonValue submarine) {
        var node = ObjectFactory.hullNode();
        int index = submarine.has("nodes") ? submarine.get("nodes").size : 0;
        // A remoção de um node intermediário pode deixar a próxima posição ocupada.
        var occupied = new HashSet<Float>();
        if (submarine.has("nodes")) for (var existing : submarine.get("nodes"))
            occupied.add(existing.getFloat("offset_x",0));
        while (occupied.contains(index * 160f)) index++;
        node.offsetX = index * 160;
        node.id = "node_" + UUID.randomUUID().toString().substring(0,8);
        return append(submarine, "nodes", SaveDataJson.toTree(node.toSaveData()));
    }

    public static JsonValue splitEdge(JsonValue vertex) {
        var hull = vertex.parent;
        var end = vertex.next == null ? hull.child : vertex.next;
        return insertVertex(vertex, (vertex.getFloat("x")+end.getFloat("x"))/2,
            (vertex.getFloat("y")+end.getFloat("y"))/2);
    }

    private static JsonValue point(float x, float y) {
        var value = new JsonValue(JsonValue.ValueType.object);
        value.addChild("x", new JsonValue((double)x));
        value.addChild("y", new JsonValue((double)y));
        return value;
    }

    public static JsonValue replaceHull(JsonValue node, List<Vector2> vertices) {
        HullFixtures.polygons(vertices);
        var hull = new JsonValue(JsonValue.ValueType.array);
        for (var v : vertices) hull.addChild(point(v.x, v.y));
        if (node.has("exterior")) node.get("exterior").remove();
        node.addChild("exterior", hull);
        return hull;
    }

    public static JsonValue removeVertex(JsonValue vertex) {
        var hull = vertex.parent;
        if (hull.size <= 3) return vertex;
        var next = vertex.next == null ? hull.child : vertex.next;
        vertex.remove();
        return next;
    }

    public static JsonValue insertVertex(JsonValue vertex, float x, float y) {
        var hull = vertex.parent;
        var middle = point(x, y);
        if (vertex.next == null) {
            hull.addChild(middle);
            return middle;
        }
        middle.parent = hull;
        middle.next = vertex.next;
        middle.prev = vertex;
        middle.next.prev = middle;
        vertex.next = middle;
        hull.size++;
        return middle;
    }

    public static JsonValue part(JsonValue node) {
        var part = ObjectFactory.corridor();
        if (node.has("part_list")) for (var other : node.get("part_list"))
            part.id = Math.max(part.id, other.getInt("id")+1);
        part.tag = "part_" + part.id;
        part.offsetX = (part.id-1)*120;
        return append(node, "part_list", SaveDataJson.toTree(part.toSaveData()));
    }

    private static FixtureDataBlueprint box(float x, float w, float h, short category, short mask, boolean sensor) {
        var data = new FixtureDataBlueprint();
        data.offsetX = x;
        data.width = w;
        data.height = h;
        data.categoryBit = category;
        data.maskBit = mask;
        data.isSensor = sensor;
        return data;
    }

    public static JsonValue interior(JsonValue part) {
        var interior = new InteriorBlueprint();
        interior.width = 116;
        interior.height = 40;
        return append(part, "interiors", SaveDataJson.toTree(interior.toSaveData()));
    }

    public static JsonValue wall(JsonValue part) {
        var wall = box(0, 8, 40, VEHICLE.bit(), VEHICLE_PASSENGER.bit(), false);
        return append(part, "fixtures", SaveDataJson.toTree(wall.toSaveData()));
    }

    private static FixtureData trigger(float x) {
        return box(x, 32, 40, INTERACTABLE.bit(), INTERACTABLE_TRIGGERER.bit(), true).toFixtureData(0,0);
    }

    public static JsonValue removeNode(JsonValue node) {
        var nodes = node.parent;
        var next = node.next != null ? node.next : node.prev;
        node.remove();
        if (node.has("component_list")) for (var component : node.get("component_list"))
            disconnectComponent(nodes,component.getString("id"));
        return next != null ? next : nodes.parent;
    }

    public static JsonValue removeComponent(JsonValue component) {
        var components = component.parent;
        var nodes = components.parent.parent;
        var id = component.getString("id");
        component.remove();
        disconnectComponent(nodes,id);
        return components;
    }

    private static void disconnectComponent(JsonValue nodes, String id) {
        for (var node : nodes) {
            if (node.has("wiring")) disconnect(node.get("wiring").get("wirings"), id);
            if (node.has("component_list")) for (var other : node.get("component_list"))
                disconnect(other.get("groups"), id);
        }
    }

    private static void disconnect(JsonValue links, String id) {
        if (links == null) return;
        for (var link = links.child; link != null;) {
            var next = link.next;
            if (id.equals(link.getString("triggerer_id", null))) link.remove();
            else disconnectTarget(link,id);
            link = next;
        }
    }

    // Distribui os marcadores novos sem deslocar as peças já posicionadas.
    private static float freeOffset(JsonValue node, String type) {
        var components = node.get("component_list");
        boolean dock = type.equals(VehicleDockDoorComponent.TYPE_KEY) || type.equals(VehicleDockComponent.TYPE_KEY);
        boolean ladder = type.equals("vehicle_ladder");
        float x = dock ? 60 : 0;
        if (components == null) return x;
        for (int i = 0; ; i++) {
            boolean occupied = false;
            for (var other : components) {
                if (ladder && !type.equals(other.getString("__type",""))) continue;
                var origin = origin(other);
                if (Math.abs(origin.getFloat("offset_x",0)-x) < 12 && (ladder || Math.abs(origin.getFloat("offset_y",0)) < 12)) {
                    occupied = true;
                    break;
                }
            }
            if (!occupied) return x;
            x = dock ? x+16 : (i%2 == 0 ? 1 : -1) * (i/2+1) * 16;
        }
    }

    private static String newId(String type) {
        return type + "_" + UUID.randomUUID().toString().substring(0,8);
    }

    public static JsonValue component(JsonValue node, String type) {
        String id = newId(type);
        float x = freeOffset(node,type);
        var door = box(x, 6, 40, VEHICLE.bit(), VEHICLE_PASSENGER.bit(), false).toFixtureData(0,0);
        var dock = box(x, 2.5f, 60, VEHICLE.bit(), VEHICLE.bit(), false).toFixtureData(0,0);
        var sensor = box(x, 22, 60, DOCK.bit(), DOCK.bit(), true).toFixtureData(0,0);
        var direction = new Vector2(1,0);
        var weld = new ArrayList<Vector2>();
        for (float y : new float[]{0,25,-25}) weld.add(new Vector2(toMeters(x+1.25f),toMeters(y)));
        SaveData data = switch (type) {
            case VehicleControllerComponent.TYPE_KEY -> new VehicleControllerComponent(id, null, trigger(x)).toSaveData();
            case VehicleDoor.TYPE_KEY -> new VehicleDoor(id, door, trigger(x), 3f, false).toSaveData();
            case VehicleEngineComponent.TYPE_KEY -> new VehicleEngineComponent(id,1,0,x,0,120,-1,1,1,1,false,false).toSaveData();
            case VehicleDockComponent.TYPE_KEY -> new VehicleDockComponent(id, dock, sensor, direction, weld).toSaveData();
            case VehicleDockDoorComponent.TYPE_KEY -> new VehicleDockDoorComponent(id, dock, sensor, direction, weld,
                door, trigger(x), 3,20,10,60,5,VEHICLE.bit(),VEHICLE_PASSENGER.bit()).toSaveData();
            case "vehicle_ladder" -> {
                var ladder = box(x,16,72,INTERACTABLE.bit(),INTERACTABLE_TRIGGERER.bit(),true);
                ladder.offsetY = 16;
                yield new SaveData().putTypeKey(type).put("id",id).put("trigger_fix_data",ladder.toSaveData());
            }
            case "vehicle_button", "vehicle_lever" -> {
                var control = new SaveData().putTypeKey(type).put("id", id)
                    .put("trigger_fix_data", FixtureDataBlueprint.toBlueprint(trigger(x)).toSaveData());
                yield type.equals("vehicle_button") ? control : control.put("active",false);
            }
            case VehicleBallastTankComponent.TYPE_KEY -> new SaveData().putTypeKey(type).put("id", id)
                .put("offset_x",x).put("offset_y",0f).put("capacity_kg",50f).put("fill_ratio",0f)
                .put("flow_kg_s",VehicleBallastTankComponent.DEFAULT_FLOW_KG_S);
            default -> throw new IllegalArgumentException(type);
        };
        VehicleComponentTypeRegistry.load(data);
        return append(node, "component_list", SaveDataJson.toTree(data));
    }

    public static List<WireInput> inputs(JsonValue target) {
        return WireInput.ports(VehicleComponentTypeRegistry.modelFor(target.getString("__type","")));
    }

    public static WireInput connectedInput(JsonValue trigger, JsonValue target) {
        String id = target.getString("id");
        var wire = connection(trigger.parent.parent, trigger.getString("id"), id);
        if (wire == null) return null;
        if (wire.has("inputs") && wire.get("inputs").has(id)) return WireInput.valueOf(wire.get("inputs").getString(id));
        if (wire.has("door_target_ids"))
            for (var door : wire.get("door_target_ids")) if (id.equals(door.asString())) return WireInput.DOOR;
        var ports = inputs(target);
        return ports.isEmpty() ? null : ports.get(0);
    }

    public static void connect(JsonValue trigger, JsonValue target, WireInput input) {
        var ports = inputs(target);
        var type = VehicleComponentTypeRegistry.modelFor(trigger.getString("__type",""));
        if (trigger == target || trigger.parent != target.parent || type == null ||
            !WiringTriggerer.class.isAssignableFrom(type) || input != null && !ports.contains(input))
            throw new IllegalArgumentException("Incompatible cable");
        var node = trigger.parent.parent;
        String source = trigger.getString("id"), id = target.getString("id");
        var old = connection(node,source,id);
        if (old != null) disconnectTarget(old,id);
        if (input == null) return;
        var link = wire(node,source,id);
        if (!link.has("inputs")) link.addChild("inputs",new JsonValue(JsonValue.ValueType.object));
        link.get("inputs").addChild(id,new JsonValue(input.name()));
    }

    public static JsonValue connection(JsonValue node, String source, String target) {
        var wiring = node.get("wiring");
        if (wiring != null && wiring.has("wirings")) for (var wire : wiring.get("wirings"))
            if (source.equals(wire.getString("triggerer_id")) && hasTarget(wire,target)) return wire;
        return null;
    }

    public static void disconnectTarget(JsonValue link, String id) {
        var targets = link.get("target_ids");
        if (targets == null) return;
        int before = targets.size;
        for (int i = before-1; i >= 0; i--)
            if (id.equals(targets.getString(i))) targets.remove(i);
        if (link.has("inputs")) link.get("inputs").remove(id);
        var doors = link.get("door_target_ids");
        if (doors != null) for (int j = doors.size-1; j >= 0; j--)
            if (id.equals(doors.getString(j))) doors.remove(j);
        var configs = link.get("configs");
        if (configs != null && configs.has(id)) configs.get(id).remove();
        if (before > 0 && targets.size == 0) link.remove();
    }

    private static JsonValue wire(JsonValue node, String source, String target) {
        if (!node.has("wiring")) node.addChild("wiring", new JsonValue(JsonValue.ValueType.object));
        var wiring = node.get("wiring");
        if (wiring.has("wirings")) for (var wire : wiring.get("wirings")) {
            if (!wire.getString("triggerer_id").equals(source)) continue;
            if (wire.has("target_ids")) for (var id : wire.get("target_ids")) if (id.asString().equals(target)) return wire;
            append(wire, "target_ids", new JsonValue(target));
            return wire;
        }
        var wire = new JsonValue(JsonValue.ValueType.object);
        wire.addChild("triggerer_id",new JsonValue(source));
        append(wire,"target_ids",new JsonValue(target));
        return append(wiring,"wirings",wire);
    }

    public static JsonValue group(JsonValue controller, JsonValue target) {
        return group(controller,target,"control",true);
    }

    public static boolean isController(JsonValue value) {
        return value != null && VehicleControllerComponent.TYPE_KEY.equals(value.getString("__type", ""));
    }

    public static boolean isGroup(JsonValue value) {
        return value != null && value.parent != null && "groups".equals(value.parent.name)
            && isController(value.parent.parent);
    }

    private static String groupName(JsonValue controller, String baseName) {
        if (!isController(controller)) throw new IllegalArgumentException("Select a controller");
        var names = new HashSet<String>();
        if (controller.has("groups")) for (var existing : controller.get("groups"))
            names.add(existing.getString("name",""));
        String name = baseName;
        for (int n = 2; names.contains(name); n++) name = baseName + "_" + n;
        return name;
    }

    public static JsonValue origin(JsonValue component) {
        return component.has("trigger_fix_data") ? component.get("trigger_fix_data") : component;
    }

    public static float copyOffset(JsonValue copy) {
        var point = origin(copy);
        float x = point.getFloat("offset_x",0), y = point.getFloat("offset_y",0);
        var occupied = new HashSet<Integer>();
        for (var component : copy.parent) {
            var other = origin(component);
            if (Math.abs(other.getFloat("offset_y",0)-y) < 8)
                occupied.add(Math.round((other.getFloat("offset_x",0)-x)/16));
        }
        int slot = 1;
        while (occupied.contains(slot)) slot++;
        return slot*16f;
    }

    public static JsonValue duplicate(JsonValue source) {
        var copy = new JsonReader().parse(source.toJson(JsonWriter.OutputType.json));
        if (isGroup(source)) {
            var controller = source.parent.parent;
            copy.get("name").set(groupName(controller,source.getString("name") + "_copy"));
            return append(controller,"groups",copy);
        }
        if (!"component_list".equals(source.parent.name)) throw new IllegalArgumentException("Select a component or group");
        copy.get("id").set(newId(source.getString("__type")));
        return append(source.parent.parent,"component_list",copy);
    }

    public static JsonValue createGroup(JsonValue controller, String baseName) {
        String name = groupName(controller,baseName);
        var group = new JsonValue(JsonValue.ValueType.object);
        group.addChild("name", new JsonValue(name));
        group.addChild("target_ids", new JsonValue(JsonValue.ValueType.array));
        group.addChild("configs", new JsonValue(JsonValue.ValueType.object));
        return append(controller,"groups",group);
    }

    public static JsonValue removeGroup(JsonValue group) {
        if (!isGroup(group)) throw new IllegalArgumentException("Select a command group");
        var groups = group.parent;
        group.remove();
        return groups;
    }

    public static JsonValue group(JsonValue controller, JsonValue target, String action, boolean enabled) {
        var group = createGroup(controller, action + "_" + target.getString("id"));
        return addTarget(group,target,action,enabled);
    }

    public static boolean hasTarget(JsonValue group, String id) {
        if (group.has("target_ids")) for (var target : group.get("target_ids"))
            if (id.equals(target.asString())) return true;
        return false;
    }

    public static JsonValue addTarget(JsonValue group, JsonValue target, String action, boolean enabled) {
        if (!isGroup(group)) throw new IllegalArgumentException("Select a command group");
        String id = target.getString("id");
        if (hasTarget(group,id)) throw new IllegalArgumentException("Target already in group");
        var config = new SaveData();
        String type = target.getString("__type");
        if (VehicleEngineComponent.TYPE_KEY.equals(type)) config.put("power",1f).put("active",true);
        else if (VehicleBallastTankComponent.TYPE_KEY.equals(type))
            config = new VehicleBallastTankComponent.BallastConfig(1).save();
        else if (action.equals("dock") || action.equals("undock")) config.put("dock_enabled",true).put("docked",enabled);
        else config.put("dock_enabled", enabled);
        if (!group.has("configs")) group.addChild("configs", new JsonValue(JsonValue.ValueType.object));
        var configs = group.get("configs");
        if (!configs.has(id)) configs.addChild(id, SaveDataJson.toTree(config));
        append(group, "target_ids", new JsonValue(id));
        return group;
    }
}
