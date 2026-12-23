package official.sketchbook.game.world_gen.serialization.inventory;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class InventoryBlueprint implements EmbeddedSaveData {
    @SaveField public Container standard = new Container();
    @SaveField public Container utility = new Container();

    public static final class Container implements EmbeddedSaveData {
        @SaveField public int capacity = 20;
        @SaveField(value = "allowed_categories", required = false) public String allowed = "";
        @SaveField public List<ItemBlueprint> items = new ArrayList<>();

        public boolean accepts(String category) {
            if (allowed.isBlank()) return true;
            for (var token : allowed.split(",")) if (token.strip().equals(category)) return true;
            return false;
        }
    }

    public InventoryBlueprint() {
        utility.capacity = 5;
        utility.allowed = "tool,support";
    }

    public static InventoryBlueprint starter() {
        var bp = new InventoryBlueprint();
        var sonar = ItemBlueprint.preset("Sonar");
        sonar.selected = true;
        bp.utility.items.add(sonar);
        bp.utility.items.add(ItemBlueprint.preset("Lanterna"));
        bp.utility.items.add(ItemBlueprint.preset("Grappling Hook"));
        return bp;
    }

    @Override
    public void load(official.sketchbook.engine.util.serialization.instantiation.SaveData data) {
        LegacyInventory.upgrade(data);
        EmbeddedSaveData.super.load(data);
    }

    public void validate() {
        var ids = new HashSet<String>();
        boolean selected = false;
        for (var bag : List.of(standard, utility)) {
            if (bag.capacity < 0 || bag.items.size() > bag.capacity || (bag == utility && bag.capacity > 9))
                throw new IllegalArgumentException("Invalid inventory capacity (utility max 9)");
            for (var item : bag.items) {
                item.validate();
                if (!ids.add(item.id) || !bag.accepts(item.category))
                    throw new IllegalArgumentException("Duplicate ID or blocked category: " + item.id);
                if (item.selected && (bag == standard || selected))
                    throw new IllegalArgumentException("Select only one utility item: " + item.id);
                selected |= item.selected;
            }
        }
    }
}
