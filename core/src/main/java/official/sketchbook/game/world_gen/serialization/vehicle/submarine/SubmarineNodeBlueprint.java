package official.sketchbook.game.world_gen.serialization.vehicle.submarine;

import official.sketchbook.engine.dataSavingSys.SaveField;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent;
import official.sketchbook.game.components_related.vehicle.base.VehicleComponentTypeRegistry;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.SubmarinePart;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SubmarineNodeBlueprint implements EmbeddedSaveData {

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


        return new SubmarineNode(
            physicsWorld,
            parts,
            originX + offsetX,
            originY + offsetY,
            0,
            rotation,
            false,
            false
        );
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
