package official.sketchbook.game.screen_related.utils;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class JsonFileList extends ScrollPane {
    private Label selected;
    private final List<Runnable> choices = new java.util.ArrayList<>();
    private int cursor = -1;

    public void navigate(int step) {
        if (choices.isEmpty()) return;
        choices.get(Math.max(0, Math.min(choices.size() - 1, cursor + step))).run();
        if (selected != null) scrollTo(0, selected.getY(), 0, selected.getHeight());
    }
    private final Table rows = new Table();
    private final Label.LabelStyle labels = new Label.LabelStyle();

    public JsonFileList(Skin skin, BitmapFont font) {
        super(null, new ScrollPaneStyle());
        labels.font = font;
        labels.fontColor = Color.valueOf("D8DBDF");
        getStyle().vScrollKnob = skin.newDrawable("pixel", Color.GRAY);
        getStyle().vScrollKnob.setMinWidth(6);
        getStyle().vScrollKnob.setMinHeight(24);
        setFadeScrollBars(false);
        setScrollingDisabled(true, false);
        rows.top().left().pad(6, 10, 6, 8);
        rows.defaults().minHeight(22);
        setActor(rows);
    }

    public void setFont(BitmapFont font) {
        labels.font = font;
        for (var row : rows.getChildren()) ((Label) row).setStyle(labels);
    }

    public void list(FileHandle directory) {
        list(directory, file -> true, file -> {});
    }

    public void list(FileHandle directory, Predicate<FileHandle> filter, Consumer<FileHandle> onSelect) {
        list(directory, filter, onSelect, () -> true);
    }

    public void list(FileHandle directory, Predicate<FileHandle> filter, Consumer<FileHandle> onSelect,
                     java.util.function.BooleanSupplier canSelect) {
        selected = null;
        cursor = -1;
        choices.clear();
        rows.clearChildren();
        setScrollY(0);
        updateVisualScroll();
        if (!directory.exists()) {
            addRow("No JSON files");
            return;
        }
        var root = directory.file().toPath();
        try (var paths = Files.walk(root)) {
            List<Path> names = paths
                .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                .filter(path -> Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS))
                .filter(path -> filter.test(new FileHandle(path.toFile())))
                .map(root::relativize)
                .sorted(Comparator.comparing(Path::getParent, Comparator.nullsFirst(Comparator.naturalOrder()))
                    .thenComparing(Path::toString, String.CASE_INSENSITIVE_ORDER))
                .toList();
            if (names.isEmpty()) addRow("No JSON files");
            Path folder = null;
            for (Path name : names) {
                if (!Objects.equals(folder, name.getParent())) {
                    folder = name.getParent();
                    if (folder != null) {
                        Label heading = label(folder + "/");
                        heading.setColor(Color.valueOf("EAC68B"));
                        rows.add(heading).colspan(2).growX().padTop(4).row();
                    }
                }
                Label icon = label("{}");
                icon.setColor(Color.valueOf("89BCE6"));
                rows.add(icon).width(18).padLeft(folder == null ? 0 : 12);
                Label entry = label(name.getFileName().toString());
                int index = choices.size();
                Runnable choose = () -> {
                    if (!canSelect.getAsBoolean()) return;
                    cursor = index;
                    if (selected != null) selected.setColor(Color.WHITE);
                    selected = entry;
                    entry.setColor(Color.SKY);
                    onSelect.accept(directory.child(name.toString()));
                };
                choices.add(choose);
                var listener = new ClickListener() {
                    @Override public void clicked(InputEvent event, float x, float y) { choose.run(); }
                };
                icon.addListener(listener);
                entry.addListener(listener);
                rows.add(entry).growX().row();
            }
        } catch (IOException | UncheckedIOException | SecurityException error) {
            addRow("Unable to list files");
        }
    }

    private void addRow(String message) {
        rows.add(label(message)).colspan(2).growX().row();
    }

    private Label label(String path) {
        Label label = new Label(path, labels);
        label.setWrap(true);
        return label;
    }
}
