package official.sketchbook.engine.world_gen.blueprint.embedded;

import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

/** Compartimento em pixels, relativo à origem da parte. */
@Editable(kind = Editable.Kind.EMBEDDED, name = "Interior")
public final class InteriorBlueprint implements EmbeddedSaveData {
    public static final float DEFAULT_INSET = 2f;
    @SaveField(required = false) public float rotation;
    @SaveField public float x;
    @SaveField public float y;
    @SaveField public float width;
    @SaveField public float height;
}
