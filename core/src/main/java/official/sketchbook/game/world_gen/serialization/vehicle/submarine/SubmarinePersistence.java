package official.sketchbook.game.world_gen.serialization.vehicle.submarine;

import official.sketchbook.engine.dataSavingSys.SaveContext;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.game.gameObject_related.vehicle.Submarine;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.engine.util.serialization.persistance.SaveManager;
import official.sketchbook.engine.world_gen.model.PlayableRoom;

public class SubmarinePersistence {

    private final SaveManager saveManager;
    private final PhysicalGameObjectDataManager objectManager;

    public SubmarinePersistence(SaveManager saveManager, PhysicalGameObjectDataManager objectManager) {
        this.saveManager = saveManager;
        this.objectManager = objectManager;
    }

    // ============================================================
    // CAMADA 1 ? LEITURA DE DADO CRU (sem física, sem Submarine)
    // ============================================================

    public SubmarineBlueprint loadBlueprint(String tag) {
        return saveManager.load(SerializationPaths.Blueprints.Vehicles.BP_SUB, SubmarineBlueprint.fileName(tag), SubmarineBlueprint.class);
    }

    public SubmarineState loadStateOrNull(String tag) {
        return saveManager.loadOrNull(SerializationPaths.SaveCategories.vehicles(), SubmarineState.fileName(tag), SubmarineState.class);
    }

    public Submarine convertToSubmarine(SubmarineState state, PlayableRoom room) {
        return new SaveContext(objectManager, room).instantiate(state, Submarine.class);
    }

    public Submarine convertToSubmarine(SubmarineState state, PlayableRoom room, String sourceFile) {
        var submarine = convertToSubmarine(state, room);
        submarine.bindStateFile(sourceFile);
        return submarine;
    }

    public Submarine convertToSubmarine(SubmarineBlueprint bp, PlayableRoom room, float spawnX, float spawnY) {
        return new SaveContext(objectManager, room, new Vector2(spawnX, spawnY)).instantiate(bp, Submarine.class);
    }

    public Submarine createSubmarineFromBlueprint(String tag, PlayableRoom room, float spawnX, float spawnY) {
        return convertToSubmarine(loadBlueprint(tag), room, spawnX, spawnY);
    }

    /**
     * Vai direto de save do jogador pra Submarine. Lança se o save não existir — sem fallback implícito.
     */
    public Submarine createSubmarineFromState(String tag, PlayableRoom room) {
        SubmarineState state = loadStateOrNull(tag);
        if (state == null) {
            throw new IllegalStateException("Nenhum save encontrado para o submarino '" + tag + "'");
        }
        return convertToSubmarine(state, room, SubmarineState.fileName(tag));
    }

    /**
     * Composição de conveniência: tenta save primeiro, cai pro blueprint
     * com fallbackSpawnX/Y se não existir. Não é a única forma de
     * carregar — quem quiser controle total usa loadBlueprint/loadStateOrNull
     * + convertToSubmarine diretamente.
     */
    public Submarine loadSubmarineWithFallback(
        String tag, PlayableRoom room, float fallbackSpawnX, float fallbackSpawnY
    ) {
        SubmarineState state = loadStateOrNull(tag);

        if (state != null) {
            return convertToSubmarine(state, room, SubmarineState.fileName(tag));
        }

        return createSubmarineFromBlueprint(tag, room, fallbackSpawnX, fallbackSpawnY);
    }

    // ============================================================
    // SALVAMENTO
    // ============================================================

    public void saveBlueprint(SubmarineBlueprint bp) {
        saveManager.save(
            SerializationPaths.Blueprints.Vehicles.BP_SUB,
            SubmarineBlueprint.fileName(bp.tag),
            bp
        );
    }

    /// Converte o submarino em uma blueprint e salva nos arquivos de bp
    public SubmarineBlueprint saveAsBlueprint(Submarine submarine) {

        SubmarineBlueprint bp = SubmarineBlueprint.capture(submarine);
        saveBlueprint(bp);
        return bp;
    }

    /// Converte o submarino em uma blueprint e salva o estado atual nos arquivos de save
    public void saveSubmarineState(Submarine submarine) {
        String file = submarine.getStateFileName();
        if (file == null) file = SubmarineState.fileName(submarine.getName());
        var state = SubmarineState.capture(submarine);
        state.worldFile = official.sketchbook.game.serialization.SaveSlots.worldFile().name();
        saveManager.save(SerializationPaths.SaveCategories.vehicles(), file, state);
    }
}
