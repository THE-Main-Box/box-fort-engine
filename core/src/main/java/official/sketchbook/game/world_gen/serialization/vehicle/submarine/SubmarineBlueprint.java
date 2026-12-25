package official.sketchbook.game.world_gen.serialization.vehicle.submarine;

import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.OnInstantiate;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.game.gameObject_related.vehicle.Submarine;
import official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent;
import official.sketchbook.engine.dataSavingSys.SaveField;
import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

import com.badlogic.gdx.math.Vector2;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.PhysicsConfiguration.toPixels;

@Editable(kind = Editable.Kind.BLUEPRINT, name = "Submarine")
@SaveType(SubmarineBlueprint.TYPE_KEY)
public class SubmarineBlueprint implements EmbeddedSaveData {
    @SaveField(value = "room_scope", required = false) public RoomObjectScope scope = Submarine.SCOPE;
    public static final String TYPE_KEY = "submarine_blueprint";
    @SaveField(identifier = true)
    public String tag;
    @SaveField(required = false)
    public List<PaletteColor> palette = new ArrayList<>();
    @SaveField(required = false)
    public List<SubmarineNodeBlueprint> nodes = new ArrayList<>();

    public static String fileName(String tag) {
        return tag + ".json";
    }

    public SubmarineBlueprint() {
    }

    public SubmarineBlueprint(String tag, List<SubmarineNodeBlueprint> nodes) {
        this.tag = tag;
        this.nodes = nodes;
    }

    /** Todos os offsets usam a mesma origem em pixels. */
    public List<SubmarineNode> toSubmarineNodes(
        World physicsWorld,
        float spawnX,
        float spawnY
    ) {
        List<SubmarineNode> result = new ArrayList<>(nodes.size());

        for (var node : nodes) {
            result.add(node.toSubmarineNode(physicsWorld, spawnX, spawnY));
        }
        return result;
    }

    public static SubmarineBlueprint capture(Submarine submarine) {
        var sections = submarine.getSections();
        Vector2 origin = sections.get(0).getBody().getPosition();
        var nodes = new ArrayList<SubmarineNodeBlueprint>(sections.size());
        for (SubmarineNode node : sections) {
            Vector2 position = node.getBody().getPosition();
            nodes.add(new SubmarineNodeBlueprint(node,
                toPixels(position.x - origin.x), toPixels(position.y - origin.y)));
        }
        var result = new SubmarineBlueprint(submarine.getName(), nodes);
        result.scope = submarine.roomScope;
        result.palette.addAll(submarine.palette);
        return result;
    }

    @OnInstantiate
    public Submarine instantiate(PhysicalGameObjectDataManager manager, PlayableRoom room, Vector2 spawn) {
        List<SubmarineNode> sections = toSubmarineNodes(manager.getPhysicsWorld(), spawn.x, spawn.y);
        Submarine submarine = new Submarine(tag, manager, room, sections, scope);
        submarine.palette.addAll(palette);
        for (var section : sections) section.drawing.applyPalette(palette);
        var byId = new HashMap<String, VehicleBaseComponent>();
        for (int i = 0; i < nodes.size(); i++) {
            SubmarineNode section = sections.get(i);
            nodes.get(i).attachComponentsToNode(section);
            for (var component : section.getVehicleComponentList()) {
                byId.put(component.getId(), component);
            }
        }
        // Grupos podem referenciar componentes de outros nodes.
        for (var section : sections) {
            for (var component : section.getVehicleComponentList()) {
                component.resolveReferences(byId);
            }
        }
        return submarine;
    }
}
