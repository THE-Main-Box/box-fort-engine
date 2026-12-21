package official.sketchbook.game.components_related.interact;


import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.game.components_related.interfaces.interaction.WirableObjectII;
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

    private IdentityHashMap<
        WiringTriggerer,
    ArrayList<WirableObjectII>
        > wiringMap;

    private boolean disposed = false;

    public WiringTriggererManagementComponent() {
        wiringMap = new IdentityHashMap<>();
    }

    @Override
    public void update(float delta) {

    }

    @Override
    public void postUpdate() {

    }

    @Override
    public void initObject() {

    }

    /// D? gatilho em todos os objetos ligados ao trigger
    public void trigger(WiringTriggerer trigger) {

        ArrayList<WirableObjectII> outputs =
            wiringMap.get(trigger);

        if (outputs == null || outputs.isEmpty())
            return;

        for (int i = 0; i < outputs.size(); i++) {

            WirableObjectII target =
                outputs.get(i);

            if (target != null)
                target.interactByWiring();
        }
    }

    /// Adiciona uma conex?o
    public void addWiring(
        WiringTriggerer trigger,
        WirableObjectII target
    ) {

        if (trigger == null || target == null)
            return;

        ArrayList<WirableObjectII> outputs =
            wiringMap.computeIfAbsent(
                trigger,
                k -> new ArrayList<>()
            );

        if (containsReference(outputs, target))
            return;

        outputs.add(target);

    }

    /// Remove uma conex?o espec?fica
    public boolean removeWiring(
        WiringTriggerer trigger,
        WirableObjectII target
    ) {

        ArrayList<WirableObjectII> outputs =
            wiringMap.get(trigger);

        if (outputs == null)
            return false;

        boolean removed =
            removeReference(outputs, target);

        if (outputs.isEmpty())
            wiringMap.remove(trigger);

        return removed;
    }

    /// Remove um trigger inteiro
    public boolean removeTrigger(
        WiringTriggerer trigger
    ) {

        return wiringMap.remove(trigger) != null;
    }

    /// Remove um alvo de todos os triggers
    public int removeTarget(
        WirableObjectII target
    ) {

        int removedCount = 0;

        // snapshot das chaves num array pra poder iterar com fori sem
        // depender de Map.Entry/entrySet (evita for-each e generics
        // aninhados problem?ticos)
        WiringTriggerer[] triggerKeys =
            wiringMap.keySet().toArray(new WiringTriggerer[0]);

        List<WiringTriggerer> emptyTriggers = new ArrayList<>();

        for (int t = 0; t < triggerKeys.length; t++) {

            WiringTriggerer triggerKey = triggerKeys[t];

            ArrayList<WirableObjectII> outputs =
                wiringMap.get(triggerKey);

            for (int i = outputs.size() - 1; i >= 0; i--) {

                if (outputs.get(i) == target) {

                    outputs.remove(i);

                    removedCount++;
                }
            }

            if (outputs.isEmpty())
                emptyTriggers.add(triggerKey);
        }

        for (int i = 0; i < emptyTriggers.size(); i++) {
            wiringMap.remove(
                emptyTriggers.get(i)
            );
        }

        return removedCount;
    }

    /// Verifica se este triggerer j? possui alguma wiring registrada (sa?da configurada)
    public boolean hasTriggerer(WiringTriggerer trigger) {
        return wiringMap.containsKey(trigger);
    }

    /// Verifica se este wirable j? est? conectado a algum triggerer
    public boolean hasWirable(WirableObjectII target) {
        WiringTriggerer[] triggerKeys =
            wiringMap.keySet().toArray(new WiringTriggerer[0]);

        for (int t = 0; t < triggerKeys.length; t++) {
            ArrayList<WirableObjectII> outputs = wiringMap.get(triggerKeys[t]);

            for (int i = 0; i < outputs.size(); i++) {
                if (outputs.get(i) == target) {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean containsReference(
        ArrayList<WirableObjectII> list,
        WirableObjectII target
    ) {

        for (int i = 0; i < list.size(); i++) {

            if (list.get(i) == target)
                return true;
        }

        return false;
    }

    private boolean removeReference(
        ArrayList<WirableObjectII> list,
        WirableObjectII target
    ) {

        for (int i = 0; i < list.size(); i++) {

            if (list.get(i) == target) {

                list.remove(i);

                return true;
            }
        }

        return false;
    }

    @Override
    public void executeDispose() {

        WirableObjectII[] unused = null; // no-op, s? pra manter padr?o de bloco vazio abaixo

        ArrayList<?>[] allOutputs =
            wiringMap.values().toArray(new ArrayList[0]);

        for (int i = 0; i < allOutputs.length; i++) {
            allOutputs[i].clear();
        }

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
    }

    private List<Wiring> pendingAfterLoad = new ArrayList<>();

    @Override
    public void load(SaveData data) {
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
            for (var target : connection.getValue()) {
                if (target instanceof VehicleBaseComponent) entry.targetIds.add(target.getId());
            }
            if (!entry.targetIds.isEmpty()) entries.add(entry);
        }
        return new SaveData().putEmbeddedList("wirings", entries);
    }

    public void resolveWirings(Map<String, VehicleBaseComponent> byId) {
        for (Wiring entry : pendingAfterLoad) {
            if (!(byId.get(entry.triggererId) instanceof WiringTriggerer trigger)) continue;
            for (String id : entry.targetIds) {
                if (byId.get(id) instanceof WirableObjectII target) addWiring(trigger, target);
            }
        }
        pendingAfterLoad.clear();
    }
}
