package official.sketchbook.game.world_gen.serialization.vehicle.submarine;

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

    public float offsetX, offsetY;
    public float rotation;

    public List<SubmarinePartBlueprint> partList = new ArrayList<>();

    /**
     * SaveData cru de cada componente ? n?o d� pra usar getEmbeddedList
     * com uma Class<T> fixa aqui porque a lista � heterog?nea (porta,
     * motor, controller...). Cada bloco j� carrega sua pr?pria type key
     * (via putTypeKey/getTypeKey), e � essa key que resolve, no momento
     * de reconstruir, qual VehicleBaseComponent concreto instanciar via
     * VehicleComponentTypeRegistry. O node nunca v? SaveData ? s� recebe
     * VehicleBaseComponent j� prontos.
     */
    public List<SaveData> componentDataList = new ArrayList<>();

    /**
     * SaveData cru do WiringTriggererManagementComponent do node ?
     * s� ids, nada resolvido ainda. Resolvido em attachComponentsToNode,
     * ap?s todos os componentes j? terem sido anexados (mesma raz?o de
     * sempre: n?o d? pra resolver id->inst?ncia antes de tudo existir).
     */
    public SaveData wiringData;

    public SubmarineNodeBlueprint() {
    }

    public SubmarineNodeBlueprint(SubmarineNode node, float relativeOffsetX, float relativeOffsetY) {
        this.offsetX = relativeOffsetX;
        this.offsetY = relativeOffsetY;
        this.rotation = node.getBody().getAngle() * MathUtils.radiansToDegrees;

        List<SubmarinePart> parts = node.getPhysicalParts();
        for (int i = 0; i < parts.size(); i++) {
            SubmarinePart part = parts.get(i);
            this.partList.add(new SubmarinePartBlueprint(part, part.getCenterX(), part.getCenterY()));
        }

        List<VehicleBaseComponent> components = node.getVehicleComponentList();
        for (int i = 0; i < components.size(); i++) {
            this.componentDataList.add(components.get(i).toSaveData());
        }

        this.wiringData = node.getWiringTriggerManagerC().toSaveData();
    }

    @Override
    public SaveData toSaveData() {
        return new SaveData()
            .put("offset_x", offsetX)
            .put("offset_y", offsetY)
            .putEmbeddedList("part_list", partList)
            .putList("component_list", componentDataList) // j� s�o SaveData prontos ? sem convers�o
            .put("wiring", wiringData);
    }

    @Override
    public void load(SaveData data) {
        this.offsetX = data.getFloat("offset_x", 0);
        this.offsetY = data.getFloat("offset_y", 0);
        this.partList = data.getEmbeddedList("part_list", SubmarinePartBlueprint.class);
        this.componentDataList = data.getList("component_list");
        this.wiringData = data.getSaveData("wiring"); // nunca null ? getSaveData devolve SaveData vazio se ausente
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

    // SubmarineNodeBlueprint
    public void attachComponentsToNode(SubmarineNode node) {
        Map<String, VehicleBaseComponent> byId = new HashMap<>();

        for (int i = 0; i < componentDataList.size(); i++) {
            SaveData data = componentDataList.get(i);
            String typeKey = data.getTypeKey();

            VehicleBaseComponent component = VehicleComponentTypeRegistry.GLOBAL.create(typeKey);
            component.load(data);
            component.attachToSection(node);
            component.initObject();

            node.addVehicleComponent(component);
            byId.put(component.getId(), component);
        }

        // s? agora, com TODOS os componentes j? existindo e indexados,
        // religamos o wiring de fato
        if (wiringData != null) {
            node.getWiringTriggerManagerC().load(wiringData);
            node.getWiringTriggerManagerC().resolveWirings(byId);
        }
    }
}
