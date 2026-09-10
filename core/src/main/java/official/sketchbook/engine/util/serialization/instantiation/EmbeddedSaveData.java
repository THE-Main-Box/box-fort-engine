package official.sketchbook.engine.util.serialization.instantiation;

public interface EmbeddedSaveData{

    SaveData toSaveData();

    void load(SaveData data);
}
