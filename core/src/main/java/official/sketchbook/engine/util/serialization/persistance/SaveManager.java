package official.sketchbook.engine.util.serialization.persistance;

import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

/** Apenas acesso a arquivos. O chamador indica o modelo esperado, nunca o nome de classe no JSON. */
public class SaveManager {
    public void save(String path, String name, Object model) {
        SavableIO.save(path, name, SaveMapper.document(model));
    }

    public <T> T loadOrNull(String path, String name, Class<T> type) {
        SaveData data = SavableIO.load(path, name);
        return data == null ? null : SaveMapper.document(data, type);
    }

    public <T> T load(String path, String name, Class<T> type) {
        T value = loadOrNull(path, name, type);
        if (value == null) throw new IllegalStateException("Arquivo ausente: " + path + "/" + name);
        return value;
    }
}
