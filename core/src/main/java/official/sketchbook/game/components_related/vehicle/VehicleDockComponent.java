package official.sketchbook.game.components_related.vehicle;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.util.exceptions.IncorrectIntegrationInterfaceImplementation;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.world_gen.blueprint.embedded.FixtureDataBlueprint;
import official.sketchbook.game.components_related.interact.WiringTriggererManagementComponent;
import official.sketchbook.game.components_related.interfaces.dock.Dockable;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;
import official.sketchbook.game.components_related.interfaces.interaction.InteractionTriggerer;
import official.sketchbook.game.components_related.interfaces.interaction.ProximityInteractableObjectII;
import official.sketchbook.game.components_related.interfaces.interaction.WirableObjectII;
import official.sketchbook.game.components_related.interfaces.interaction.WiringTriggerer;
import official.sketchbook.game.components_related.vehicle.base.VehicleInteractableComponent;
import official.sketchbook.game.components_related.vehicle.docking.ActiveDock;
import official.sketchbook.game.components_related.vehicle.docking.DockManagerComponent;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;
import official.sketchbook.game.util.enumerators.VehicleComponentType;

import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.PhysicsConfiguration.toMeters;

/**
 * Ponto de dock. Três formas de acionar:
 * - jogador (executeInteraction)
 * - fio (executeWiringInteraction)
 * - contato do sensor com o sensor de outro dock compatível (dockOnContact)
 * <p>
 * As três só ENFILEIRAM pedido no DockManagerComponent — quem cria/destrói
 * joints é o manager, no postUpdate, fora do step.
 */
