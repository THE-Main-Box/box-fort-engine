package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.JsonValue;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.game.components_related.interfaces.interaction.*;
import official.sketchbook.game.components_related.vehicle.base.VehicleComponentTypeRegistry;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDockComponent;
import official.sketchbook.game.serialization.editor.SubmarineEdits;
import official.sketchbook.game.serialization.editor.WallDoor;

import java.util.Map;
import java.util.function.Consumer;

final class SubmarinePartsWindow extends EditorPopup {
    private final JsonValue submarine;
    private final Consumer<JsonValue> added;

    SubmarinePartsWindow(Skin skin, JsonValue submarine, Consumer<JsonValue> added) {
        super("Submarine  /  Add",skin);
        this.submarine = submarine;
        this.added = added;
    }

    private void finish(JsonValue entry) {
        added.accept(entry);
        hide(null);
    }

    void chooseNode(JsonValue selected, Consumer<JsonValue> next) {
        var node = SubmarineEdits.ancestor(selected,"nodes");
        if (node != null) { next.accept(node); return; }
        if (submarine.get("nodes").size == 1) { next.accept(submarine.get("nodes").child); return; }
        clearRows();
        rows.add(label("Select a node")).row();
        int index = 0;
        if (submarine.has("nodes")) for (var candidate : submarine.get("nodes")) {
            option(candidate.getString("id","Node " + (++index)), () -> next.accept(candidate));
        }
    }

    private void choosePart(JsonValue selected, Consumer<JsonValue> next) {
        var part = SubmarineEdits.ancestor(selected,"part_list");
        if (part != null) { next.accept(part); return; }
        chooseNode(selected, node -> {
            clearRows();
            rows.add(label("Select a part")).row();
            if (node.has("part_list")) for (var item : node.get("part_list"))
                option(item.getString("tag"), () -> next.accept(item));
        });
    }

    void addMenu(JsonValue selected) {
        if (selected != null && selected.parent != null && "exterior".equals(selected.parent.name))
            option("+ Vertex after selection", () -> finish(SubmarineEdits.splitEdge(selected)));
        option("+ Node", () -> finish(SubmarineEdits.node(submarine)));
        if (submarine.has("nodes") && submarine.get("nodes").size > 0) {
            option("+ Part", () -> chooseNode(selected, node -> finish(SubmarineEdits.part(node))));
            option("+ Top door", () -> choosePart(selected, part -> doorOpening(WallDoor.ceiling(part))));
            option("+ Wall", () -> choosePart(selected, part -> finish(SubmarineEdits.wall(part))));
            option("+ Interior", () -> choosePart(selected, part -> finish(SubmarineEdits.interior(part))));
            option("Components  >", () -> components(selected));
            option("Connect  >", () -> connections(selected));
        }
    }

    private String name(JsonValue device) {
        var type = VehicleComponentTypeRegistry.modelFor(device.getString("__type",""));
        return (type == null ? "" : type.getAnnotation(Editable.class).name()+"  /  ") + device.getString("id");
    }

