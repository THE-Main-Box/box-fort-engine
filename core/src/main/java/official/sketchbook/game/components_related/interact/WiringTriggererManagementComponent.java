package official.sketchbook.game.components_related.interact;


import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.game.components_related.interfaces.interaction.WirableObjectII;
import official.sketchbook.game.components_related.interfaces.interaction.WireInput;
import official.sketchbook.game.components_related.interfaces.interaction.WiringTriggerer;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public class WiringTriggererManagementComponent
    implements
    Component,
    EmbeddedSaveData {

    private record Link(WirableObjectII target, WireInput input) {}
    private IdentityHashMap<WiringTriggerer, List<Link>> wiringMap = new IdentityHashMap<>();
    private boolean disposed;

    @Override public void update(float delta) {}
    @Override public void postUpdate() {}
    @Override public void initObject() {}

    public void trigger(WiringTriggerer trigger) {
        var outputs = wiringMap.get(trigger);
        if (outputs == null) return;
        var signal = trigger.signal();
        for (var link : outputs) link.target.receiveSignal(signal, link.input);
    }

    public void addWiring(WiringTriggerer trigger, WirableObjectII target) {
        addWiring(trigger,target,null);
    }

    public void addWiring(WiringTriggerer trigger, WirableObjectII target, WireInput input) {
        if (trigger == null || target == null || trigger == target) return;
        var ports = WireInput.ports(target.getClass());
        if (ports.isEmpty()) return;
        if (input == null) input = ports.get(0);
        if (!ports.contains(input)) return;
        var outputs = wiringMap.computeIfAbsent(trigger, k -> new ArrayList<>());
        for (var link : outputs) if (link.target == target) return;
        outputs.add(new Link(target, input));
    }

    public boolean removeWiring(WiringTriggerer trigger, WirableObjectII target) {
        var outputs = wiringMap.get(trigger);
        if (outputs == null) return false;
        boolean removed = outputs.removeIf(link -> link.target == target);
        if (outputs.isEmpty()) wiringMap.remove(trigger);
        return removed;
    }

    public boolean removeTrigger(WiringTriggerer trigger) {
        return wiringMap.remove(trigger) != null;
    }

    public int removeTarget(WirableObjectII target) {
        int removed = 0;
        for (var key : new ArrayList<>(wiringMap.keySet()))
            if (removeWiring(key, target)) removed++;
        return removed;
    }

    public boolean hasTriggerer(WiringTriggerer trigger) {
        return wiringMap.containsKey(trigger);
    }

    public boolean hasWirable(WirableObjectII target) {
        for (var links : wiringMap.values())
            for (var link : links) if (link.target == target) return true;
        return false;
    }

    @Override public void executeDispose() {
        wiringMap.clear();
    }

    @Override
    public void nullifyReferences() {
        wiringMap = null;
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    // ============================================================
    // A fiação só é resolvida após a criação de todos os componentes do node.
    @Editable(kind = Editable.Kind.EMBEDDED, name = "Wire")
    public static final class Wiring implements EmbeddedSaveData {
        @SaveField("triggerer_id") String triggererId;
        @SaveField(value = "target_ids", required = false) List<String> targetIds = new ArrayList<>();
        @SaveField(value = "inputs", required = false) SaveData inputs = new SaveData();
    }

    private List<Wiring> pendingAfterLoad = new ArrayList<>();

    @Override
    public void load(SaveData data) {
        var entries = data.getList("wirings");
        for (var entry : entries) {
            // Aceita a representação antiga de portas de dock.
            if (!entry.has("door_target_ids")) continue;
            var inputs = entry.getSaveData("inputs");
            for (String id : entry.getStringList("door_target_ids")) inputs.put(id, WireInput.DOOR.name());
            entry.put("inputs",inputs);
        }
        pendingAfterLoad = data.getEmbeddedList("wirings", Wiring.class);
    }

    @Override
    public SaveData toSaveData() {
        if (!pendingAfterLoad.isEmpty()) return new SaveData().putEmbeddedList("wirings", pendingAfterLoad);
        List<Wiring> entries = new ArrayList<>();
        for (var connection : wiringMap.entrySet()) {
            if (!(connection.getKey() instanceof VehicleBaseComponent trigger)) continue;
            Wiring entry = new Wiring();
            entry.triggererId = trigger.getId();
            for (var link : connection.getValue()) {
                if (!(link.target instanceof VehicleBaseComponent)) continue;
                entry.targetIds.add(link.target.getId());
                entry.inputs.put(link.target.getId(),link.input.name());
            }
            if (!entry.targetIds.isEmpty()) entries.add(entry);
        }
        return new SaveData().putEmbeddedList("wirings", entries);
    }

    public void resolveWirings(Map<String, VehicleBaseComponent> byId) {
        for (Wiring entry : pendingAfterLoad) {
            if (!(byId.get(entry.triggererId) instanceof WiringTriggerer trigger)) continue;
            for (String id : entry.targetIds) {
                if (!(byId.get(id) instanceof WirableObjectII target)) continue;
                String port = entry.inputs.getString(id,null);
                addWiring(trigger,target,port == null ? null : WireInput.valueOf(port));
            }
        }
        pendingAfterLoad.clear();
    }
}
