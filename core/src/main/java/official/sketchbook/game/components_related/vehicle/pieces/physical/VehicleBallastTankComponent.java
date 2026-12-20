package official.sketchbook.game.components_related.vehicle.pieces.physical;

import official.sketchbook.engine.dataSavingSys.Editable;
import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.util.exceptions.LocalToPersistenceDataCoherenceException;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.game.components_related.interfaces.liquid.ObjectMassContributor;
import official.sketchbook.game.components_related.vehicle.base.VehicleBaseComponent;
import official.sketchbook.game.util.enumerators.VehicleComponentType;

import static official.sketchbook.PhysicsConfiguration.toMeters;

/** Lastro externo. A capacidade é a massa de água em kg com o tanque cheio. */
@SaveType("vehicle_ballast_tank")
@Editable(kind = Editable.Kind.EMBEDDED, name = "Ballast tank")
public final class VehicleBallastTankComponent extends VehicleBaseComponent implements ObjectMassContributor {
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
