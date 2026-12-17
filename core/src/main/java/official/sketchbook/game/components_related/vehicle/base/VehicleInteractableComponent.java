package official.sketchbook.game.components_related.vehicle.base;

import official.sketchbook.engine.dataSavingSys.SaveField;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.components_related.interfaces.interaction.InteractableObjectII;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.game.util.enumerators.VehicleComponentType;

import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.PhysicsConfiguration.toMeters;


public abstract class VehicleInteractableComponent extends VehicleBaseComponent implements InteractableObjectII {
    /// Dados da fixture
    @SaveField(value = "trigger_fix_data", required = false)
    public FixtureData triggerFixData;
    @SaveField(value = "fix_data", required = false)
    public FixtureData fixData;

    /// Lista de fixtures do objeto
    public List<Fixture> fixList = new ArrayList<>();

    /// Buffer de dados relacionados à Transform
    protected Vector2
        buffedDimensionsInMeters = new Vector2(),
        buffedPosInMeters = new Vector2();

    public VehicleInteractableComponent(
        String id,
        VehicleComponentType type,
        FixtureData fixData,
        FixtureData triggerFixData
    ) {
        super(id, type);

        this.triggerFixData = triggerFixData;
        this.fixData = fixData;

    }

    public VehicleInteractableComponent() {
    }

    @Override
    public void initObject() {
        super.initObject();
        if (fixData != null) {
            initPhysicalFixtures();
            this.buffedDimensionsInMeters.set(toMeters(fixData.width), toMeters(fixData.height));
        }

        if (triggerFixData != null)
            initTriggerFixtures();
    }

    private void initPhysicalFixtures() {
        // A colisão externa deve transmitir o impulso ao casco que participa da junta.
        var body = type == VehicleComponentType.PHYSICAL_EXTERNAL
            ? ownerSection.getBody() : ownerSection.getInternalBody();
        fixList.addAll(BodyCreatorHelper.createFixturesFromData(fixData, body));
        for (Fixture fix : fixList) {
            fix.setUserData(new GameObjectTag(ObjectType.VEHICLE, this));
        }
    }

    private void initTriggerFixtures() {
        List<Fixture> triggerFixList = BodyCreatorHelper.createFixturesFromData(
            triggerFixData,
            ownerSection.getTriggerBody()
        );
        for (Fixture fix : triggerFixList) {
            fix.setUserData(new GameObjectTag(ObjectType.INTERACTABLE, this));
        }
    }

    public Vector2 getCoordinatesInMeters() {
        buffedPosInMeters.set(ownerSection.getBody().getPosition());

        buffedPosInMeters.x += toMeters(triggerFixData.globalOffsetX + triggerFixData.offsetX);
        buffedPosInMeters.y += toMeters(triggerFixData.globalOffsetY + triggerFixData.offsetY);

        return buffedPosInMeters;
    }

    @Override
    public FixtureData getTriggerFixData() {
        return triggerFixData;
    }

    @Override
    public void executeDispose() {
        super.executeDispose();

        fixList.clear();
    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
        triggerFixData = null;

        fixData = null;
        fixList = null;

        buffedPosInMeters = null;
        buffedDimensionsInMeters = null;
    }
}
