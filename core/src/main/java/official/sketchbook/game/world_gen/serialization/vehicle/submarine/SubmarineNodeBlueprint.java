package official.sketchbook.game.world_gen.serialization.vehicle.submarine;

import official.sketchbook.engine.dataSavingSys.Editable;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.engine.dataSavingSys.SaveField;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent;
import official.sketchbook.game.components_related.vehicle.base.VehicleComponentTypeRegistry;
import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleLever;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDockDoorComponent;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDoor;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.SubmarinePart;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Editable(kind = Editable.Kind.EMBEDDED, name = "Node")
public class SubmarineNodeBlueprint implements EmbeddedSaveData {

    @SaveField(required = false, identifier = true) public String id;
    @SaveField(required = false) public List<SaveData> images = new ArrayList<>();
    @SaveField(required = false) public SaveData colors = new SaveData();
    @SaveField(required = false) public List<Vector2> exterior = new ArrayList<>();

    @SaveField(value = "offset_x", required = false) public float offsetX;
    @SaveField(value = "offset_y", required = false) public float offsetY;
    @SaveField(required = false) public float rotation;

    @SaveField(value = "part_list", required = false)
    public List<SubmarinePartBlueprint> partList = new ArrayList<>();

    // Cada componente carrega seu próprio __type. Só criamos instâncias após a construção dos corpos.
    @SaveField(value = "component_list", required = false)
    public List<SaveData> componentDataList = new ArrayList<>();

    @SaveField(value = "wiring", required = false)
    public SaveData wiringData = new SaveData();

    public SubmarineNodeBlueprint() {
    }

    public SubmarineNodeBlueprint(SubmarineNode node, float relativeOffsetX, float relativeOffsetY) {
        this.id = node.blueprintId;
        this.colors = node.drawing.colors;
        if (node.drawing.images!=null)
            for (var image:node.drawing.images) images.add(SaveDataJson.fromTree(image));
        for (var vertex : node.exterior) exterior.add(vertex.cpy());
        this.offsetX = relativeOffsetX;
        this.offsetY = relativeOffsetY;
        this.rotation = node.getBody().getAngle() * MathUtils.radiansToDegrees;

        List<SubmarinePart> parts = node.getPhysicalParts();
        for (int i = 0; i < parts.size(); i++) {
            SubmarinePart part = parts.get(i);
            this.partList.add(SubmarinePartBlueprint.capture(part));
        }

        List<VehicleBaseComponent> components = node.getVehicleComponentList();
        for (int i = 0; i < components.size(); i++) {
            this.componentDataList.add(components.get(i).toSaveData());
        }

        this.wiringData = node.getWiringTriggerManagerC().toSaveData();
    }

    public SubmarineNode toSubmarineNode(
        World physicsWorld,
        float originX,
        float originY
    ) {
        List<SubmarinePart> parts = new ArrayList<>(partList.size());
        for (int i = 0; i < partList.size(); i++) {
            parts.add(partList.get(i).toSubmarinePart());
        }


        var node = new SubmarineNode(
            physicsWorld,
            parts,
            originX + offsetX,
            originY + offsetY,
            0,
            rotation,
            false,
            false
        );
        node.blueprintId = id;
        for (var vertex : exterior) node.exterior.add(vertex.cpy());
        node.drawing.build(SaveDataJson.toTree(toSaveData()));
        return node;
    }

    public void attachComponentsToNode(SubmarineNode node) {
        if (rotation != 0) {
            float radians = rotation * MathUtils.degreesToRadians;
            node.getTransform().rotation.z = rotation;
            node.getBody().setTransform(node.getBody().getPosition(), radians);
            node.getInternalBody().setTransform(node.getInternalBody().getPosition(), radians);
        }
        Map<String, VehicleBaseComponent> byId = new HashMap<>();

        for (int i = 0; i < componentDataList.size(); i++) {
            SaveData data = componentDataList.get(i);
            VehicleBaseComponent component = VehicleComponentTypeRegistry.load(data);
            component.attachToSection(node);
            component.initObject();

            node.addVehicleComponent(component);
            if (component instanceof VehicleDoor door)
                node.drawing.bindDoor(door.getId(), door::isOpen);
            else if (component instanceof VehicleDockDoorComponent dock)
                node.drawing.bindDoor(dock.getId(), dock::isDoorOpen);
            else if (component instanceof VehicleLever lever)
                node.drawing.bindLever(lever.getId(), lever::isActive);
            byId.put(component.getId(), component);
        }

        node.resolveComponentMass();

        // A fiação local depende de todos os componentes deste node.
        if (wiringData != null) {
            node.getWiringTriggerManagerC().load(wiringData);
            node.getWiringTriggerManagerC().resolveWirings(byId);
        }
    }
}
