package official.sketchbook.engine.util.serialization.instantiation;

import official.sketchbook.engine.dataSavingSys.SaveMapper;

/** Cada filho controla sua representação, inclusive quando precisa converter dados de runtime. */
public interface EmbeddedSaveData {
    default SaveData toSaveData() {
        return SaveMapper.write(this);
    }

    default void load(SaveData data) {
        SaveMapper.read(this, data);
    }
}
