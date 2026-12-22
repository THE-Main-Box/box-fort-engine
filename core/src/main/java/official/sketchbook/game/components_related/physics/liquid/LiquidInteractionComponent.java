package official.sketchbook.game.components_related.physics.liquid;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.game.components_related.interfaces.liquid.LIOBase;
import official.sketchbook.game.components_related.interfaces.liquid.MovableLiquidObjectII;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.objects.MovementDataComponent;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;
import official.sketchbook.game.gameObject_related.liquid.util.LiquidRegion;

import java.util.ArrayList;
import java.util.IdentityHashMap;

public abstract class LiquidInteractionComponent implements Component {

    protected final MovementComponent moveC;

    private boolean canInteract = true;
    private boolean sheltered;
    protected boolean inLiquid;
    protected boolean needsUpdateCurrentLiquidData = true;
    protected boolean needsUpdateCurrentRegion = true;
    protected boolean needsUpdatePhysicsData = true;

    private final MovementDataComponent storedMovementData = new MovementDataComponent();
    private LiquidData movementLiquid;

    /// Valores para a simulação em si
    protected float
        cachedSubmersionFraction,  // Fração da altura do corpo abaixo da superfície local
        floatEffectValue,               //Flutuabilidade a ser aplicada
        floatEffectValueModifier;       //Modificador de flutuabilidade a ser somado

    /// Ponto de aplicação da flutuabilidade do objeto
    protected final Vector2
        centerOfMass = new Vector2(),
        floatApplicationPoint = new Vector2();

    protected float objectDensity, mass, volume;

    /// Dados de liquido a serem interagidos
    protected LiquidData
        highestDensityLiquidBuffer,
        highestDragLiquidBuffer;

    protected final IdentityHashMap<LiquidData, ArrayList<LiquidRegion>> liquidAndRegionMap = new IdentityHashMap<>();

    protected LIOBase owner;

    public LiquidInteractionComponent(LIOBase owner, MovementComponent moveC) {
        this.moveC = moveC;
        this.owner = owner;
    }

    public void addLiquid(LiquidData liquidData, LiquidRegion region) {
        if (region == null || liquidData == null) return;

        ArrayList<LiquidRegion> list = liquidAndRegionMap.get(liquidData);

        if (list == null) {
            list = new ArrayList<>(4);
            liquidAndRegionMap.put(liquidData, list);
            needsUpdateCurrentLiquidData = true;
        }

        list.add(region);
        needsUpdateCurrentRegion = true;
    }

    public void removeLiquid(LiquidData liquidData, LiquidRegion region) {
        if (liquidData == null || region == null) return;

        ArrayList<LiquidRegion> list = liquidAndRegionMap.get(liquidData);

        if (list == null) {
            needsUpdateCurrentLiquidData = true;
            return;
        }

        list.remove(region);
        needsUpdateCurrentRegion = true;

        if (list.isEmpty()) {
            liquidAndRegionMap.remove(liquidData);
            needsUpdateCurrentLiquidData = true;
        }
    }

    protected abstract void updateSimulation(float delta);

    protected void updateLiquidState() {
        if (needsUpdateCurrentRegion && updateCurrentRegion()) {
            needsUpdateCurrentRegion = false;
        }

        if (needsUpdateCurrentLiquidData && updateCurrentLiquidData()) {
            needsUpdateCurrentLiquidData = false;
        }
    }

    protected void applyChange(boolean shouldSimulate) {
        LiquidData next = shouldSimulate ? highestDragLiquidBuffer : null;
        if (movementLiquid != next && owner instanceof MovableLiquidObjectII movable) {
            if (movementLiquid == null) storedMovementData.set(moveC.dataComponent);
            movable.applyLiquidMovement(storedMovementData, next);
            movementLiquid = next;
        }

        if (shouldSimulate && !inLiquid) {
            inLiquid = true;

            onLiquidEnter();
            owner.onLiquidEnter();
            return;
        }

        if (!shouldSimulate && inLiquid) {
            inLiquid = false;
            resetFlotation();

            onLiquidExit();
            owner.onLiquidExit();
        }
    }

    protected abstract void onLiquidEnter();
    protected abstract void onLiquidExit();

    protected abstract boolean updateCurrentRegion();

    protected abstract boolean updateCurrentLiquidData();

    protected void markUpdateSimulationData() {
        needsUpdatePhysicsData = true;
    }

    protected void resetFlotation() {
        floatEffectValue = 0;
        floatEffectValueModifier = 0;
    }

    protected void resetSimulatedFloatation() {
        floatEffectValue = 0;
    }

    /** Permissão persistente, independente da posição atual do objeto. */
    public boolean isInteractionEnabled() {
        return canInteract;
    }

    public boolean isCanInteract() {
        return canInteract && !sheltered;
    }

    public void setCanInteract(boolean enabled) {
        canInteract = enabled;
        if (!enabled) stopInteraction();
    }

    /** Mantém os contatos com a água para retomar a simulação ao sair da área seca. */
    public void setSheltered(boolean sheltered) {
        this.sheltered = sheltered;
        if (sheltered) stopInteraction();
    }

    private void stopInteraction() {
        cachedSubmersionFraction = 0;
        applyChange(false);
    }

    public float getMass() {
        return mass;
    }

    public void setMass(float mass) {
        if (mass < 0) return;
        this.mass = mass;
        markUpdateSimulationData();
    }

    public float getVolume() {
        return volume;
    }

    public void setVolume(float volume) {
        this.volume = volume;
        markUpdateSimulationData();
    }

    public Vector2 getCenterOfMass() {
        return centerOfMass;
    }

    public void updateCenterOfMass(float x, float y){
        this.centerOfMass.set(x, y);
    }

    public void updateCenterOfMass(Vector2 centerOfMass){
        this.centerOfMass.set(centerOfMass);
    }

    public boolean isSubmergedAtLeast(float fraction) {
        return isCanInteract() && inLiquid && cachedSubmersionFraction + 0.00001f >= fraction;
    }

    public float getCachedSubmersionFraction() {
        return cachedSubmersionFraction;
    }

    public Vector2 getFloatApplicationPoint() {
        return floatApplicationPoint;
    }

    public float getFloatEffect() {
        return floatEffectValue;
    }

    public float getFloatEffectValueModifier() {
        return floatEffectValueModifier;
    }

    public void setFloatingEffectModifier(float v) {
        this.floatEffectValueModifier = v;
    }

    /** Usa o mesmo líquido que determina a resistência física nas regiões sobrepostas. */
    public LiquidData getMovementLiquid() {
        return inLiquid && isCanInteract() ? highestDragLiquidBuffer : null;
    }

    /** Amostra a mesma região já escolhida pela simulação, sem nova consulta à física. */
    public float getRelativeViscosity() {
        var liquid = getMovementLiquid();
        return liquid != null && cachedSubmersionFraction > 0 ? liquid.viscosity : LiquidData.WATER_VISCOSITY;
    }

    public boolean isInLiquid() {
        return inLiquid;
    }

    public boolean hasFloatation() {
        return floatEffectValueModifier != 0 || floatEffectValue != 0;
    }

}
