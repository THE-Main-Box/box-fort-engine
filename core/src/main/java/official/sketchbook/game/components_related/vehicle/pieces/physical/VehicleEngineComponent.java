package official.sketchbook.game.components_related.vehicle.pieces.physical;

import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.game.components_related.interfaces.interaction.ControlSignal;
import official.sketchbook.game.components_related.interfaces.interaction.WireInput;
import official.sketchbook.engine.dataSavingSys.SaveType;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.game.components_related.interfaces.interaction.WiringControllableObjectII;
import official.sketchbook.game.components_related.interfaces.interaction.SerializableWirableConfigurable;
import official.sketchbook.game.components_related.interfaces.interaction.WirableObjectII;
import official.sketchbook.game.components_related.interfaces.interaction.WiringConfig;
import official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent;
import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleEngineConfig;
import official.sketchbook.game.util.enumerators.VehicleComponentType;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import java.util.Objects;

import static official.sketchbook.PhysicsConfiguration.PPM;
import static official.sketchbook.PhysicsConfiguration.toMeters;

@WireInput.Ports(WireInput.MOTOR)
@SaveType(VehicleEngineComponent.TYPE_KEY)
@Editable(kind = Editable.Kind.EMBEDDED, name = "Engine", config = VehicleEngineConfig.class)
public class VehicleEngineComponent extends VehicleBaseComponent implements
    WirableObjectII,
    WiringControllableObjectII,
    SerializableWirableConfigurable {

    public static final String TYPE_KEY = "vehicle_engine";

    /// Dire??o local de empuxo do motor ? normalizada
    private Vector2 localThrustDir;

    /// Buffer de dire??o mundial calculada a cada frame ? evita aloca??o
    private final Vector2 worldThrustDir = new Vector2();

    /// Buffer do ponto de aplica??o mundial em metros ? evita aloca??o
    private final Vector2 worldApplicationPoint = new Vector2();

    /// Deslocamento do motor em rela??o ao centro da body em pixels
    @SaveField(value = "offset_x", required = false)
    private float offsetX;
    @SaveField(value = "offset_y", required = false)
    private float offsetY;

    /// For?a m?xima de empuxo em unidades de pixel ? convertida pra metros na aplica??o
    @SaveField(value = "max_force", required = false)
    private float maxForce;

    /// Limites de pot?ncia ? definem a capacidade de movimento do motor
    @SaveField(value = "min_power", required = false)
    private float minPower = -1f;   // 0 = sem reverso, -1 = reverso total
    @SaveField(value = "max_power", required = false)
    private float maxPower = 1f;   // 0 = sem frente, 1 = frente total

    /// Pot?ncia atual ? aproxima-se do targetPower gradualmente
    @SaveField(value = "power", required = false)
    private float power;

    /// Pot?ncia alvo ? definida pela config do grupo
    private float targetPower;

    /// Taxa de acelera??o por segundo ? quanto de pot?ncia ganha/perde por segundo
    @SaveField(value = "acceleration_rate", required = false)
    private float accelerationRate;

    /// Se o motor est? ligado
    @SaveField(value = "active", required = false)
    private boolean active;

    /// Se o motor est? quebrado
    @SaveField(value = "broken", required = false)
    private boolean broken;

    /// Transform do motor ? atualizado no postUpdate com posi??o mundial
    private Transform transform;

    /// Config atual do motor ? usada pelo grupo de controle
    private VehicleEngineConfig currentConfig;
    private boolean commandPending;
    private float wirePower;

    /// Construtor "vivo" ? usado quando o jogo cria o motor diretamente
    public VehicleEngineComponent(
        String id,
        float localDirX,
        float localDirY,
        float offsetX,
        float offsetY,
        float maxForce,
        float minPower,
        float maxPower,
        float defaultPower,
        float accelerationRate,
        boolean startActive,
        boolean isBroken
    ) {
        super(id, VehicleComponentType.PHYSICAL_INTERNAL);

        this.localThrustDir = new Vector2(localDirX, localDirY).nor();
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.maxForce = maxForce;

        this.minPower = MathUtils.clamp(minPower, -1f, 0f);
        this.maxPower = MathUtils.clamp(maxPower, 0f, 1f);
        this.power = MathUtils.clamp(defaultPower, this.minPower, this.maxPower);
        this.targetPower = this.power;

        this.accelerationRate = Math.max(0f, accelerationRate);

        this.active = startActive;
        this.broken = isBroken;

        this.transform = new Transform();
        this.currentConfig = new VehicleEngineConfig(defaultPower);
        wirePower = targetPower;
    }

    /// Construtor vazio ? exigido pra reflection (registry). Fica em
    /// estado incompleto de prop?sito at? load() popular os campos.
    public VehicleEngineComponent() {
        this.worldThrustDir.setZero();
        this.transform = new Transform();
    }

    @Override
    protected void executeUpdate(float delta) {
        executePropulsion(delta);
    }

    protected void executePropulsion(float deltaTime) {
        float bodyAngle = ownerSection.getBody().getAngle();
        float cos = MathUtils.cos(bodyAngle);
        float sin = MathUtils.sin(bodyAngle);

        float offsetXMeters = toMeters(offsetX);
        float offsetYMeters = toMeters(offsetY);

        worldApplicationPoint.set(
            ownerSection.getBody().getPosition().x + (offsetXMeters * cos - offsetYMeters * sin),
            ownerSection.getBody().getPosition().y + (offsetXMeters * sin + offsetYMeters * cos)
        );

        transform.pos.x = worldApplicationPoint.x * PPM;
        transform.pos.y = worldApplicationPoint.y * PPM;
        transform.rotation.z = ownerSection.getBody().getAngle() * MathUtils.radiansToDegrees;

        if (power != targetPower) {
            float step = accelerationRate * deltaTime;
            if (Math.abs(targetPower - power) <= step) {
                power = targetPower;
            } else {
                power += Math.signum(targetPower - power) * step;
            }
        }

        if (!active || broken || (power == 0f && targetPower == 0f)) return;

        worldThrustDir.set(
            localThrustDir.x * cos - localThrustDir.y * sin,
            localThrustDir.x * sin + localThrustDir.y * cos
        );

        float force = (maxForce * power) / PPM;

        ownerSection.getBody().applyForce(
            worldThrustDir.x * force,
            worldThrustDir.y * force,
            worldApplicationPoint.x,
            worldApplicationPoint.y,
            true
        );
    }

    @Override
    public void receiveSignal(ControlSignal signal, WireInput input) {
        if (input == WireInput.MOTOR && signal.apply(active) != active) interactByWiring();
    }

    @Override
    public void executeWiringInteraction() {
        if (commandPending) {
            commandPending = false;
            active = Objects.requireNonNullElseGet(currentConfig.active(), () -> !active);
        } else {
            // O pulso do fio independe do último preset carregado pelo controlador.
            active = !active;
            if (active) setPower(wirePower);
        }
        if (targetPower != 0) wirePower = targetPower;

        if (!active) {
            power = 0f;
            targetPower = 0f;
        }
    }

    @Override
    public SaveData saveWiringConfig(WiringConfig config) {
        return config instanceof VehicleEngineConfig cfg ? cfg.toSaveData() : null;
    }

    @Override
    public void loadWiringConfig(SaveData data) {
        if (data != null) currentConfig = VehicleEngineConfig.fromSaveData(data);
    }

    @Override
    public boolean canInteractByWire() {
        return !broken;
    }

    @Override
    public void setCurrentConfiguration(WiringConfig config) {
        if (!(config instanceof VehicleEngineConfig)) return;
        this.currentConfig = (VehicleEngineConfig) config;
        commandPending = true;
        this.targetPower = MathUtils.clamp(currentConfig.power(), minPower, maxPower);
    }

    @Override
    public WiringConfig getCurrentConfiguration() {
        return currentConfig;
    }

    public void setPower(float request) {
        this.targetPower = MathUtils.clamp(request, minPower, maxPower);
    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
        currentConfig = null;
        localThrustDir = null;
        transform = null;
    }

    @Override
    public boolean toUpdate() {
        return true;
    }

    public float getPower() { return power; }
    public float getTargetPower() { return targetPower; }
    public float getMinPower() { return minPower; }
    public float getMaxPower() { return maxPower; }
    public float getAccelerationRate() { return accelerationRate; }
    public boolean isActive() { return active; }
    public boolean isBroken() { return broken; }
    public void setBroken(boolean broken) { this.broken = broken; }
    public float getMaxForce() { return maxForce; }
    public float getOffsetX() { return offsetX; }
    public float getOffsetY() { return offsetY; }
    public Vector2 getLocalThrustDir() { return localThrustDir; }

    // ============================================================
    // SERIALIZA??O
    // ============================================================

    @Override
    public SaveData toSaveData() {
        return super.toSaveData()
            .put("local_dir_x", localThrustDir.x)
            .put("local_dir_y", localThrustDir.y);
    }

    @Override
    public void load(SaveData data) {
        super.load(data);
        localThrustDir = new Vector2(data.getFloat("local_dir_x", 1f), data.getFloat("local_dir_y", 0f)).nor();
        targetPower = power;
        type = VehicleComponentType.PHYSICAL_INTERNAL;
        currentConfig = new VehicleEngineConfig(power, active);
        wirePower = power;
        commandPending = false;
    }
}
