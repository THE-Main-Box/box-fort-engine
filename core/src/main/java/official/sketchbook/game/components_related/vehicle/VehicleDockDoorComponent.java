package official.sketchbook.game.components_related.vehicle;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.components.objects.TangibleSwitchComponent;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;
import official.sketchbook.game.util.enumerators.ObjectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class VehicleDockDoorComponent extends VehicleDockComponent {

    public static final String TYPE_KEY = "vehicle_dock_door";

    private VehicleDoor door;

    private FixtureData doorFixData;
    private FixtureData doorTriggerFixData;
    private float doorCloseTime;

    // Fixtures do corredor: superior e inferior.
    private FixtureData corridorTopFixData;
    private FixtureData corridorBottomFixData;

    // Fixtures físicas geradas para o corredor.
    private final List<Fixture> corridorFixList = new ArrayList<>();

    // Controla exclusivamente as duas fixtures do corredor.
    private TangibleSwitchComponent corridorTangible;


    public VehicleDockDoorComponent(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData,
        Vector2 localOrientation,
        List<Vector2> weldPoints,
        FixtureData doorFixData,
        FixtureData doorTriggerFixData,
        float doorCloseTime,
        FixtureData corridorTopFixData,
        FixtureData corridorBottomFixData
    ) {
        super(
            id,
            fixData,
            triggerFixData,
            localOrientation,
            weldPoints
        );

        this.doorFixData = doorFixData;
        this.doorTriggerFixData = doorTriggerFixData;
        this.doorCloseTime = doorCloseTime;

        this.corridorTopFixData = corridorTopFixData;
        this.corridorBottomFixData = corridorBottomFixData;
    }


    public VehicleDockDoorComponent() {
        super();
    }


    @Override
    public void attachToSection(VehicleSection section) {
        super.attachToSection(section);

        door = new VehicleDoor(
            getId() + "_door",
            doorFixData,
            doorTriggerFixData,
            doorCloseTime,
            false,
            isDocked(),
            false
        );

        door.attachToSection(section);
    }


    @Override
    public void initObject() {
        super.initObject();

        door.initObject();

        initCorridorFixtures();
    }


    private void initCorridorFixtures() {

        corridorFixList.clear();

        if (corridorTopFixData != null) {
            corridorFixList.addAll(
                BodyCreatorHelper.createFixturesFromData(
                    corridorTopFixData,
                    ownerSection.getInternalBody()
                )
            );
        }

        if (corridorBottomFixData != null) {
            corridorFixList.addAll(
                BodyCreatorHelper.createFixturesFromData(
                    corridorBottomFixData,
                    ownerSection.getInternalBody()
                )
            );
        }

        for (Fixture fix : corridorFixList) {
            fix.setUserData(
                new GameObjectTag(
                    ObjectType.VEHICLE,
                    this
                )
            );
        }

        if (!corridorFixList.isEmpty()) {

            short originalMaskBit =
                corridorTopFixData != null
                    ? corridorTopFixData.maskBit
                    : corridorBottomFixData.maskBit;

            corridorTangible =
                new TangibleSwitchComponent(
                    originalMaskBit,
                    door.open,
                    corridorFixList
                );

            corridorTangible.updateTangibleState();
        }
    }


    @Override
    protected void executeUpdate(float delta) {

        super.executeUpdate(delta);

        door.update(delta);

        if (corridorTangible != null) {
            corridorTangible.setTangible(door.open);
            corridorTangible.updateTangibleState();
        }
    }


    @Override
    protected void executePostUpdate() {
        super.executePostUpdate();

        door.postUpdate();
    }


    @Override
    public void onDocked(DockingPart other) {

        super.onDocked(other);

        door.locked = false;

        door.executeWiringInteraction();

        corridorTangible.setTangible(true);
        corridorTangible.updateTangibleState();
    }


    @Override
    public void onUndocked(DockingPart other) {

        super.onUndocked(other);

        if (door.open) {
            door.executeWiringInteraction();
        }

        door.locked = true;


        corridorTangible.setTangible(false);
        corridorTangible.updateTangibleState();
    }


    public VehicleDoor getDoor() {
        return door;
    }


    @Override
    public SaveData toSaveData() {

        SaveData data = super.toSaveData();

        data.putTypeKey(TYPE_KEY);

        data.putEmbedded(
            "door_fix_data",
            FixtureDataBlueprint.toBlueprint(doorFixData)
        );

        if (doorTriggerFixData != null) {
            data.putEmbedded(
                "door_trigger_fix_data",
                FixtureDataBlueprint.toBlueprint(doorTriggerFixData)
            );
        }

        if (corridorTopFixData != null) {
            data.putEmbedded(
                "corridor_top_fix_data",
                FixtureDataBlueprint.toBlueprint(corridorTopFixData)
            );
        }

        if (corridorBottomFixData != null) {
            data.putEmbedded(
                "corridor_bottom_fix_data",
                FixtureDataBlueprint.toBlueprint(corridorBottomFixData)
            );
        }

        data.put(
            "door_close_time",
            doorCloseTime
        );

        return data;
    }


    @Override
    public void load(SaveData data) {

        super.load(data);

        this.doorFixData =
            data.getEmbedded(
                "door_fix_data",
                FixtureDataBlueprint.class
            ).toFixtureData(0, 0);


        FixtureDataBlueprint doorTriggerBp =
            data.getEmbedded(
                "door_trigger_fix_data",
                FixtureDataBlueprint.class
            );

        this.doorTriggerFixData =
            doorTriggerBp != null
                ? doorTriggerBp.toFixtureData(0, 0)
                : null;


        FixtureDataBlueprint corridorTopBp =
            data.getEmbedded(
                "corridor_top_fix_data",
                FixtureDataBlueprint.class
            );

        this.corridorTopFixData =
            corridorTopBp != null
                ? corridorTopBp.toFixtureData(0, 0)
                : null;


        FixtureDataBlueprint corridorBottomBp =
            data.getEmbedded(
                "corridor_bottom_fix_data",
                FixtureDataBlueprint.class
            );

        this.corridorBottomFixData =
            corridorBottomBp != null
                ? corridorBottomBp.toFixtureData(0, 0)
                : null;


        this.doorCloseTime =
            data.getFloat(
                "door_close_time",
                0f
            );
    }


    @Override
    public void resolveReferences(
        Map<String, official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent> byId
    ) {
        super.resolveReferences(byId);
    }


    @Override
    public void executeDispose() {

        super.executeDispose();

        if (door != null) {
            door.executeDispose();
        }

        corridorTangible = null;
        corridorFixList.clear();
    }


    @Override
    public void nullifyReferences() {

        super.nullifyReferences();

        if (door != null) {
            door.nullifyReferences();
            door = null;
        }

        corridorTangible = null;
        corridorFixList.clear();

        doorFixData = null;
        doorTriggerFixData = null;

        corridorTopFixData = null;
        corridorBottomFixData = null;
    }
}
