package official.sketchbook.game.util.values;

import com.badlogic.gdx.Input;

public class ControlKeys {

    public static int dir_up = Input.Keys.W;
    public static int dir_down = Input.Keys.S;

    public static int dir_left = Input.Keys.A;
    public static int dir_right = Input.Keys.D;

    public static int jump = Input.Keys.SPACE;

    public static int recharge = Input.Keys.R;

    public static int interact = Input.Keys.E;

    private static int primaryButton = Input.Buttons.LEFT;

    public static void setPrimaryButton(int button) {
        if (button != Input.Buttons.LEFT && button != Input.Buttons.RIGHT)
            throw new IllegalArgumentException("Primary mouse button must be LEFT or RIGHT");
        primaryButton = button;
    }

    public static int primaryButton() { return primaryButton; }
    public static int secondaryButton() {
        return primaryButton == Input.Buttons.LEFT ? Input.Buttons.RIGHT : Input.Buttons.LEFT;
    }

    public static int use = Input.Keys.F;
    public static int secondaryUse = Input.Keys.R;
    public static int unselect = Input.Keys.Q;
    public static int inventory = Input.Keys.TAB;
    public static int store = Input.Keys.T;
    public static final int[] slots = {
        Input.Keys.NUM_1, Input.Keys.NUM_2, Input.Keys.NUM_3,
        Input.Keys.NUM_4, Input.Keys.NUM_5, Input.Keys.NUM_6,
        Input.Keys.NUM_7, Input.Keys.NUM_8, Input.Keys.NUM_9
    };

    // redefinir uma tecla
    public static void setKey(String action, int newKey) {
        action = action.toLowerCase(java.util.Locale.ROOT);
        if (action.matches("slot_[1-9]")) {
            slots[action.charAt(5) - '1'] = newKey;
            return;
        }
        switch (action) {
            case "use": use = newKey; break;
            case "secondary_use": secondaryUse = newKey; break;
            case "unselect": unselect = newKey; break;
            case "inventory": inventory = newKey; break;
            case "store": store = newKey; break;
            case "move_up": dir_up = newKey; break;
            case "move_down": dir_down = newKey; break;
            case "interact": interact = newKey; break;
            case "recharge": recharge = newKey; break;
            case "move_left":
                dir_left = newKey;
                break;
            case "move_right":
                dir_right = newKey;
                break;
            case "jump":
                jump = newKey;
                break;
        }
    }

}
