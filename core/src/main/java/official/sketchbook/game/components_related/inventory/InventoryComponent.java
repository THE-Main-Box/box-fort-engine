package official.sketchbook.game.components_related.inventory;

import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.game.components_related.interfaces.inventory.InventoryItem;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import official.sketchbook.game.items.Sonar;
import official.sketchbook.game.items.AnchoredTool;
import official.sketchbook.game.items.GrapplingHook;
import official.sketchbook.game.items.Flashlight;
import official.sketchbook.game.items.Sensor;
import official.sketchbook.game.components_related.detection.DetectionGrid;
import official.sketchbook.game.world_gen.serialization.inventory.InventoryBlueprint;
import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

public final class InventoryComponent implements Component {
    public static final int PAGE_SIZE = 9;
    private final DetectionGrid map = new DetectionGrid();
    private final Function<ItemBlueprint, InventoryItem> factory;
    private final Map<String, InventoryItem> behaviors = new LinkedHashMap<>();
    private InventoryBlueprint bags = new InventoryBlueprint();
    private ItemBlueprint selected;
    private boolean primary, secondary, disposed;
    private int page = -1;
    private String notice = "";
    private float noticeTime;

    public InventoryComponent(SurvivalMetricsComponent metrics,
                              java.util.function.Supplier<com.badlogic.gdx.physics.box2d.Body> body,
                              java.util.function.BooleanSupplier facingLeft) {
        var context = new Sensor.Context(metrics, body, facingLeft, map);
        var anchors = new AnchoredTool.Context(body, metrics, this::notifyPlayer);
        factory = item -> switch (item.behavior) {
            case GRAPPLING_HOOK -> new GrapplingHook(anchors, item.grapple);
            case STORED -> new InventoryItem() {};
            case SONAR -> new Sonar(item, context);
            case FLASHLIGHT -> new Flashlight(item, context);
        };
    }

    public InventoryItem current() { return selected == null ? null : behaviors.get(selected.id); }

    public Sensor sensor() {
        if (current() instanceof Sensor sensor) return sensor;
        return null;
    }

    public InventoryComponent(Function<ItemBlueprint, InventoryItem> factory) {
        this.factory = factory;
    }

    public void configure(InventoryBlueprint source) {
        source.validate();
        clear();
        bags.load(source.toSaveData());
        for (var bag : java.util.List.of(bags.standard, bags.utility)) {
            for (var item : bag.items) {
                behaviors.put(item.id, factory.apply(item));
                if (item.selected) selected = item;
            }
        }
    }

    public InventoryBlueprint snapshot() {
        var copy = new InventoryBlueprint();
        copy.load(bags.toSaveData());
        for (var item : copy.utility.items) item.active = item.selected && behaviors.get(item.id).persistent();
        return copy;
    }

    public ItemBlueprint selected() { return selected; }
    public boolean active(ItemBlueprint item) {
        return item != null && item == selected && behaviors.get(item.id).active();
    }

    public ItemBlueprint find(String id) {
        for (var item : bags.utility.items) if (item.id.equals(id)) return item;
        for (var item : bags.standard.items) if (item.id.equals(id)) return item;
        return null;
    }
    public float carriedMass() {
        double total = 0;
        for (var item : bags.standard.items) total += item.mass;
        for (var item : bags.utility.items) total += item.mass;
        return (float) total;
    }

    public int page() { return page; }
    public String notice() { return noticeTime > 0 ? notice : ""; }
    public int capacity(boolean utility) { return bag(utility).capacity; }
    public int size(boolean utility) { return bag(utility).items.size(); }
    private InventoryBlueprint.Container bag(boolean utility) { return utility ? bags.utility : bags.standard; }

    public ItemBlueprint item(boolean utility, int index) {
        var items = bag(utility).items;
        return index < 0 || index >= items.size() ? null : items.get(index);
    }

    private void notifyPlayer(String message) {
        notice = message;
        noticeTime = message.isEmpty() ? 0 : 1.6f;
    }

    private boolean reject(String message) {
        notifyPlayer(message);
        return false;
    }

    public boolean collect(ItemBlueprint source, boolean utility) {
        source.validate();
        var target = bag(utility);
        if (source.selected || behaviors.containsKey(source.id)
            || !target.accepts(source.category) || target.items.size() >= target.capacity) return false;
        var item = source.copy();
        var behavior = factory.apply(item);
        target.items.add(item);
        behaviors.put(item.id, behavior);
        behavior.onCollect();
        return true;
    }

    public ItemBlueprint drop(boolean utility, int index) {
        var item = item(utility, index);
        if (item == null) return null;
        if (item == selected) unselect();
        bag(utility).items.remove(index);
        behaviors.remove(item.id).onDrop();
        return item;
    }

    public boolean transfer(boolean fromUtility, int index) {
        var item = item(fromUtility, index);
        if (item == null) return false;
        var target = bag(!fromUtility);
        if (!target.accepts(item.category)) return reject("Categoria incompatível");
        if (target.items.size() >= target.capacity) return reject("Inventário cheio");
        if (item == selected) unselect();
        bag(fromUtility).items.remove(index);
        target.items.add(item);
        noticeTime = 0;
        return true;
    }

    public void nextPage() {
        release();
        page = (page + 1) * PAGE_SIZE >= bags.standard.capacity ? -1 : page + 1;
    }

    public void shortcut(int index) {
        shortcut(index, false);
    }

    public void shortcut(int index, boolean store) {
        if (page >= 0) transfer(false, page * PAGE_SIZE + index);
        else if (store) transfer(true, index);
        else select(index);
    }

    public void storeSelected() {
        if (selected != null) transfer(true, bags.utility.items.indexOf(selected));
    }

    public boolean select(int index) {
        var item = item(true, index);
        if (item == null || item.behavior == ItemBlueprint.Behavior.STORED) return false;
        if (selected == item) return true;
        unselect();
        selected = item;
        item.selected = true;
        behaviors.get(item.id).onSelect();
        noticeTime = 0;
        return true;
    }

    public void unselect() {
        release();
        if (selected == null) return;
        selected.selected = false;
        selected.active = false;
        behaviors.get(selected.id).onUnselect();
        selected = null;
    }

    public void use(boolean pressed) {
        if (selected == null || primary == pressed || (pressed && page >= 0)) return;
        primary = pressed;
        behaviors.get(selected.id).onUse(pressed);
    }

    public void secondaryUse(boolean pressed) {
        if (selected == null || secondary == pressed || (pressed && page >= 0)) return;
        secondary = pressed;
        behaviors.get(selected.id).onSecondaryUse(pressed);
    }

    private void release() {
        use(false);
        secondaryUse(false);
        if (current() instanceof GrapplingHook hook) hook.setCableInput(0);
    }

    public void cancelInput() {
        release();
        page = -1;
    }

    @Override public void update(float delta) {
        noticeTime = Math.max(0, noticeTime - delta);
        if (selected != null) behaviors.get(selected.id).update(delta);
    }

    private void clear() {
        cancelInput();
        unselect();
        behaviors.clear();
        map.clear();
        bags = new InventoryBlueprint();
        noticeTime = 0;
    }

    @Override public void initObject() {}
    @Override public void postUpdate() {}
    @Override public void nullifyReferences() {}
    @Override public void executeDispose() { clear(); }
    @Override public boolean isDisposed() { return disposed; }
    @Override public void setDisposed(boolean disposed) { this.disposed = disposed; }
}
