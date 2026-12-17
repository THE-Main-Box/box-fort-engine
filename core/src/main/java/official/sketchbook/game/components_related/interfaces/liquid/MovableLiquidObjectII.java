package official.sketchbook.game.components_related.interfaces.liquid;

import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.MovableObjectII;
import official.sketchbook.engine.components.objects.AxisMovementData;
import official.sketchbook.engine.components.objects.MovementDataComponent;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;

/** Movimento em líquido para objetos que usam os eixos do MovementComponent. */
public interface MovableLiquidObjectII extends MovableObjectII, PhysicalLiquidInteractableObjectII {

    /** Objetos passivos não precisam fornecer propulsão. */
    default float getBaseAcceleration() {
        return 0f;
    }

    default void applyMovementInput(int x, int y) {
        var movement = getMoveC().dataComponent;
        float acceleration = getBaseAcceleration();
        movement.xAxis.canAccelerate = x != 0;
        movement.xAxis.acceleration = x * acceleration;
        if (getLiquidInteractionC().isInLiquid()) {
            movement.yAxis.acceleration = y * acceleration;
        }
    }

    /** A resistência é sempre relativa aos valores de entrada, inclusive ao trocar de líquido. */
    default void applyLiquidMovement(MovementDataComponent base, LiquidData liquid) {
        float drag = liquid == null ? 0f : Math.max(0f, liquid.drag);
        var movement = getMoveC().dataComponent;
        applyResistance(movement.xAxis, base.xAxis, drag);
        applyResistance(movement.yAxis, base.yAxis, drag);
    }

    private static void applyResistance(AxisMovementData axis, AxisMovementData base, float drag) {
        // updateAxis já divide a aceleração por (1 + weightFactor).
        axis.weightFactor = base.weightFactor + drag;
        float scale = 1f / (float) Math.sqrt(1f + drag);
        axis.maxMoveVel = base.maxMoveVel * scale;
        axis.maxVel = base.maxVel * scale;
    }

    @Override
    default void onLiquidEnter() {}

    @Override
    default void onLiquidExit() {
        getMoveC().dataComponent.yAxis.cleanAcceleration();
    }

    @Override
    default void inLiquidUpdate() {}
}
