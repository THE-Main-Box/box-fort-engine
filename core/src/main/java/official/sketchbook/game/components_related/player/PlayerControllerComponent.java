package official.sketchbook.game.components_related.player;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import official.sketchbook.engine.components.base.KeyBoundControllerComponent;
import official.sketchbook.game.components_related.vehicle.pieces.logical.VehicleControllerComponent;
import official.sketchbook.game.gameObject_related.player.Player;
import official.sketchbook.game.components_related.interfaces.interaction.Climbable;
import official.sketchbook.game.components_related.interfaces.interaction.ProximityInteractableObjectII;
import official.sketchbook.game.components_related.movement.ClimbMotion;
import official.sketchbook.game.util.values.ControlKeys;
import official.sketchbook.game.items.GrapplingHook;
import official.sketchbook.game.items.AnchoredTool;

import static official.sketchbook.PhysicsConfiguration.toMeters;

public class PlayerControllerComponent extends KeyBoundControllerComponent {

    private static final float MIN_SWIM_UP_SUBMERSION = 0.1f;

    public Player player;

    private final ClimbMotion motion = new ClimbMotion();
    private static final float CONTACT_GRACE_SECONDS = .10f;
    private float missingContact;
    private Climbable support;
    private boolean upPressed, downPressed, leftPressed, rightPressed;
    private int lastHorizontal;
    private boolean inputEnabled = true;
    private final EquipmentButtons buttons = new EquipmentButtons();

    public void updateMouseButtons(boolean allowPress) {
        if (inputEnabled) buttons.update(Gdx.input, allowPress);
    }

    @Override protected boolean isBindingPressed(int key) {
        return buttons.pressed(key, super.isBindingPressed(key));
    }

    public void setInputEnabled(boolean enabled) {
        if (inputEnabled && !enabled) {
            buttons.clear();
            player.getInventoryC().cancelInput();
            support = null;
            terminalRequest = null;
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

        var inventory = player.getInventoryC();
        for (int i = 0; i < ControlKeys.slots.length; i++) {
            int index = i;
            bindKey(ControlKeys.slots[i], pressed -> {
                if (pressed) inventory.shortcut(index, Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
                    || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT));
            });
        }
        bindKey(ControlKeys.use, inventory::use);
        bindKey(ControlKeys.secondaryUse, inventory::secondaryUse);
        bindKey(ControlKeys.inventory, pressed -> { if (pressed) inventory.nextPage(); });
        bindKey(ControlKeys.unselect, pressed -> { if (pressed) inventory.unselect(); });
        bindKey(ControlKeys.store, pressed -> { if (pressed) inventory.storeSelected(); });

    }

    private VehicleControllerComponent terminalRequest;

    public void leaveRoom() {
        support = null;
        terminalRequest = null;
    }

    public void requestTerminal(VehicleControllerComponent terminal) {
        if (inputEnabled) terminalRequest = terminal;
    }

    public VehicleControllerComponent takeTerminalRequest() {
        var request = terminalRequest;
        terminalRequest = null;
        return request;
    }

    public void climb(Climbable target) {
        if (!inputEnabled || Boolean.TRUE.equals(keyStates.get(ControlKeys.jump)) || target == null || !player.getTriggerC().inRange(target) || !target.canInteract()) return;
        motion.reset();
        missingContact = 0;
        support = target;
        player.applyMovementInput(0,0);
        var data = player.getMoveC().dataComponent;
        data.xAxis.resetMovement();
        data.yAxis.resetMovement();
    }

    public boolean isClimbing() { return support != null; }

    private boolean supported(float delta) {
        if (!support.canInteract()) return false;
        if (player.getTriggerC().inRange(support)) {
            missingContact = 0;
            return true;
        }
        // The vehicle sensor and its physical body can be one simulation step apart.
        missingContact += delta;
        var size = player.getTransform().dimensions;
        float reach = toMeters(Math.max(size.x,size.y));
        return missingContact <= CONTACT_GRACE_SECONDS && motion.withinReach(player.getBody(),support,reach);
    }

    public void interact(boolean pressed) {
        if (pressed && support != null) {
            var nearby = player.getTriggerC().nearest(ProximityInteractableObjectII.class);
            if (nearby != null && nearby != support) nearby.interact(player);
            else support = null;
            return;
        }
        if (pressed) {
            player.getTriggerC().onInteractPress();
        } else {
            player.getTriggerC().onInteractRelease();
        }
    }

    private boolean hooked() {
        return player.isHooked();
    }

    public void up(boolean pressed) {
        upPressed = pressed;
        if (pressed && support == null && !hooked()) climb(player.getTriggerC().nearest(Climbable.class));
    }

    public void down(boolean pressed) {
        downPressed = pressed;
        if (pressed && support == null && !hooked()) climb(player.getTriggerC().nearest(Climbable.class));
    }

    public void jump(boolean pressed) {
        if (pressed && player.getInventoryC().current() instanceof AnchoredTool<?> tool) {
            boolean wasHooked = hooked(); // precisa ser lido antes do detach
            tool.detach();
            if (wasHooked) {
                support = null;
                player.getJumpC().jumpFromSupport();
                return;
            }
        }
        if (pressed && support != null) {
            boolean canRelease = supported(0);
            var current = support;
            support = null;
            if (canRelease) {
                motion.release(player.getBody(), current);
                player.getMoveC().dataComponent.yAxis.resetMovement();
                player.getJumpC().jumpFromSupport();
                return;
            }
        }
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
        var inventory = player.getInventoryC();
        boolean onCable = hooked();
        if (onCable) {
            support = null;
            var hook = (GrapplingHook) inventory.current();
            hook.setCableInput(inventory.page() < 0 ? direction(upPressed, downPressed) : 0);
        }
        if (support != null) {
            int climbDirection = direction(downPressed,upPressed);
            if ((x != 0 && climbDirection == 0) || !supported(delta)) support = null;
            else {
                var walk = player.getMoveC().dataComponent.xAxis;
                float speed = toMeters(Math.min(walk.maxMoveVel,walk.maxVel));
                boolean atEnd = motion.move(player.getBody(),support,climbDirection,speed,delta);
                if (!atEnd || x == 0) return;
                support = null;
            }
        }
        int y = downPressed && !onCable ? -1 : 0;
        if (player.getLiquidInteractionC().isInLiquid() && !canSwimUp()) {
            var axis = player.getMoveC().dataComponent.yAxis;
            if (axis.velocity > 0) {
                axis.resetMovement();
                var body = player.getBody();
                var velocity = body.getLinearVelocity();
                if (velocity.y > 0) body.setLinearVelocity(velocity.x, 0);
            }
        }
        player.applyMovementInput(x, y);
        if (!onCable && !player.getLiquidInteractionC().isSubmergedAtLeast(.5f)
            && !Boolean.TRUE.equals(keyStates.get(ControlKeys.jump)))
            player.getStepUpC().request(x, direction(downPressed, upPressed));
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
        support = null;
        player = null;
    }

}
