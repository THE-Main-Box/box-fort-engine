package official.sketchbook.game.components_related.interfaces.inventory;

public interface InventoryItem {
    default void onCollect() {}
    default void onDrop() {}
    default void onSelect() {}
    default void onUnselect() {}
    default void onUse(boolean pressed) {}
    default void onSecondaryUse(boolean pressed) {}
    default void update(float delta) {}
    default boolean active() { return false; }
    default boolean persistent() { return false; }
}
