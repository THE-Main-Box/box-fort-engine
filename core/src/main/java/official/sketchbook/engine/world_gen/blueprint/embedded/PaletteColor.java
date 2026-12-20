package official.sketchbook.engine.world_gen.blueprint.embedded;

import official.sketchbook.engine.dataSavingSys.Editable;
import com.badlogic.gdx.graphics.Color;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

@Editable(kind = Editable.Kind.EMBEDDED, name = "Color")
public final class PaletteColor implements EmbeddedSaveData {
    @SaveField public String id;
    @SaveField(identifier = true) public String name;
    @SaveField public int r;
    @SaveField public int g;
    @SaveField public int b;

    public Color color() {
        return new Color(r/255f,g/255f,b/255f,1);
    }
}
