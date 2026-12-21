package official.sketchbook.game.components_related.vehicle.pieces.physical;

import official.sketchbook.engine.dataSavingSys.Editable;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.MathUtils;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.util.exceptions.LocalToPersistenceDataCoherenceException;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.game.components_related.interfaces.liquid.ObjectMassContributor;
import official.sketchbook.game.components_related.interfaces.interaction.SerializableWirableConfigurable;
import official.sketchbook.game.components_related.interfaces.interaction.WiringConfig;
import official.sketchbook.game.components_related.interfaces.interaction.AdjustableConfig;
import official.sketchbook.game.components_related.interfaces.interaction.WiringControllableObjectII;
import official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent;
import official.sketchbook.game.util.enumerators.VehicleComponentType;

import static official.sketchbook.PhysicsConfiguration.toMeters;

/** Lastro externo. A capacidade é a massa de água em kg com o tanque cheio. */
@SaveType(VehicleBallastTankComponent.TYPE_KEY)
@Editable(kind = Editable.Kind.EMBEDDED, name = "Ballast tank", config = VehicleBallastTankComponent.BallastConfig.class)
public final class VehicleBallastTankComponent extends VehicleBaseComponent
    implements ObjectMassContributor, WiringControllableObjectII, SerializableWirableConfigurable {

    public static final String TYPE_KEY = "vehicle_ballast_tank";

    @Editable(kind = Editable.Kind.EMBEDDED, name = "Ballast config")
    public record BallastConfig(float fillRatio) implements AdjustableConfig {
        public BallastConfig {
            if (!Float.isFinite(fillRatio) || fillRatio < 0 || fillRatio > 1)
                throw new IllegalArgumentException("Ballast fill_ratio must be between 0 and 1");
        }

        @Override public BallastConfig adjusted(int direction) {
            float percent = fillRatio * 100f + Integer.signum(direction) * 5;
            return new BallastConfig(MathUtils.clamp(percent, 0, 100) / 100f);
        }

        @Override public float fraction() { return fillRatio; }
        @Override public BallastConfig atFraction(float fraction) { return new BallastConfig(fraction); }

        @Override public String displayValue() { return Math.round(fillRatio*100) + "%"; }

        public static BallastConfig read(SaveData data) {
            return new BallastConfig(data.getFloatRequired("fill_ratio"));
        }

        public SaveData save() { return new SaveData().put("fill_ratio",fillRatio); }
    }

    private BallastConfig currentConfig = new BallastConfig(1);
    private boolean commandPending;

    @SaveField("offset_x") private float offsetX;
    @SaveField("offset_y") private float offsetY;
    @SaveField("capacity_kg") private float capacityKg;
    @SaveField("fill_ratio") private float fillRatio;

    private final Vector2 localPoint = new Vector2();

    public VehicleBallastTankComponent() {
        type = VehicleComponentType.PHYSICAL_EXTERNAL;
    }

    @Override
    public void load(SaveData data) {
        super.load(data);
        if (!Float.isFinite(offsetX) || !Float.isFinite(offsetY)
            || !Float.isFinite(capacityKg) || capacityKg <= 0) {
            throw new LocalToPersistenceDataCoherenceException("Posição ou capacidade inválida no lastro " + id);
        }
        setFillRatio(fillRatio);
        localPoint.set(toMeters(offsetX), toMeters(offsetY));
    }

    @Override public boolean canInteractByWire() { return !isDisposed(); }

    @Override public void executeWiringInteraction() {
        if (commandPending) setFillRatio(currentConfig.fillRatio());
        else adjustFill(1);
        commandPending = false;
    }

    @Override public void setCurrentConfiguration(WiringConfig config) {
        if (config instanceof BallastConfig command) {
            currentConfig = command;
            commandPending = true;
        }
    }

    @Override public BallastConfig getCurrentConfiguration() { return currentConfig; }

    @Override public SaveData saveWiringConfig(WiringConfig config) {
        return config instanceof BallastConfig command ? command.save() : null;
    }

    @Override public void loadWiringConfig(SaveData data) {
        currentConfig = BallastConfig.read(data);
        commandPending = false;
    }

    public void adjustFill(int direction) {
        if (!canInteractByWire()) return;
        setFillRatio(new BallastConfig(fillRatio).adjusted(direction).fillRatio());
    }

    public float getFillRatio() {
        return fillRatio;
    }

    public void setFillRatio(float ratio) {
        if (!Float.isFinite(ratio) || ratio < 0 || ratio > 1) {
            throw new LocalToPersistenceDataCoherenceException("fill_ratio fora de [0, 1] no lastro " + id);
        }
        fillRatio = ratio;
    }

    @Override
    public float getContributionMass() {
        return capacityKg * fillRatio;
    }

    @Override
    public float getMassContributionModifier() {
        return 1f;
    }

    @Override
    public Vector2 getContributionPoint() {
        // O node converte contribuições mundiais para o referencial do body interno.
        return ownerSection.getInternalBody().getWorldPoint(localPoint);
    }

    @Override
    public boolean isContributing() {
        return !isDisposed() && fillRatio > 0;
    }
}
