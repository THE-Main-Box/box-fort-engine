package official.sketchbook.game.components_related.player;

import com.badlogic.gdx.Input;
import official.sketchbook.engine.components.base.KeyBoundControllerComponent;
import official.sketchbook.engine.util.enumerators.Direction;
import official.sketchbook.game.components_related.vehicle.VehicleControllerComponent;
import official.sketchbook.game.gameObject_related.player.Player;
import official.sketchbook.game.util.values.ControlKeys;

public class PlayerControllerComponent extends KeyBoundControllerComponent {

    public Player player;

    private float accelToApply = 100;

    private boolean
        upPressed = false,
        downPressed = false,
        leftPressed = false,
        rightPressed = false;

    private Direction lastDirectionPressed = Direction.STILL;

    // Estado anterior armazenado para compara��o
    private Direction lastAppliedDirection = Direction.STILL;
    private float lastAppliedAccel = 0;
    private boolean lastCanAccelerate = false;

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
        this.upPressed = pressed;
    }

    public void down(boolean pressed) {
        this.downPressed = pressed;
    }

    public void jump(boolean pressed) {
        player.jump(!pressed);
    }

    public void left(boolean pressed) {
        if (leftPressed == pressed) return;
        leftPressed = pressed;
        if (pressed) lastDirectionPressed = Direction.LEFT;
    }

    public void right(boolean pressed) {
        if (rightPressed == pressed) return;
        rightPressed = pressed;
        if (pressed) lastDirectionPressed = Direction.RIGHT;
    }

    @Override
    public void update(float delta) {
        super.update(delta);
        if (player == null) return;

        updateMovement();
    }

    @Override
    public void initObject() {
    }

    private void updateMovement() {
        Direction movementDirection;

        // L�gica de dire��o com early exit
        if (leftPressed && !rightPressed) {
            movementDirection = Direction.LEFT;
        } else if (!leftPressed && rightPressed) {
            movementDirection = Direction.RIGHT;
        } else if (!leftPressed && !rightPressed) {
            movementDirection = Direction.STILL;
        } else {
            movementDirection = lastDirectionPressed;
        }

        // S� atualiza se houve mudan�a de dire��o
        if (movementDirection != lastAppliedDirection) {
            applyDirectionChange(movementDirection);
            lastAppliedDirection = movementDirection;
        }

//        if(upPressed) {
//            player.getLiquidInteractionC().setMass(
//                player.getLiquidInteractionC().getMass() - 0.1f
//            );
//        }else if(downPressed){
//            player.getLiquidInteractionC().setMass(
//                player.getLiquidInteractionC().getMass() + 0.1f
//            );
//        }
//
//        System.out.println(player.getLiquidInteractionC().getMass());
    }

    private void applyDirectionChange(Direction direction) {
        switch (direction) {
            case LEFT:
                player.getTransform().mirrorX = true;
                setXMovement(true, -accelToApply);
                break;
            case RIGHT:
                player.getTransform().mirrorX = false;
                setXMovement(true, accelToApply);
                break;
            case STILL:
                setXMovement(false, 0);
                break;
        }
    }

    private void setXMovement(boolean canAccelerate, float accel) {
        // S� faz setters se realmente algo mudou
        if (lastCanAccelerate != canAccelerate) {
            player.getMoveC().dataComponent.xAxis.canAccelerate = canAccelerate;
            lastCanAccelerate = canAccelerate;
        }

        if (lastAppliedAccel != accel) {
            player.getMoveC().dataComponent.xAxis.acceleration = accel;
            lastAppliedAccel = accel;
        }
    }

    @Override
    public void executeDispose() {
        super.executeDispose();
    }

    public void nullifyReferences() {
        player = null;
    }

}