    void components(JsonValue selected) {
        getTitleLabel().setText("Submarine  /  Add component");
        if (submarine.get("nodes") == null || submarine.get("nodes").size == 0) { addMenu(selected); return; }
        chooseNode(selected,node -> {
            clearRows();
            rows.add(label("Add to " + nodeName(node))).row();
            VehicleComponentTypeRegistry.models().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                var spec = entry.getValue().getAnnotation(Editable.class);
                if (spec != null) option("+ " + spec.name(), () -> finish(SubmarineEdits.component(node,entry.getKey())));
            });
            option("+ Top door", () -> choosePart(node, part -> doorOpening(WallDoor.ceiling(part))));
            if (submarine.get("nodes").size>1) option("Choose another node", () -> components(null));
        });
    }

    void doorOpening(JsonValue wall) {
        if (!WallDoor.supports(wall)) {
            status.setText("Choose a rectangular wall in the hierarchy");
            return;
        }
        clearRows();
        getTitleLabel().setText("Door  /  Cut opening");
        float length = WallDoor.length(wall);
        rows.add(label("Split wall at center and install a door")).row();
        rows.add(label("Wall length  " + length + " px")).row();
        for (int width : new int[]{24,32,40,48,64,80,96}) {
            if (width <= length-2)
                option("Install door  /  " + width + " px", () -> finish(WallDoor.install(wall,width)));
        }
        if (length < 26) status.setText("Wall too short for a 24 px door");
    }

    private String nodeName(JsonValue node) {
        int index = 1;
        for (var previous=node.prev; previous!=null; previous=previous.prev) index++;
        return node.getString("id","Node "+index);
    }

    private static boolean supports(JsonValue device, Class<?> capability) {
        var type = VehicleComponentTypeRegistry.modelFor(device.getString("__type",""));
        return type != null && capability.isAssignableFrom(type);
    }

    static boolean isTrigger(JsonValue device) {
        return device != null && supports(device,WiringTriggerer.class);
    }

    void connections(JsonValue selected) {
        var trigger = SubmarineEdits.ancestor(selected,"component_list");
        if (isTrigger(trigger)) wireTargets(trigger);
        else triggers();
    }

    private void triggers() {
        clearRows();
        getTitleLabel().setText("Connect  /  Choose trigger");
        if (submarine.has("nodes")) for (var node : submarine.get("nodes")) {
            if (!node.has("component_list")) continue;
            for (var device : node.get("component_list")) {
                if (isTrigger(device)) option(nodeName(node)+"  /  "+name(device), () -> wireTargets(device));
            }
        }
        if (rows.getChildren().size == 0) status.setText("Add a trigger component first");
    }

    private void wireTargets(JsonValue trigger) {
        clearRows();
        var node = trigger.parent.parent;
        String source = trigger.getString("id");
        getTitleLabel().setText("Connect  /  Choose target");
        rows.add(label(nodeName(node)+"  /  "+name(trigger))).row();
        for (var target : node.get("component_list")) {
            if (target == trigger || !supports(target,WirableObjectII.class)) continue;
            String id = target.getString("id");
            var wire = SubmarineEdits.connection(node,source,id);
            if (wire == null) option("Connect  /  "+name(target), () -> {
                SubmarineEdits.wire(node,source,id);
                finish(trigger);
            });
            else option("Disconnect  /  "+name(target), () -> {
                SubmarineEdits.disconnectTarget(wire,id);
                finish(trigger);
            });
        }
        if (rows.getChildren().size == 1) status.setText("Add a compatible target to this node");
        option("< Choose another trigger", this::triggers);
    }

    void addTarget(JsonValue command) {
        clearRows();
        getTitleLabel().setText("Add target  /  " + command.getString("name"));
        for (var section : submarine.get("nodes")) {
            if (!section.has("component_list")) continue;
            for (var target : section.get("component_list")) {
                if (!supports(target,WiringControllableObjectII.class)
                    || SubmarineEdits.hasTarget(command,target.getString("id"))) continue;
                option(nodeName(section)+"  /  "+name(target), () -> {
                    if (supports(target,VehicleDockComponent.class)) dockCommands(command,target);
                    else finish(SubmarineEdits.addTarget(command,target,"control",true));
                });
            }
        }
        if (rows.getChildren().size == 0) status.setText("No compatible targets available");
    }

    private void dockCommands(JsonValue command, JsonValue target) {
        clearRows();
        rows.add(label("Command  /  " + target.getString("id"))).row();
        option("Dock with nearby port", () -> finish(SubmarineEdits.addTarget(command,target,"dock",true)));
        option("Undock", () -> finish(SubmarineEdits.addTarget(command,target,"undock",false)));
        option("Enable port", () -> finish(SubmarineEdits.addTarget(command,target,"enable",true)));
        option("Disable port and release", () -> finish(SubmarineEdits.addTarget(command,target,"disable",false)));
        option("< Targets", () -> addTarget(command));
    }
}
