package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import official.sketchbook.game.serialization.SaveSlots;
import official.sketchbook.game.util.path.SerializationPaths;

import java.io.IOException;
import java.util.List;
import java.util.function.BooleanSupplier;

final class SaveSlotSelector extends Table {
    private final BooleanSupplier canSwitch, startTest;
    private final Runnable refreshFiles;
    private final Skin skin;
    private final Label current;
    private final TextButton previous, next, test, delete;
    private List<Integer> slots = List.of();

    SaveSlotSelector(Skin skin, BooleanSupplier canSwitch, Runnable refreshFiles, BooleanSupplier startTest, Runnable deleteSave) {
        this.skin = skin;
        this.canSwitch = canSwitch;
        this.startTest = startTest;
        this.refreshFiles = refreshFiles;
        var style = skin.get(TextButton.TextButtonStyle.class);
        current = new Label("", new Label.LabelStyle(style.font, Color.valueOf("A9D7FF")));
        current.setAlignment(Align.center);
        current.setWrap(true);
        previous = button("<", () -> step(-1));
        next = button(">", () -> step(1));
        test = button("Test", this::testSelected);

        defaults().space(2).minHeight(28);
        add(previous).width(34);
        add(current).growX().colspan(2);
        add(next).width(34).row();
        add(button("New Save", () -> create(false))).colspan(2).growX();
        add(button("Empty Save", () -> create(true))).colspan(2).growX().row();
        delete = button("Delete Save", deleteSave);
        delete.getLabel().setColor(Color.valueOf("FFABA4"));
        add(test).colspan(2).growX();
        add(delete).colspan(2).growX();
    }

    void testSelected() {
        if (!canSwitch.getAsBoolean()) return;
        if (!SaveSlots.available().contains(SerializationPaths.World.CURRENT_SAVE_INDEX)) {
            refreshFiles.run();
            return;
        }
        String missing = SaveSlots.missingRequiredState();
        if (missing != null) {
            current.setText("Add " + missing);
            return;
        }
        if (!startTest.getAsBoolean()) current.setText("Save " + SerializationPaths.World.CURRENT_SAVE_INDEX + " failed");
    }

    private TextButton button(String text, Runnable action) {
        var button = new TextButton(text, skin);
        button.setProgrammaticChangeEvents(false);
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                button.setChecked(false);
                if (canSwitch.getAsBoolean()) action.run();
            }
        });
        return button;
    }

    void refresh() {
        slots = SaveSlots.available();
        int active = SerializationPaths.World.CURRENT_SAVE_INDEX;
        if (!slots.isEmpty() && !slots.contains(active)) SaveSlots.select(slots.get(0));
        setEnabled(previous, slots.size() > 1);
        setEnabled(next, slots.size() > 1);
        setEnabled(test, !slots.isEmpty());
        setEnabled(delete, !slots.isEmpty());
        current.setText(slots.isEmpty() ? "No saves" : "Save " + SerializationPaths.World.CURRENT_SAVE_INDEX);
    }

    private void setEnabled(TextButton button, boolean enabled) {
        button.setDisabled(!enabled);
        button.getColor().a = enabled ? 1f : .4f;
    }

    private void step(int direction) {
        int index = slots.indexOf(SerializationPaths.World.CURRENT_SAVE_INDEX);
        select(slots.get(Math.floorMod(index + direction, slots.size())));
    }

    private void create(boolean empty) {
        try {
            select(empty ? SaveSlots.createEmpty() : SaveSlots.create());
        } catch (IOException | RuntimeException error) {
            Gdx.app.error("Save", "Falha ao criar save", error);
            current.setText("Create failed");
        }
    }

    private void select(int slot) {
        try {
            SaveSlots.select(slot);
        } catch (IllegalArgumentException removed) {
            Gdx.app.error("Save", removed.getMessage());
        }
        refreshFiles.run();
    }

    void setFont(BitmapFont font) {
        current.getStyle().font = font;
        current.setStyle(current.getStyle());
        for (var actor : getChildren()) {
            if (actor instanceof TextButton button) button.setStyle(button.getStyle());
        }
    }
}
