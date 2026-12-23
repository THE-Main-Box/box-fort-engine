package official.sketchbook.game.components_related.player;

import com.badlogic.gdx.Input;
import official.sketchbook.game.util.values.ControlKeys;

/** Merge sources before key edge detection. A drag that starts on the HUD stays there. */
public final class EquipmentButtons {
    private boolean primary, secondary;

    public void update(Input input, boolean allowPress) {
        primary = read(input, ControlKeys.primaryButton(), primary, allowPress);
        secondary = read(input, ControlKeys.secondaryButton(), secondary, allowPress);
    }

    private static boolean read(Input input, int button, boolean held, boolean allowPress) {
        if (input.isButtonJustPressed(button)) return allowPress;
        return held && input.isButtonPressed(button);
    }

    public boolean pressed(int key, boolean keyboard) {
        return keyboard || (key == ControlKeys.use && primary) || (key == ControlKeys.secondaryUse && secondary);
    }

    public void clear() { primary = secondary = false; }
}
