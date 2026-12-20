package official.sketchbook.game.components_related.player;

import com.badlogic.gdx.Input;
import official.sketchbook.engine.components.base.KeyBoundControllerComponent;
import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleControllerComponent;
import official.sketchbook.game.gameObject_related.player.Player;
import official.sketchbook.game.util.values.ControlKeys;

public class PlayerControllerComponent extends KeyBoundControllerComponent {

    private static final float MIN_SWIM_UP_SUBMERSION = 0.1f;

    public Player player;

    private boolean upPressed, downPressed, leftPressed, rightPressed;
    private int lastHorizontal;
    private boolean inputEnabled = true;

    public void setInputEnabled(boolean enabled) {
        if (inputEnabled && !enabled) {
            for (int key : keyBindings.keySet()) handleKeyUp(key);
            player.applyMovementInput(0, 0);
        }
        inputEnabled = enabled;
    }

    public PlayerControllerComponent(Player player) {
        this.player = player;

        this.bindKey(ControlKeys.dir_up, this::up);
        this.bindKey(ControlKeys.dir_down, this::down);
        this.bindKey(ControlKeys.dir_left, this::left);
        this.bindKey(ControlKeys.dir_right, this::right);
        this.bindKey(ControlKeys.jump, this::jump);
        this.bindKey(ControlKeys.interact, this::interact);

        // TODO: remover quando HUD de controller estiver implementado
        this.bindKey(Input.Keys.NUM_0, pressed -> { if (pressed) VehicleControllerComponent.PendingGroupInput.trigger(0); });
        this.bindKey(Input.Keys.NUM_1, pressed -> { if (pressed) VehicleControllerComponent.PendingGroupInput.trigger(1); });
        this.bindKey(Input.Keys.NUM_2, pressed -> { if (pressed) VehicleControllerComponent.PendingGroupInput.trigger(2); });
    }

    public void interact(boolean pressed) {
        if (pressed) {
            player.getTriggerC().onInteractPress();
        } else {
            player.getTriggerC().onInteractRelease();
        }
    }

    public void up(boolean pressed) {
//        this.upPressed = pressed;
    }

    public void down(boolean pressed) {
        this.downPressed = pressed;
    }

    public void jump(boolean pressed) {
        player.jump(!pressed);
    }

    public void left(boolean pressed) {
        leftPressed = pressed;
        if (pressed) lastHorizontal = -1;
    }

    public void right(boolean pressed) {
        rightPressed = pressed;
        if (pressed) lastHorizontal = 1;
    }

    @Override
    public void update(float delta) {
        if (player == null || !inputEnabled) return;
        super.update(delta);

        int x = leftPressed && rightPressed ? lastHorizontal : direction(leftPressed, rightPressed);
        if (x != 0) player.getTransform().mirrorX = x < 0;

        int y = direction(downPressed, upPressed);
        if (player.getLiquidInteractionC().isInLiquid() && !canSwimUp()) {
            y = Math.min(y, 0);
            var axis = player.getMoveC().dataComponent.yAxis;
            if (axis.velocity > 0) {
                axis.resetMovement();
                var body = player.getBody();
                var velocity = body.getLinearVelocity();
                if (velocity.y > 0) body.setLinearVelocity(velocity.x, 0);
            }
        }
        player.applyMovementInput(x, y);
    }

    public boolean canSwimUp() {
        return player.getLiquidInteractionC().isSubmergedAtLeast(MIN_SWIM_UP_SUBMERSION);
    }

    private static int direction(boolean negative, boolean positive) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    @Override
    public void initObject() {}

    public void nullifyReferences() {
        player = null;
    }

}
