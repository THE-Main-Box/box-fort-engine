package official.sketchbook.game.world_gen.serialization.inventory;

import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import java.util.List;
import java.util.Set;

/** Migration of the temporary equipment shipped before the sonar. */
public final class LegacyInventory {
    private LegacyInventory() {}

    public static boolean upgrade(SaveData inventory) {
        boolean changed = false;
        var utility = inventory.getSaveDataRequired("utility");
        var old = utility.getList("items");
        for (var container : List.of(inventory.getSaveDataRequired("standard"), utility)) {
            var items = container.getList("items");
            boolean removed = items.removeIf(item -> placeholder(item) || "MAG_BOOTS".equals(item.getString("item_behavior", "")));
            if (removed) container.putList("items", items);
            changed |= removed;
            for (var item : items) {
                if (item.has("boots")) { item.raw().remove("boots"); changed = true; }
                if (!Set.of("TOGGLE", "PULSE", "HOLD").contains(item.getString("item_behavior", ""))) continue;
                // Keep custom objects, but retire the test effect.
                item.put("item_behavior", "STORED").put("selected", false).put("active", false);
                changed = true;
            }
        }
        boolean hasSonarId = inventory.getSaveDataRequired("standard").getList("items").stream()
            .anyMatch(item -> "Sonar".equals(item.getString("id", "")));
        if (!hasSonarId && old.size() == 4 && old.stream().allMatch(LegacyInventory::placeholder)
            && utility.getInt("capacity", 0) > 0 && "tool,support".equals(utility.getString("allowed_categories", ""))) {
            utility.putList("items", List.of(InventoryBlueprint.starter().utility.items.get(0).toSaveData()));
        }
        var tools = utility.getList("items");
        if (tools.size() == 1 && utility.getInt("capacity", 0) == 5
            && "tool,support".equals(utility.getString("allowed_categories", ""))
            && inventory.getSaveDataRequired("standard").getList("items").isEmpty()) {
            var first = tools.get(0);
            var profile = first.getSaveDataOrNull("sonar");
            if ((changed || (profile != null && !profile.has("propagation_m_per_second")))
                && "Sonar".equals(first.getString("id", "")) && "SONAR".equals(first.getString("item_behavior", ""))) {
                tools.add(ItemBlueprint.preset("Lanterna").toSaveData());
                utility.putList("items", tools);
                changed = true;
            }
        }
        // Old saves could keep a second tool active after switching selection.
        for (var container : List.of(inventory.getSaveDataRequired("standard"), utility)) {
            for (var item : container.getList("items")) {
                if (!item.has("hand_requirement") && !item.has("equipped_slot")) continue;
                item.raw().remove("hand_requirement");
                item.raw().remove("equipped_slot");
                if (!item.getBoolean("selected", false)) item.put("active", false);
                changed = true;
            }
        }
        return changed;
    }

    private static boolean placeholder(SaveData item) {
        String name = item.getString("name", "");
        if (!name.equals(item.getString("id", "")) || !item.getString("icon", "").isEmpty()) return false;
        boolean support = name.equals("Support");
        if (!item.getString("category", "").equals(support ? "support" : "tool")
            || !item.getString("hand_requirement", "").equals(support ? "NONE" : name.equals("Heavy") ? "BOTH" : "ONE")
            || item.getFloat("pulse_cost", -1) != 5 || item.getFloat("energy_per_second", -1) != (name.equals("Pulse") ? 0 : 2))
            return false;
        String behavior = item.getString("item_behavior", "");
        return switch (name) {
            case "Relay", "Support" -> behavior.equals("TOGGLE");
            case "Pulse" -> behavior.equals("PULSE");
            case "Heavy" -> behavior.equals("HOLD");
            default -> false;
        };
    }
}
