package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import official.sketchbook.Main;
import official.sketchbook.game.items.Sonar;
import official.sketchbook.game.items.Flashlight;
import official.sketchbook.game.items.GrapplingHook;
import official.sketchbook.game.items.Sensor;
import official.sketchbook.game.components_related.detection.DetectionGrid;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import official.sketchbook.game.components_related.inventory.InventoryComponent;
import official.sketchbook.game.components_related.interfaces.interaction.InteractableObjectII;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import official.sketchbook.game.screen_related.utils.MenuPanel;
import official.sketchbook.game.util.values.ControlKeys;
import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;

import static official.sketchbook.game.components_related.inventory.InventoryComponent.PAGE_SIZE;

public final class InventoryHud extends MenuPanel {
    private static final Color PANEL = Color.valueOf("091A25EB"), TILE = Color.valueOf("162E3AF5"),
        EDGE = Color.valueOf("375361"), ACCENT = Color.valueOf("66E3DC"), MUTED = Color.valueOf("A8C3CE"),
        ACTIVE = Color.valueOf("ABEE91"), SELECTED = Color.valueOf("194B51"), WARN = Color.valueOf("FFBD83");
    private static final Color BAG = Color.valueOf("091A258F"), SLOT = Color.valueOf("162E3A88"),
        FOCUS = Color.valueOf("194B51BB");
    private final SensorPanel mapPanel = new SensorPanel();
    private final Color tint = new Color(Color.WHITE);
    private final GlyphLayout layout = new GlyphLayout();
    private final Texture pixel = skin.get("pixel", Texture.class);
    private final Batch batch = stage.getBatch();

    public InventoryHud(Main app) {
        super(app, new ExtendViewport(800, 480), 12);
    }

    public boolean overSensorPanel() { return mapPanel.containsPointer(stage.getViewport()); }

    private void box(float x, float y, float w, float h, Color color) {
        batch.setColor(color);
        batch.draw(pixel, x, y, w, h);
    }

    private void text(String value, float x, float y, float width, int align, Color color) {
        layout.setText(style.font, value, 0, value.length(), color, width, align, false, "...");
        style.font.draw(batch, layout, x, y);
    }

    private static String key(int code) { return Input.Keys.toString(code); }