public class VehicleDockComponent extends VehicleInteractableComponent
    implements
    DockingPart,
    ProximityInteractableObjectII,
    WirableObjectII,
    WiringTriggerer {

    /// Pontos de solda — locais ao body do node, em metros
    private final List<Vector2> weldPoints = new ArrayList<>();

    /// Interagentes (player etc.) perto da porta — usado pelo ProximityInteractableObjectII
    private final List<InteractionTriggerer> nearList = new ArrayList<>();

    /// Docks cujo sensor está sobrepondo o nosso agora.
    /// Funciona como multiset: o trigger pode ter mais de uma fixture, e cada par de
    /// fixtures gera seu próprio begin/end. Adicionar duplicado e remover UMA ocorrência
    /// por exit mantém a lista correta enquanto sobrar algum par sobreposto.
    private final List<VehicleDockComponent> sensorContacts = new ArrayList<>();

    /// Dimensões da porta, em metros — só mudam em updateDimensions()
    private final Vector2 dimensions = new Vector2();

    /// Direção "de fora" da porta no espaço do body (unitário). Ex: (1, 0) = porta virada pra +x
    private final Vector2 localOrientation = new Vector2();

    /// Direção da porta no mundo (unitário) — buffer, atualizado a cada getRotation()
    private final Vector2 rotation = new Vector2();

    /// Se true, o sensor encostar num dock compatível e livre faz o dock sozinho
    private boolean dockOnContact = true;

    /// Parceiro recém-liberado que ainda está com o sensor sobreposto: sem isso o
    /// dockOnContact re-dockaria no frame seguinte ao undock. Some quando o sensor separa.
    private VehicleDockComponent releasedPartner;

    public VehicleDockComponent(
        String id,
        FixtureData fixData,
        FixtureData triggerFixData,
        Vector2 localOrientation,
        List<Vector2> weldPoints
    ) {
        super(
            id,
            VehicleComponentType.PHYSICAL_EXTERNAL,
            fixData,
            triggerFixData
        );

        this.setLocalOrientation(
            localOrientation.x,
            localOrientation.y
        );

        this.weldPoints.addAll(weldPoints);

    }

    /// Construtor vazio — exigido pra reflection (registry).
    public VehicleDockComponent() {
    }

    @Override
    public void attachToSection(VehicleSection section) {
        if (section instanceof Dockable) {
            super.attachToSection(section);
        } else {
            throw new IncorrectIntegrationInterfaceImplementation(
                section.getClass().getName()
                    + " nao implementa a interface: "
                    + Dockable.class.getSimpleName()
            );
        }
    }

    @Override
    public void initObject() {
        super.initObject();
        updateDimensions();
    }

    // ============================================================
    // DIMENSÕES / ROTAÇÃO — direto do Box2D, sem Transform
    // ============================================================

    @Override
    public void updateDimensions() {
        FixtureData portData = fixData != null ? fixData : triggerFixData;
        dimensions.set(toMeters(portData.width), toMeters(portData.height));
    }

    /// Só o body rotaciona: a direção no mundo é a orientação local levada pra o mundo pelo body
    @Override
    public void updateRotation() {
        rotation.set(getOwner().getBody().getWorldVector(localOrientation));
    }

    @Override
    public Vector2 getDimensions() {
        return dimensions;
    }

    @Override
    public Vector2 getRotation() {
        updateRotation();
        return rotation;
    }

    // ============================================================
    // SENSOR — chamado pelo ContactListener, DENTRO do step
    // Só bookkeeping: nada que altere o World aqui.
    // ============================================================

    public void onDockSensorEnter(VehicleDockComponent other) {
        sensorContacts.add(other);
    }

    public void onDockSensorExit(VehicleDockComponent other) {
        sensorContacts.remove(other); // remove UMA ocorrência

        if (other == releasedPartner && !sensorContacts.contains(other)) {
            releasedPartner = null; // separou de vez: pode voltar a dockar
        }
    }

    // ============================================================
    // ACIONAMENTO
    // ============================================================

    /// Contato: enquanto houver um candidato válido e livre, pede dock (o manager ignora duplicatas)
    @Override
    protected void executePostUpdate() {
        if (!dockOnContact || sensorContacts.isEmpty() || isDocked()) return;

        VehicleDockComponent candidate = findCandidate(true);
        if (candidate != null) {
            getOwner().getDockingManagerC().requestDock(this, candidate);
        }
    }

    @Override
    public boolean toPostUpdate() {
        return true;
    }

    /// Jogador
    @Override
    public void executeInteraction(InteractionTriggerer triggerer) {
        toggleDock();
    }

    /// Fio
    @Override
    public void executeWiringInteraction() {
        toggleDock();
    }

    @Override
    public boolean canInteract() {
        return canToggleDock();
    }

    @Override
    public boolean canWireInteract() {
        return canToggleDock();
    }

    /// Docado → pede undock. Livre → pede dock com o primeiro contato válido.
    /// Ação manual: ignora a trava do dockOnContact.
    private void toggleDock() {
        DockManagerComponent manager = getOwner().getDockingManagerC();

        ActiveDock active = manager.findActiveDock(this);
        if (active != null) {
            manager.requestUndock(this, active.remote());
            return;
        }

        VehicleDockComponent candidate = findCandidate(false);
        if (candidate != null) {
            manager.requestDock(this, candidate);
        }
    }

    private boolean canToggleDock() {
        return isDocked() || findCandidate(false) != null;
    }

    public boolean isDocked() {
        return getOwner().getDockingManagerC().isDocked(this);
    }

    private VehicleDockComponent findCandidate(boolean respectRelease) {
        for (int i = 0; i < sensorContacts.size(); i++) {
            VehicleDockComponent other = sensorContacts.get(i);

            if (other.isDisposed() || other.isDocked()) continue;
            if (respectRelease && other == releasedPartner) continue;

            if (isCompatibleWith(other)) return other;
        }
        return null;
    }

    // ============================================================
    // DockingPart
    // ============================================================

    @Override
    public Dockable getOwner() {
        return (Dockable) ownerSection;
    }

    @Override
    public List<Vector2> getWeldPoints() {
        return weldPoints;
    }

    /// Direção "de fora" da porta no espaço do body. Não pode ser zero.
    public void setLocalOrientation(float x, float y) {
        if (x == 0f && y == 0f) {
            throw new IllegalArgumentException("A orientacao da porta nao pode ser o vetor zero");
        }
        localOrientation.set(x, y).nor();
    }

    public void setDockOnContact(boolean dockOnContact) {
        this.dockOnContact = dockOnContact;
    }

    public boolean isDockOnContact() {
        return dockOnContact;
    }

    @Override
    public void onUndocked(DockingPart other) {
        // só precisa de trava se o sensor do parceiro ainda está sobreposto
        if (other instanceof VehicleDockComponent otherDock && sensorContacts.contains(otherDock)) {
            releasedPartner = otherDock;
        }
    }

    // ============================================================
    // ProximityInteractableObjectII
    // ============================================================

    @Override
    public List<InteractionTriggerer> getNearList() {
        return nearList;
    }

    // ============================================================
    // WiringTriggerer
    // ============================================================

    @Override
    public WiringTriggererManagementComponent getTriggerManager() {
        return  ( (SubmarineNode) ownerSection).getWiringTriggerManagerC();
    }

    // ============================================================
    // CICLO DE VIDA
    // ============================================================


    @Override
    public void load(SaveData data) {
        this.id = data.getStringRequired("id");

        this.dockOnContact = data.getBoolean("dock_on_contact", true);

        this.localOrientation.set(
            data.getVector2Required("local_orientation")
        );

        this.weldPoints.addAll(
            data.getVector2List("weld_points")
        );

        this.fixData = data.getEmbedded(
            "fix_data", FixtureDataBlueprint.class
        ).toFixtureData(0, 0);

        this.triggerFixData = data.getEmbedded(
            "trigger_fix_data", FixtureDataBlueprint.class
        ).toFixtureData(0, 0);

    }

    @Override
    public SaveData toSaveData() {
        return new SaveData()
            .put("id", id)
            .putTypeKey(TYPE_KEY)
            .put("dock_on_contact", dockOnContact)
            .putEmbedded("trigger_fix_data", FixtureDataBlueprint.toBlueprint(triggerFixData))
            .putEmbedded("fix_data", FixtureDataBlueprint.toBlueprint(fixData))
            .put("local_orientation", localOrientation)
            .putVector2List("weld_points", weldPoints);
    }

    @Override
    public void executeDispose() {
        super.executeDispose();
        sensorContacts.clear();
        nearList.clear();
        releasedPartner = null;
    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
        releasedPartner = null;
    }
}
