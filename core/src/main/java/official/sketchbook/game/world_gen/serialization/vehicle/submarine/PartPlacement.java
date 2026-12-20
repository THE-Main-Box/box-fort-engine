package official.sketchbook.game.world_gen.serialization.vehicle.submarine;


import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

/**
 * Referência a uma part dentro de um node — não a part em si. O node
 * guarda "qual tag" + "onde", e a part real é resolvida (lida + cacheada)
 * na hora de instanciar. Mantém o JSON do node leve e a part
 * genuinamente reutilizável entre nodes/posições diferentes.
 */
public class PartPlacement implements EmbeddedSaveData {
    @SaveField(identifier = true) public String tag;
    @SaveField(value = "offset_x", required = false) public float offsetX;
    @SaveField(value = "offset_y", required = false) public float offsetY;
}
