package official.sketchbook.game;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.Input;
import official.sketchbook.game.util.values.ControlKeys;
import official.sketchbook.game.components_related.player.EquipmentButtons;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.game.components_related.player.BreathingComponent;
import official.sketchbook.game.components_related.detection.DetectionGrid.Contact;
import static official.sketchbook.game.util.values.SurvivalKeys.OXYGEN;
import static official.sketchbook.game.util.values.SurvivalKeys.LIFE;
import official.sketchbook.game.items.Sonar;
import official.sketchbook.game.items.Flashlight;
import official.sketchbook.game.serialization.editor.EnumCatalog;
import official.sketchbook.game.world_gen.serialization.world.GenerationStyle;
import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.util.serialization.persistance.SaveDataJson;
import official.sketchbook.game.components_related.inventory.InventoryComponent;
import official.sketchbook.game.components_related.survival.SurvivalMetricsComponent;
import official.sketchbook.game.serialization.editor.EditorDocument;
import official.sketchbook.game.world_gen.serialization.inventory.ItemBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerBlueprint;
import official.sketchbook.game.world_gen.serialization.player.PlayerState;

import java.nio.file.Files;
import static official.sketchbook.game.util.values.SurvivalKeys.ENERGY;

final class InventoryCheck {
    static void run() throws Exception {
        var player = new PlayerBlueprint();
        // Exercise transfer and migration with the original two-item inventory.
        player.inventory.utility.items.subList(2, 3).clear();
        var metrics = new SurvivalMetricsComponent();
        metrics.configure(player.survivalMetrics);
        float[] immersion = {1};
        var breathing = new BreathingComponent(metrics, () -> immersion[0]);
        breathing.update(5);
        assert metrics.get(OXYGEN).value() == 90;
        immersion[0] = .2f;
        breathing.update(1);
        assert metrics.get(OXYGEN).value() == 98;
        breathing.update(2);
        assert metrics.get(OXYGEN).value() == 100;

        immersion[0] = 1;
        metrics.get(OXYGEN).set(1);
        breathing.update(1.5f);
        assert metrics.get(LIFE).value() == 95;
        immersion[0] = 0;
        breathing.update(1);
        assert metrics.get(LIFE).value() == 95;
        immersion[0] = 1;
        breathing.update(30);
        assert metrics.depleted(LIFE);
        metrics.configure(player.survivalMetrics);
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        Box2D.init();
        StepUpCheck.run();
        VehicleEchoCheck.run();
        AnchorCheck.run();
        mouseButtons();
        var world = new World(new Vector2(), true);
        try {
            var source = world.createBody(new BodyDef());
            var inv = new InventoryComponent(metrics, () -> source, () -> false);
            inv.configure(player.inventory);
            assert inv.size(true) == 2 && inv.selected().name.equals("Sonar");
            assert Math.abs(inv.carriedMass() - .1f) < .0001f;
            assert inv.find("Lanterna").mass == ItemBlueprint.DEFAULT_MASS;
            var energy = metrics.get(ENERGY);
            inv.update(1);
            assert energy.value() == 100 && !((Sonar) inv.sensor()).scanned();
            var wall = obstacle(world, 2, 0, BodyDef.BodyType.StaticBody);
            var moving = obstacle(world, 0, 2, BodyDef.BodyType.DynamicBody);
            var entity = obstacle(world, -2, 0, BodyDef.BodyType.DynamicBody);
            entity.setUserData(new GameObjectTag(ObjectType.ENTITY, entity));
            inv.use(true);
            inv.use(false);
            var grid = inv.sensor().grid();
            assert energy.value() == 99 && ((Sonar) inv.sensor()).scanned();
            assert grid.cell(29,20) == Contact.UNKNOWN;
            inv.update(.2f);
            assert grid.cell(29,20) == Contact.UNKNOWN;
            inv.update(.3f);
            assert grid.cell(29,20) == Contact.STRUCTURE;
            assert grid.cell(20,29) == Contact.MOVABLE;
            assert grid.cell(11,20) == Contact.ENTITY;
            assert grid.cell(34,20) == Contact.UNKNOWN;
            moving.setTransform(0, 3, 0);
            inv.use(true);
            inv.use(false);
            assert grid.cell(20,29) == Contact.MOVABLE && energy.value() == 99;
            inv.secondaryUse(true);
            inv.secondaryUse(false);
            inv.update(1.5f);
            assert grid.cell(20,29) == Contact.UNKNOWN;
            inv.update(.9f);
            assert grid.cell(20,29) == Contact.CLEAR && grid.cell(20,34) == Contact.MOVABLE;
            var sonar = (Sonar) inv.sensor();
            assert sonar.active();
            assert inv.select(1) && inv.sensor() instanceof Flashlight;
            assert !sonar.active() && !sonar.visible();
            assert inv.sensor().grid() == grid;
            inv.use(true);
            inv.use(false);
            inv.update(.2f);
            assert inv.sensor().active();
            assert Math.abs(energy.value() - 97.9f) < .001f;
            assert grid.cell(11,20) == Contact.UNKNOWN;
            var lamp = (Flashlight) inv.sensor();
            lamp.profile().mapInterval = .25f;
            lamp.profile().player.red = 19;
            var support = ItemBlueprint.preset("support");
            support.category = "support";
            assert inv.collect(support, true) && !inv.select(2);
            inv.shortcut(2, true);
            assert inv.item(false, 0).id.equals("support");
            assert inv.sensor() == lamp && lamp.active();
            inv.drop(false, 0);
            long revision = lamp.scan().revision();
            inv.update(.01f);
            assert lamp.scan().revision() == revision;
            wall.setTransform(3, 0, 0);
            inv.update(.1f);
            assert grid.cell(38,20) == Contact.STRUCTURE;
            assert lamp.scan().revision() > revision;
            assert lamp.scan().samples.cell(38,20) == Contact.CLEAR;
            inv.update(.15f);
            assert grid.cell(38,20) == Contact.CLEAR;
            assert grid.cell(11,20) == Contact.UNKNOWN;
            lamp.profile().originX = .25f;
            lamp.profile().originY = -.1f;
            lamp.aimAt(.25f, 3);
            assert !lamp.profile().mouseAim && lamp.scan().directionX > .99f;
            inv.secondaryUse(true);
            inv.secondaryUse(false);
            inv.update(.01f);
            assert lamp.scan().directionY > .9999f;
            assert grid.originX() == .25f && grid.originY() == -.1f;
            assert lamp.scan().directionY > .99f && grid.cell(38,20) == Contact.UNKNOWN;
            assert grid.cell(20,38) == Contact.CLEAR;
            inv.secondaryUse(true);
            inv.secondaryUse(false);
            inv.update(.01f);
            assert lamp.scan().directionX > .99f;
            lamp.profile().mouseAim = true;
            assert inv.select(0);
            assert !lamp.active() && !lamp.visible() && !inv.sensor().active();
            float before = energy.value();
            inv.update(3);
            assert energy.value() == before;
            assert inv.select(1) && !inv.sensor().active();
            inv.use(true);
            assert inv.sensor().active();
            inv.unselect();
            inv.use(false);
            inv.update(3);
            assert inv.selected() == null && inv.sensor() == null && !lamp.active();
            assert energy.value() == before;
            assert inv.select(0);
            inv.secondaryUse(true);
            inv.secondaryUse(false);
            assert inv.active(inv.selected());
            var save = new PlayerState();
            save.player = player;
            player.inventory = inv.snapshot();
            var json = SaveDataJson.toJson(SaveMapper.document(save));
            inv.configure(PlayerState.fromSave(SaveDataJson.fromJson(json)).player.inventory);
            assert inv.active(inv.selected());
            assert inv.find("Lanterna").flashlight.mouseAim;
            assert inv.find("Lanterna").flashlight.player.red == 19;
            assert inv.find("Lanterna").flashlight.mapInterval == .25f;
            energy.set(0);
            inv.update(1);
            assert !inv.active(inv.selected()) && inv.sensor().blocked();
            inv.storeSelected();
            assert inv.size(false) == 1 && inv.sensor() == null;
            assert Math.abs(inv.carriedMass() - .1f) < .0001f;
            inv.nextPage();
            inv.shortcut(0);
            assert inv.size(false) == 0 && inv.size(true) == 2;
            inv.cancelInput();
            inv.drop(true, 0);
            var extra = ItemBlueprint.preset("Sonar");
            extra.id = "extra";
            assert inv.collect(extra, true) && inv.select(1);
            assert inv.select(0) && inv.selected().name.equals("Sonar");
            assert Math.abs(inv.carriedMass() - .1f) < .0001f;
            inv.unselect();
            assert inv.selected() == null;
            var rock = ItemBlueprint.preset("rock");
            assert inv.collect(rock, false) && !inv.collect(rock, false);
            assert !inv.transfer(false, 0) && inv.drop(false, 0).id.equals("rock");
        } finally {
            RayCastPool.getInstance(world).dispose();
            world.dispose();
        }

        var previous = SaveMapper.document(new PlayerBlueprint());
        var retired = previous.getSaveDataRequired("inventory").getSaveDataRequired("utility");
        var entries = retired.getList("items");
        entries.get(0).put("selected", false);
        entries.get(2).put("item_behavior", "MAG_BOOTS").put("selected", true);
        retired.putList("items", entries);
        var cleaned = SaveMapper.document(previous, PlayerBlueprint.class).inventory;
        assert cleaned.utility.items.size() == 2 && !cleaned.utility.items.get(0).selected;
        previous = SaveMapper.document(new PlayerBlueprint());
        var oldBag = previous.getSaveDataRequired("inventory").getSaveDataRequired("utility");
        var oldItems = new java.util.ArrayList<official.sketchbook.engine.util.serialization.instantiation.SaveData>();
        for (var name : java.util.List.of("Relay", "Pulse", "Heavy", "Support")) {
            var old = ItemBlueprint.preset(name).toSaveData();
            old.put("item_behavior", name.equals("Heavy") ? "HOLD" : name.equals("Pulse") ? "PULSE" : "TOGGLE")
                .put("energy_per_second", name.equals("Pulse") ? 0 : 2).put("pulse_cost", 5)
                .put("category", name.equals("Support") ? "support" : "tool")
                .put("hand_requirement", name.equals("Heavy") ? "BOTH" : name.equals("Support") ? "NONE" : "ONE");
            oldItems.add(old);
        }
        oldBag.putList("items", oldItems);
        var migrated = SaveMapper.document(previous, PlayerBlueprint.class);
        assert migrated.inventory.utility.items.size() == 2;
        assert migrated.inventory.utility.items.get(0).behavior == ItemBlueprint.Behavior.SONAR;
        oldBag.putList("items", java.util.List.of());
        assert SaveMapper.document(previous, PlayerBlueprint.class).inventory.utility.items.isEmpty();

        var oldSonar = ItemBlueprint.preset("Sonar").toSaveData();
        oldSonar.getSaveDataRequired("sonar").raw().remove("propagation_m_per_second");
        oldBag.putList("items", java.util.List.of(oldSonar));
        var upgraded = SaveMapper.document(previous, PlayerBlueprint.class);
        assert upgraded.inventory.utility.items.size() == 2;
        assert upgraded.inventory.utility.items.get(1).behavior == ItemBlueprint.Behavior.FLASHLIGHT;

        var path = Files.createTempFile("legacy-player", ".json");
        try {
            var legacy = SaveMapper.document(new PlayerBlueprint());
            legacy.raw().remove("step_up");
            var starter = legacy.getSaveDataRequired("inventory").getSaveDataRequired("utility").getList("items");
            starter.subList(2, 3).clear();
            legacy.getSaveDataRequired("inventory").getSaveDataRequired("utility").putList("items", starter);
            starter.get(0).put("hand_requirement", "NONE").put("equipped_slot", "BODY").put("active", true);
            starter.get(1).put("hand_requirement", "ONE").put("equipped_slot", "RIGHT").put("active", true);
            var oldPlayer = SaveMapper.document(SaveDataJson.fromJson(SaveDataJson.toJson(legacy)), PlayerBlueprint.class);
            assert oldPlayer.inventory.utility.items.size() == 2;
            assert oldPlayer.inventory.utility.items.get(0).active && oldPlayer.inventory.utility.items.get(0).selected;
            assert !oldPlayer.inventory.utility.items.get(1).active;
            starter.get(1).raw().remove("mass_kg");
            var oldLight = starter.get(1).getSaveDataRequired("flashlight");
            oldLight.raw().remove("player_rgb");
            oldLight.raw().remove("origin_x_m");
            starter.get(0).getSaveDataRequired("sonar").raw().remove("origin_y_m");
            oldLight.raw().remove("mouse_aim");
            oldLight.raw().remove("map_interval_seconds");
            Files.writeString(path, SaveDataJson.toJson(legacy));
            var editor = new EditorDocument(new FileHandle(path.toFile()), PlayerBlueprint.class);
            var inventory = editor.root.get("inventory");
            var items = inventory.get("standard").get("items");
            var added = editor.collection(items).add(items, "Sonar");
            assert added.getString("id").equals("Sonar_2");
            assert !added.has("hand_requirement") && !added.has("equipped_slot");
            var tools = inventory.get("utility").get("items");
            var catalog = new EnumCatalog();
            assert editor.enumField(catalog, tools.get(0).get("category")) == null;
            var tile = new com.badlogic.gdx.utils.JsonReader().parse("{category:[ENVIRONMENT],object_type:VEHICLE}");
            assert catalog.field(tile.get("category"), GenerationStyle.Tile.class).domain().equals("CollisionLayers");
            assert catalog.field(tile.get("object_type"), GenerationStyle.Tile.class).domain().equals("ObjectType");
            var aim = tools.get(1).get("flashlight").get("mouse_aim");
            assert editor.isBoolean(aim) && !aim.asBoolean();
            aim.set(true);
            editor.edit(tools.get(1).get("flashlight").get("origin_x_m"), "0.08");
            editor.edit(tools.get(0).get("sonar").get("origin_y_m"), "-0.04");
            editor.edit(tools.get(1).get("mass_kg"), "0.37");
            editor.edit(tools.get(1).get("flashlight").get("map_interval_seconds"), "0.45");
            editor.edit(tools.get(1).get("flashlight").get("player_rgb").get("green"), "42");
            editor.edit(editor.root.get("step_up").get("max_height_percent"), "27");
            assert editor.selectUtility(tools.get(1));
            assert !tools.get(0).getBoolean("selected") && tools.get(1).getBoolean("selected");
            assert !tools.get(0).getBoolean("active");
            var grapple = editor.collection(tools).add(tools, "Grappling Hook");
            editor.indexChanges();
            editor.edit(grapple.get("grapple").get("max_length_m"), "9.5");
            editor.collection(tools).duplicate(tools.get(0));
            editor.indexChanges();
            editor.save();
            assert !Files.readString(path).contains("hand_requirement");
            assert !Files.readString(path).contains("equipped_slot");
            var edited = SaveMapper.document(SaveDataJson.fromJson(Files.readString(path)), PlayerBlueprint.class);
            assert edited.inventory.utility.items.size() == 4;
            assert edited.inventory.utility.items.get(2).grapple.reach == 9.5f;
            var light = edited.inventory.utility.items.get(1);
            assert light.flashlight.mouseAim;
            assert light.flashlight.originX == .08f;
            assert edited.inventory.utility.items.get(0).sonar.originY == -.04f;
            assert light.mass == .37f && light.flashlight.mapInterval == .45f && light.flashlight.player.green == 42;
            assert edited.stepUp.maxHeightPercent == 27;
            assert edited.inventory.standard.items.size() == 1;
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static void mouseButtons() {
        var buttons = new EquipmentButtons();
        int[] mouse = {Input.Buttons.RIGHT, Input.Buttons.RIGHT};
        var input = (Input) java.lang.reflect.Proxy.newProxyInstance(Input.class.getClassLoader(),
            new Class<?>[]{Input.class}, (proxy, method, args) ->
                (int) args[0] == mouse[method.getName().equals("isButtonJustPressed") ? 0 : 1]);
        int original = ControlKeys.primaryButton();
        try {
            ControlKeys.setPrimaryButton(Input.Buttons.RIGHT);
            buttons.update(input, false);
            mouse[0] = -1;
            buttons.update(input, true);
            assert !buttons.pressed(ControlKeys.use, false);
            mouse[0] = Input.Buttons.RIGHT;
            buttons.update(input, true);
            assert buttons.pressed(ControlKeys.use, false) && buttons.pressed(ControlKeys.use, true);
            assert !buttons.pressed(ControlKeys.secondaryUse, false);
            mouse[0] = mouse[1] = Input.Buttons.LEFT;
            buttons.update(input, true);
            assert buttons.pressed(ControlKeys.use, true) && !buttons.pressed(ControlKeys.use, false);
            assert buttons.pressed(ControlKeys.secondaryUse, false) && !buttons.pressed(ControlKeys.interact, false);
        } finally {
            ControlKeys.setPrimaryButton(original);
        }
    }

    private static Body obstacle(World world, float x, float y, BodyDef.BodyType type) {
        var def = new BodyDef();
        def.type = type;
        def.position.set(x,y);
        var body = world.createBody(def);
        var shape = new PolygonShape();
        shape.setAsBox(.2f,.2f);
        body.createFixture(shape,1);
        shape.dispose();
        return body;
    }
}
