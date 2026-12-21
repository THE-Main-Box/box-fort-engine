package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.*;

import java.util.ArrayList;
import java.util.List;

/** Percorre controles visíveis na ordem das linhas. Campos mantêm as setas para edição de texto. */
public final class PanelNavigation {
    private Actor cursor;
    private final Group panel;

    public PanelNavigation(Group panel) { this.panel = panel; }

    public void reset() {
        if (cursor != null) cursor.setColor(1,1,1,1);
        cursor = null;
    }

    public boolean key(int key) {
        int direction = switch (key) {
            case Keys.DOWN, Keys.RIGHT -> 1;
            case Keys.UP, Keys.LEFT -> -1;
            default -> 0;
        };
        if (direction == 0 && key != Keys.ENTER) return false;
        var controls = new ArrayList<Actor>();
        collect(panel, controls);
        if (controls.isEmpty()) return false;
        int index = controls.indexOf(cursor);
        if (direction == 0 && index >= 0) {
            if (cursor instanceof Button button) {
                boolean events = button.getProgrammaticChangeEvents();
                if (events) button.toggle();
                else button.fire(new com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent());
            }
            else panel.getStage().setKeyboardFocus(cursor);
            return true;
        }
        reset();
        cursor = controls.get(Math.max(0, Math.min(controls.size()-1, index + direction)));
        cursor.setColor(.55f, .84f, 1, 1);
        var pane = cursor.firstAscendant(ScrollPane.class);
        if (pane != null) {
            var point = cursor.localToAscendantCoordinates(pane.getActor(), new Vector2());
            pane.scrollTo(point.x, point.y, cursor.getWidth(), cursor.getHeight());
        }
        return true;
    }

    private static void collect(Group parent, List<Actor> result) {
        for (var actor : parent.getChildren()) {
            if (!actor.isVisible()) continue;
            if (actor instanceof Button button) {
                if (!button.isDisabled()) result.add(button);
            } else if (actor instanceof TextField field) {
                if (!field.isDisabled()) result.add(field);
            } else if (actor instanceof Group group) collect(group, result);
        }
    }
}
