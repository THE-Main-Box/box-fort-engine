package official.sketchbook.engine.world_gen.blueprint.embedded;

import official.sketchbook.engine.dataSavingSys.Editable;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

/**
 * Espelha FixtureData 1:1 — puramente dados, sem lógica. Existe como
 * DTO separado (em vez de reusar FixtureData direto no JSON) porque
 * FixtureData é imutável via construtor só, e o desserializador de
 * JSON do libGDX precisa de um formato com campos settáveis/no-arg
 * constructor para popular via reflection.
 */
@Editable(kind = Editable.Kind.EMBEDDED, name = "Fixture")
public class FixtureDataBlueprint
    implements EmbeddedSaveData {

    @SaveField public float density;
    @SaveField public float restitution;
    @SaveField public float friction;
    @SaveField(value = "offset_x") public float offsetX;
    @SaveField(value = "offset_y") public float offsetY;
    @SaveField(required = false) public float rotation;
    @SaveField public float radius;
    @SaveField public float width;
    @SaveField public float height;
    @SaveField(value = "category_bit") public short categoryBit;
    @SaveField(value = "mask_bit") public short maskBit;
    @SaveField(value = "is_circle") public boolean isCircle;
    @SaveField(value = "is_sensor") public boolean isSensor;

    public static FixtureDataBlueprint toBlueprint(FixtureData data) {
        if (data == null) return null;

        FixtureDataBlueprint fb = new FixtureDataBlueprint();
        fb.density = data.density;
        fb.restitution = data.restitution;
        fb.friction = data.friction;
        fb.offsetX = data.offsetX;
        fb.offsetY = data.offsetY;
        fb.rotation = data.rotation;
        fb.radius = data.radius;
        fb.width = data.width;
        fb.height = data.height;
        fb.categoryBit = data.categoryBit;
        fb.maskBit = data.maskBit;
        fb.isCircle = data.isCircle() || data.isCapsule();
        fb.isSensor = data.isSensor();
        return fb;
    }

    public FixtureData toFixtureData(
        float offsetX,
        float offsetY
    ) {
        return new FixtureData(
            density,
            restitution,
            friction,
            offsetX,
            offsetY,
            this.offsetX,
            this.offsetY,
            radius,
            width,
            height,
            categoryBit,
            maskBit,
            isCircle,
            isSensor, rotation
        );
    }
}
