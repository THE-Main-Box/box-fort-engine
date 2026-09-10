package official.sketchbook.engine.components.interact;


import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction.WirableObjectII;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.interaction.WiringTriggerer;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.vehicle.VehicleBaseComponent;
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
    // SERIALIZA??O ? EmbeddedSaveData
    // ============================================================
    // Formato: { "wirings": [ { "triggerer_id": ..., "target_ids": [...] }, ... ] }
    // toSaveData() ? chamado normalmente, na mesma passada que os
    // componentes (todos os objetos ainda existem, identidade ? v?lida).
    // load() aqui S? guarda os ids crus internamente (n?o resolve nada)
    // ? a resolu??o de fato acontece em resolveWirings(byId), chamado
    // pelo dono (SubmarineNode/blueprint) DEPOIS que todo o
    // componentDataList j? foi anexado ao node, porque s? a? todo
    // VehicleBaseComponent com id j? existe de verdade.
    // ============================================================

    private final List<PendingWiring> pendingAfterLoad = new ArrayList<>();

    @Override
    public SaveData toSaveData() {

        WiringTriggerer[] triggerKeys =
            wiringMap.keySet().toArray(new WiringTriggerer[0]);

        List<SaveData> entries = new ArrayList<>();

        for (int t = 0; t < triggerKeys.length; t++) {

            WiringTriggerer triggerer = triggerKeys[t];

            if (!(triggerer instanceof VehicleBaseComponent)) continue; // s? sabemos serializar o que tem id de componente

            ArrayList<WirableObjectII> targets = wiringMap.get(triggerer);

            if (targets.isEmpty()) continue;

            List<String> targetIds = new ArrayList<>(targets.size());

            for (int i = 0; i < targets.size(); i++) {
                WirableObjectII target = targets.get(i);
                if (!(target instanceof VehicleBaseComponent)) continue;
                targetIds.add(target.getId());
            }

            if (targetIds.isEmpty()) continue;

            entries.add(
                new SaveData()
                    .put("triggerer_id", triggerer.getId())
                    .putStringList("target_ids", targetIds)
            );
        }

        return new SaveData().putList("wirings", entries);
    }

    /**
     * S? l? os pares crus pra dentro de pendingAfterLoad. N?O resolve
     * refer?ncias ainda ? chame resolveWirings(byId) depois que o node
     * j? tiver todos os componentes anexados.
     */
    @Override
    public void load(SaveData data) {
        pendingAfterLoad.clear();

        List<SaveData> entries = data.getList("wirings");

        for (int e = 0; e < entries.size(); e++) {

            SaveData entry = entries.get(e);

            String triggererId = entry.getStringRequired("triggerer_id");
            List<String> targetIds = entry.getStringList("target_ids");

            for (int i = 0; i < targetIds.size(); i++) {
                pendingAfterLoad.add(
                    new PendingWiring(triggererId, targetIds.get(i))
                );
            }
        }
    }

    /**
     * Segunda fase: resolve os ids crus lidos em load() contra o mapa
     * id->componente do node dono, e popula o wiringMap de verdade via
     * addWiring(). Ids desconhecidos ou tipos incompat?veis (ex: dado
     * corrompido, ou componente mudou de tipo entre saves) s?o
     * silenciosamente ignorados ? um wiring perdido n?o deveria
     * derrubar o load inteiro do submarino.
     */
    public void resolveWirings(Map<String, VehicleBaseComponent> byId) {
        for (int i = 0; i < pendingAfterLoad.size(); i++) {

            PendingWiring pw = pendingAfterLoad.get(i);

            VehicleBaseComponent triggererComp = byId.get(pw.triggererId);
            VehicleBaseComponent targetComp = byId.get(pw.targetId);

            if (!(triggererComp instanceof WiringTriggerer)) continue;
            if (!(targetComp instanceof WirableObjectII)) continue;

            addWiring(
                (WiringTriggerer) triggererComp,
                (WirableObjectII) targetComp
            );
        }

        pendingAfterLoad.clear();
    }

    private static class PendingWiring {
        final String triggererId;
        final String targetId;

        PendingWiring(String triggererId, String targetId) {
            this.triggererId = triggererId;
            this.targetId = targetId;
        }
    }
}
