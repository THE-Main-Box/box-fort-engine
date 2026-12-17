/**
 * Um arquivo representa um modelo com construtor público vazio e chave estável.
 * <pre>{@code
 * @SaveType("inventory")
 * public class Inventory {
 *     @SaveField int coins;
 *     @SaveField(value = "max_slots", required = false) int maxSlots = 12;
 * }
 *
 * saves.save(path, "inventory.json", inventory);
 * Inventory copy = saves.load(path, "inventory.json", Inventory.class);
 * }</pre>
 * Use EmbeddedSaveData nos filhos e List de filhos. Campos sem anotação e chaves
 * desconhecidas são ignorados. Ao renomear um campo, mantenha a chave original.
 * Campos novos opcionais preservam o valor inicial quando ausentes.
 * Para gerar objetos do jogo, marque um método público com @OnInstantiate
 * e forneça uma dependência por tipo ao SaveContext da carga.
 */
package official.sketchbook.engine.dataSavingSys;
