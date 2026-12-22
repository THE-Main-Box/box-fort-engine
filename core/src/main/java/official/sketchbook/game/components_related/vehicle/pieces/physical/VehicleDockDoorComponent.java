package official.sketchbook.game.components_related.vehicle.pieces.physical;

import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.game.components_related.interfaces.interaction.ControlSignal;
import official.sketchbook.game.components_related.interfaces.interaction.WireInput;
import official.sketchbook.engine.dataSavingSys.SaveType;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;
import official.sketchbook.game.components_related.interfaces.dock.JointBreakData;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;
import official.sketchbook.game.util.enumerators.ObjectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@WireInput.Ports({WireInput.DOCK, WireInput.DOOR})
@SaveType(VehicleDockDoorComponent.TYPE_KEY)
@Editable(kind = Editable.Kind.EMBEDDED, name = "Dock door", config = VehicleDockComponent.DockConfig.class)
public class VehicleDockDoorComponent extends VehicleDockComponent {

    public static final String TYPE_KEY = "vehicle_dock_door";

    private VehicleDoor door;
    @SaveField(value = "door_open", required = false)
    private boolean doorOpen;
    @SaveField(value = "door_held", required = false)
    private boolean doorHeld;

    public boolean isDoorOpen() { return door.isOpen(); }

    @Override
    public void receiveSignal(ControlSignal signal, WireInput input) {
        if (input == WireInput.DOOR) {
            doorHeld = signal != ControlSignal.PULSE;
            setDoor(signal.apply(door.isOpen()));
        } else super.receiveSignal(signal, input);
    }

    private void setDoor(boolean open) {
        doorOpen = open;
        door.updateDoorOpenState(open);
    }

    @SaveField("door_fix_data")
    private FixtureData doorFixData;
    @SaveField(value = "door_trigger_fix_data", required = false)
    private FixtureData doorTriggerFixData;
    @SaveField(value = "door_close_time", required = false)
    private float doorCloseTime;

    // Fixtures do corredor: superior e inferior.
    @SaveField(value = "corridor_top_fix_data", required = false)
    private FixtureData corridorTopFixData;
    @SaveField(value = "corridor_bottom_fix_data", required = false)
    private FixtureData corridorBottomFixData;

    // Fixtures f�sicas geradas para o corredor.
    private final List<Fixture> corridorFixList = new ArrayList<>();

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

    /**
     * Constr�i o dock calculando o corredor automaticamente a partir do V�O
     * INTERNO LIVRE do node (corridorHalfGap), em vez de exigir as duas
     * FixtureData de corredor j� prontas.
     * <p>
     * O encaixe perfeito entre a fixture do corredor e o v�o livre interno do
     * SubmarinePart exige que a borda interna da fixture do corredor caia
     * exatamente sobre a borda do v�o livre. Ou seja:
     * <pre>
     *     yOffset = corridorHalfGap + corridorHeight / 2
     * </pre>
     * onde {@code corridorHalfGap} � metade da altura do v�o livre interno
     * (por exemplo: se o SubmarinePart tem fixtures internas em y=�25 com
     * height=10, a borda de cada uma fica em y=�20, ent�o corridorHalfGap=20).
     * Hoje esse valor precisa ser informado manualmente por quem monta o
     * SubmarinePart; quando o editor existir, ele poder� ser lido direto da
     * geometria do corredor.
     * <p>
     * As duas fixtures (top/bottom) saem sim�tricas: uma em
     * +corridorHalfGap+height/2 e outra em -(corridorHalfGap+height/2), ambas
     * com o mesmo xOffset, width, categoryBit e maskBit ? cobrindo o caso
     * comum (corredor sim�trico). N�o substitui o construtor de cima: quando
     * o corredor precisar ser assim�trico ou tiver s� um lado, continue
     * usando o construtor completo.
     *
     * @param corridorHalfGap metade do v�o livre interno do node (px)
     * @param corridorHeight  altura de cada fixture de corredor (px)
     * @param corridorXOffset offset X das fixtures de corredor, no espa�o do node (px)
     * @param corridorWidth   largura de cada fixture de corredor (px)
     */
    public VehicleDockDoorComponent(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData,
        Vector2 localOrientation,
        List<Vector2> weldPoints,
        FixtureData doorFixData,
        FixtureData doorTriggerFixData,
        float doorCloseTime,
        float corridorHalfGap,
        float corridorHeight,
        float corridorXOffset,
        float corridorWidth,
        short corridorCategoryBit,
        short corridorMaskBit
    ) {
        this(
            id,
            fixData,
            triggerFixData,
            localOrientation,
            weldPoints,
            doorFixData,
            doorTriggerFixData,
            doorCloseTime,
            buildCorridorFixture(
                corridorXOffset,
                corridorHalfGap + corridorHeight / 2f,
                corridorWidth,
                corridorHeight,
                corridorCategoryBit,
                corridorMaskBit
            ),
            buildCorridorFixture(
                corridorXOffset,
                -(corridorHalfGap + corridorHeight / 2f),
                corridorWidth,
                corridorHeight,
                corridorCategoryBit,
                corridorMaskBit
            )
        );
    }

    private static FixtureData buildCorridorFixture(
        float xOffset,
        float yOffset,
        float width,
        float height,
        short categoryBit,
        short maskBit
    ) {
        return new FixtureData(
            0, 0,
            xOffset, yOffset,
            0,
            width, height,
            categoryBit, maskBit,
            false, false
        );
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
            false
        );

        door.canInteract = false;
        door.canInteractByWire = false;

        door.attachToSection(section);
    }


    @Override
    public void initObject() {
        super.initObject();

        door.initObject();
        setDoor(doorOpen);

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

    }


    @Override
    protected void executeUpdate(float delta) {
        if (!doorHeld && !isDocked()) {
            door.update(delta);
            doorOpen = door.isOpen();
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
        if (!doorHeld) setDoor(true);

    }


    @Override
    public void onUndocked(DockingPart other) {
        super.onUndocked(other);

        if (!doorHeld) setDoor(false);

    }

    @Override
    public void onJointBreak(JointBreakData event) {
        super.onJointBreak(event);

        if (!doorHeld) setDoor(false);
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

        corridorFixList.clear();
    }


    @Override
    public void nullifyReferences() {

        super.nullifyReferences();

        if (door != null) {
            door.nullifyReferences();
            door = null;
        }

        corridorFixList.clear();

        doorFixData = null;
        doorTriggerFixData = null;

        corridorTopFixData = null;
        corridorBottomFixData = null;
    }
}