    public void draw(SurvivalMetricsComponent metrics, InventoryComponent inventory, InteractableObjectII target) {
        var viewport = stage.getViewport();
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        float width = viewport.getWorldWidth(), height = viewport.getWorldHeight();
        float x = width - 194, y = height - 14;
        for (var metric : metrics.values()) {
            if (!metric.visible()) continue;
            if (y < 158) { y = height - 14; x -= 184; }
            Color.rgb888ToColor(tint, metric.rgb());
            box(x, y - 32, 178, 32, PANEL);
            text(metric.name(), x + 9, y - 6, 92, Align.left, MUTED);
            text(number(metric.value()) + " / " + number(metric.max()), x + 100, y - 6, 69, Align.right, Color.WHITE);
            box(x + 9, y - 25, 160, 4, EDGE);
            box(x + 9, y - 25, 160 * metric.fraction(), 4, tint);
            y -= 34;
        }
        var sensor = inventory.sensor();
        if (sensor != null) {
            float top = y - 4;
            if (top < 338) { x -= 184; top = height - 14; }
            mapPanel.layout(viewport, x, top);
            drawMap(sensor, mapPanel.left, mapPanel.top);
        }
        boolean utility = inventory.page() < 0;
        boolean compact = utility && inventory.size(true) <= 4;
        if (target != null) {
            float bottom = compact ? (inventory.size(true) == 0 ? 50 : 69) : 98;
            if (compact && !inventory.notice().isEmpty()) bottom += 22;
            String hint = target.interactionHint();
            String prompt = "[" + key(ControlKeys.interact) + "] " + (hint.isEmpty() ? "Interagir" : hint);
            box(width / 2 - 115, bottom, 230, 24, PANEL);
            text(prompt, width / 2 - 110, bottom + 17, 220, Align.center, ACCENT);
        }
        if (compact) {
            drawShortcuts(inventory, sensor, width);
            batch.setColor(Color.WHITE);
            batch.end();
            return;
        }
        int start = utility ? 0 : inventory.page() * PAGE_SIZE;
        int count = utility ? inventory.size(true) : Math.min(PAGE_SIZE, inventory.capacity(false) - start);
        float span = Math.max(utility ? 394 : 350, count * 54 + 12);
        x = (width - span) / 2;
        box(x, 12, span, 80, BAG);
        text(utility ? "UTILITÁRIO" : "MOCHILA   " + (inventory.page() + 1) + "/" +
            ((inventory.capacity(false) + PAGE_SIZE - 1) / PAGE_SIZE), x + 10, 87, 123, Align.left, ACCENT);
        String status = inventory.notice();
        boolean warning = !status.isEmpty();
        if (!warning && inventory.selected() != null) status = inventory.selected().name;
        text(status, x + 126, 87, span - 252, Align.center, warning ? WARN : Color.WHITE);
        text(key(ControlKeys.inventory) + "   " + inventory.size(false) + " / " + inventory.capacity(false),
            x + span - 126, 87, 114, Align.right, MUTED);
        for (int i = 0; i < count; i++) {
            float sx = (width - count * 54) / 2 + i * 54 + 2;
            var item = inventory.item(utility, start + i);
            boolean selected = item != null && item == inventory.selected();
            box(sx, 32, 50, 37, selected ? FOCUS : SLOT);
            box(sx, 32, 50, 2, selected ? ACCENT : EDGE);
            text(key(ControlKeys.slots[i]), sx + 4, 67, 22, Align.left, selected ? ACCENT : MUTED);
            if (item == null) continue;
            if (inventory.active(item)) box(sx + 23, 60, 6, 6, ACTIVE);
            var icon = item.icon.isBlank() ? null : BlueprintImages.get(item.icon);
            if (icon == null) text(item.name, sx + 2, 50, 46, Align.center, Color.WHITE);
            else {
                float scale = Math.min(44f / icon.getWidth(), 19f / icon.getHeight());
                float w = icon.getWidth() * scale, h = icon.getHeight() * scale;
                batch.setColor(Color.WHITE);
                batch.draw(icon, sx + 25 - w / 2, 44 - h / 2, w, h);
            }
        }
        String hint = "Número  Mover p/ utilitário     " + key(ControlKeys.inventory) + "  Próxima / fechar";
        if (utility) hint = utilityHint(inventory, sensor);
        text(hint, x + 8, 26, span - 16, Align.center, MUTED);
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void drawShortcuts(InventoryComponent inventory, Sensor sensor, float width) {
        int n = inventory.size(true);
        float span = n == 0 ? 150 : Math.max(394, n * 100 + 120);
        float x = (width - span) / 2;
        float y = n > 0 ? 31 : 12;
        box(x, 12, span, y + 18, BAG);
        float step = (span - 126) / Math.max(1, n);
        for (int i = 0; i < n; i++) {
            var item = inventory.item(true, i);
            float left = x + step * i;
            boolean focus = item == inventory.selected();
            box(left + 2, y, step - 4, 26, focus ? FOCUS : SLOT);
            box(left + 2, y, step - 4, 2, focus ? ACCENT : EDGE);
            text(key(ControlKeys.slots[i]), left + 9, y + 18, 16, Align.left, ACCENT);
            float available = step - 39;
            var icon = item.icon.isBlank() ? null : BlueprintImages.get(item.icon);
            if (icon == null) text(item.name, left + 24, y + 18, available, Align.left, Color.WHITE);
            else {
                float scale = Math.min(available / icon.getWidth(), 22f / icon.getHeight());
                batch.setColor(Color.WHITE);
                batch.draw(icon, left + 24, y + 14 - icon.getHeight() * scale / 2,
                    icon.getWidth() * scale, icon.getHeight() * scale);
            }
            if (inventory.active(item)) box(left + step - 12, y + 11, 6, 6, ACTIVE);
        }
        text(key(ControlKeys.inventory) + "  Mochila  " + inventory.size(false) + "/" + inventory.capacity(false),
            x + span - 122, y + 18, 115, Align.center, MUTED);
        if (n > 0) text(utilityHint(inventory, sensor), x + 4, 26, span - 8, Align.center, MUTED);
        if (!inventory.notice().isEmpty())
            text(inventory.notice(), x, y + 45, span, Align.center, WARN);
    }

    private String utilityHint(InventoryComponent inventory, Sensor sensor) {
        String store = "Shift+1-9 Guardar";
        if (inventory.selected() == null) return "Número  Selecionar     " + store;
        if (inventory.current() instanceof GrapplingHook hook)
            return hook.active() ? key(ControlKeys.use) + " / " + key(ControlKeys.jump) + " Soltar   " + key(ControlKeys.dir_up)
                + " Recolher   " + key(ControlKeys.dir_down) + " Estender   " + number(hook.length()) + " m"
                : "Mire com o mouse    " + key(ControlKeys.use) + " Disparar    " + key(ControlKeys.store) + " Mochila";
        if (sensor instanceof Flashlight lamp)
            return actionHint(sensor) + key(ControlKeys.secondaryUse) + (lamp.profile().mouseAim ? " Fixar" : " Mirar com mouse")
                + "    " + key(ControlKeys.unselect) + " Desmarcar    " + key(ControlKeys.store) + " Mochila";
        return actionHint(sensor) + key(ControlKeys.unselect) + " Desmarcar    "
            + key(ControlKeys.store) + " Mochila    " + store;
    }

    private String actionHint(Sensor sensor) {
        return key(ControlKeys.use) + (sensor instanceof Sonar ? " Pulso    " + key(ControlKeys.secondaryUse) + " Auto    "
            : sensor != null && sensor.active() ? " Desligar    " : " Ligar    ");
    }

    private void drawMap(Sensor sensor, float x, float top) {
        var profile = sensor.profile();
        var grid = sensor.grid();
        float size = mapPanel.size;
        float radius = grid.mapped() ? grid.range() : profile.range;
        Sonar pulse = sensor instanceof Sonar sonar && sonar.scanned() ? sonar : null;
        float span = radius;
        if (pulse != null) {
            float offset = Math.max(Math.abs(pulse.scan().vertices[0] - grid.originX()),
                Math.abs(pulse.scan().vertices[1] - grid.originY()));
            span = Math.max(radius, (pulse.echoes().extent() + offset) * 1.04f);
        }
        float cell = size / DetectionGrid.SIZE * radius / span;
        float bottom = top - 19 - size, inset = (size - cell * DetectionGrid.SIZE) / 2;
        float left = x + 7 + inset;
        box(x, bottom - 18, size + 14, size + 37, PANEL);
        text(sensor instanceof Sonar ? "SONAR" : "LANTERNA", x + 7, top - 6, 78, Align.left, ACCENT);
        text((sensor instanceof Sonar && sensor.active() ? "AUTO " : "") + number(span) + " m",
            x + 70, top - 6, size - 63, Align.right, MUTED);
        box(x + 7, bottom, size, size, TILE);
        float gridBottom = bottom + inset;
        for (int j = 0; j < DetectionGrid.SIZE; j++) {
            for (int i = 0; i < DetectionGrid.SIZE; i++) {
                var contact = grid.cell(i, j);
                if (contact == DetectionGrid.Contact.UNKNOWN) continue;
                int start = i;
                while (i + 1 < DetectionGrid.SIZE && grid.cell(i + 1, j) == contact) i++;
                float width = (i - start + 1) * cell;
                if (contact == DetectionGrid.Contact.CLEAR) {
                    box(left + start * cell, gridBottom + j * cell, width, cell, SELECTED);
                    continue;
                }
                int rgb = switch (contact) {
                    case ENTITY -> profile.entity.packed();
                    case MOVABLE -> profile.movable.packed();
                    default -> profile.structure.packed();
                };
                Color.rgb888ToColor(tint, rgb);
                box(left + start * cell, gridBottom + j * cell, width, cell, tint);
            }
        }
        for (int i = 0; i < DetectionGrid.SIZE; i += 5) {
            float line = (i + .5f) * size / DetectionGrid.SIZE;
            box(x + 7 + line, bottom, 1, size, EDGE);
            box(x + 7, bottom + line, size, 1, EDGE);
        }
        if (pulse != null) drawHulls(pulse, x + 7 + size / 2, bottom + size / 2, cell * DetectionGrid.RADIUS / radius);
        int px = grid.mapped() ? sensor.playerX() : DetectionGrid.RADIUS;
        int py = grid.mapped() ? sensor.playerY() : DetectionGrid.RADIUS;
        float markerX = left + (px + .5f) * cell, markerY = gridBottom + (py + .5f) * cell;
        float marker = Math.max(3, cell);
        boolean inside = markerX >= x + 7 && markerX <= x + 7 + size
            && markerY >= bottom && markerY <= bottom + size;
        if (inside) {
            float mx = markerX - marker / 2, my = markerY - marker / 2;
            box(mx - 2, my - 2, marker + 4, marker + 4, PANEL);
            Color.rgb888ToColor(tint, profile.player.packed());
            box(mx, my, marker, marker, tint);
        }
        String status;
        if (sensor.blocked()) status = "Sem energia";
        else if (!inside) status = "Fora do mapa";
        else if (sensor instanceof Sonar sonar) status = !sonar.scanned() ? "Aguardando pulso"
            : sonar.cooldown() > 0 ? number(sonar.cooldown()) + " s" : "Último pulso";
        else status = (sensor.active() ? "Ligada" : "Desligada")
            + (sensor instanceof Flashlight lamp && lamp.profile().mouseAim ? " / Mouse" : " / Fixa");
        text("//", x + 4, bottom - 4, 18, Align.center, ACCENT);
        text(status, x + 22, bottom - 4, size - 21, Align.center, sensor.blocked() ? WARN : MUTED);
    }

    private void drawHulls(Sonar sonar, float cx, float cy, float scale) {
        var hulls = sonar.echoes();
        cx += (sonar.scan().vertices[0] - sonar.grid().originX()) * scale;
        cy += (sonar.scan().vertices[1] - sonar.grid().originY()) * scale;
        Color.rgb888ToColor(tint, sonar.profile().movable.packed());
        batch.setColor(tint);
        float front = sonar.waveRadius();
        for (int i = 0; i < hulls.lineCount(); i++) {
            var line = hulls.line(i);
            if (front < sonar.profile().range && front < line.distance) continue;
            batch.draw(pixel, cx + line.x * scale, cy + line.y * scale - 1, 0, 1, line.length * scale, 2,
                1, 1, line.angle, 0, 0, pixel.getWidth(), pixel.getHeight(), false, false);
        }
    }

    private static String number(float value) {
        if (Math.abs(value) > 1_000_000) return Float.toString(value);
        return value == (int) value ? Integer.toString((int) value) : Float.toString(Math.round(value * 10) / 10f);
    }
}
