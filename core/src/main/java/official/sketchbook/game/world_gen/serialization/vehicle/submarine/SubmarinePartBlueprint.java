package official.sketchbook.game.world_gen.serialization.vehicle.submarine;

import official.sketchbook.engine.dataSavingSys.Editable;

import official.sketchbook.engine.world_gen.blueprint.embedded.InteriorBlueprint;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.game.gameObject_related.vehicle.SubmarinePart;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;

import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import java.util.ArrayList;
import java.util.List;

@SaveType(SubmarinePartBlueprint.TYPE_KEY)
@Editable(kind = Editable.Kind.EMBEDDED, name = "Part")
public class SubmarinePartBlueprint implements EmbeddedSaveData {
    public static final String TYPE_KEY = "submarine_part_blueprint";
    @SaveField
    public int id;
    @SaveField(required = false)
    public List<SaveData> images = new ArrayList<>();
    @SaveField(required = false)
    public List<InteriorBlueprint> interiors = new ArrayList<>();
    @SaveField(identifier = true)
    public String tag;
    @SaveField(value = "base_mass")
    public float baseMass;
    @SaveField(value = "margin_left", required = false)
    public float marginLeft;
    @SaveField(value = "margin_right", required = false)
    public float marginRight;
    @SaveField(value = "margin_up", required = false)
    public float marginUp;
    @SaveField(value = "margin_down", required = false)
    public float marginDown;

    /**
     * Offset desta part em relação ao centro do node — dado de
     * composição, não de fixture individual. Cada FixtureDataBlueprint
     * desta part recebe este valor como globalOffsetX/Y na hora de gerar
     * o FixtureData final.
     */
    @SaveField(required = false) public float rotation;
    @SaveField(value = "offset_x", required = false) public float offsetX;
    @SaveField(value = "offset_y", required = false) public float offsetY;


    @SaveField(required = false)
    public List<FixtureDataBlueprint> fixtures = new ArrayList<>();

    public SubmarinePartBlueprint(
        int id, String tag,
        float baseMass,
        float marginLeft,
        float marginRight,
        float marginUp,
        float marginDown
    ) {
        this.id = id;
        this.tag = tag;
        this.baseMass = baseMass;
        this.marginLeft = marginLeft;
        this.marginRight = marginRight;
        this.marginUp = marginUp;
        this.marginDown = marginDown;
    }

    public SubmarinePartBlueprint(
        SubmarinePart part,
        float offsetX,
        float offsetY
    ){
        //Geramos a bp normalmente
        this(
            part.id,
            part.tag,
            part.getBaseMass(),
            part.getInternalMarginLeft(),
            part.getInternalMarginRight(),
            part.getInternalMarginUp(),
            part.getInternalMarginDown()
        );

        this.rotation = part.rotation;
        this.images.addAll(part.images);
        this.interiors.addAll(part.interiors);
        updateOffsets(offsetX, offsetY);
        for (var fixture : part.fixtureDataList) {
            fixtures.add(FixtureDataBlueprint.toBlueprint(fixture));
        }
    }

    public static SubmarinePartBlueprint capture(SubmarinePart part) {
        // O centro calculado pelo Box2D está em metros. As fixtures já guardam a origem em pixels.
        var data = part.fixtureDataList;
        float x = data.isEmpty() ? 0 : data.get(0).globalOffsetX;
        float y = data.isEmpty() ? 0 : data.get(0).globalOffsetY;
        var result = new SubmarinePartBlueprint(part, x, y);
        for (int i = 0; i < data.size(); i++) {
            result.fixtures.get(i).offsetX += data.get(i).globalOffsetX - x;
            result.fixtures.get(i).offsetY += data.get(i).globalOffsetY - y;
        }
        return result;
    }

    public SubmarinePartBlueprint() {
    }

    public void updateOffsets(float x, float y){
        this.offsetX = x;
        this.offsetY = y;
    }

    public SubmarinePart toSubmarinePart() {
        List<FixtureData> fixtureDataList = new ArrayList<>(fixtures.size());

        for (int i = 0; i < fixtures.size(); i++) {
            fixtureDataList.add(fixtures.get(i).toFixtureData(offsetX, offsetY));
        }

        var part = new SubmarinePart(
            id,
            tag,
            baseMass,
            marginLeft,
            marginRight,
            marginUp,
            marginDown,
            fixtureDataList
        );
        part.rotation = rotation;
        part.images = images;
        part.interiors = interiors;
        return part;
    }
}
