package official.sketchbook.game.world_gen.serialization.inventory;

import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SerializedEnum;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;

public final class ItemBlueprint implements EmbeddedSaveData {
    @SerializedEnum(single = "item_behavior")
    public enum Behavior { STORED, SONAR, FLASHLIGHT, GRAPPLING_HOOK }

    @SaveField(identifier = true) public String id = "item";
    @SaveField public String name = "Item";
    @SaveField(required = false) public String icon = "";
    public static final float DEFAULT_MASS = .05f;
    @SaveField(value = "mass_kg", required = false) public float mass = DEFAULT_MASS;
    @SaveField public String category = "resource";
    @SaveField("item_behavior") public Behavior behavior = Behavior.STORED;
    @SaveField public boolean selected;
    @SaveField public boolean active;
    @SaveField(required = false) public SonarProfile sonar;
    @SaveField(required = false) public FlashlightProfile flashlight;
    @SaveField(required = false) public GrappleProfile grapple;
    @SaveField("pulse_cost") public float pulseCost;

    public static ItemBlueprint preset(String type) {
        var item = new ItemBlueprint();
        item.id = type;
        item.name = type;
        if ("Sonar".equals(type)) {
            item.category = "tool";
            item.behavior = Behavior.SONAR;
            item.sonar = new SonarProfile();
            item.pulseCost = 1;
        } else if ("Lanterna".equals(type)) {
            item.category = "tool";
            item.behavior = Behavior.FLASHLIGHT;
            item.flashlight = new FlashlightProfile();
        } else if ("Grappling Hook".equals(type)) {
            item.category = "tool";
            item.name = "Gancho";
            item.behavior = Behavior.GRAPPLING_HOOK;
            item.grapple = new GrappleProfile();
        }
        return item;
    }

    public ItemBlueprint copy() {
        var result = new ItemBlueprint();
        result.load(toSaveData());
        return result;
    }

    public void validate() {
        if (id.isBlank() || !id.equals(id.strip()) || name.isBlank() || category.isBlank()
            || !Float.isFinite(mass) || mass < 0 || !Float.isFinite(pulseCost) || pulseCost < 0)
            throw new IllegalArgumentException("Invalid item or energy cost: " + id);
        if ((active && !selected) || (selected && behavior == Behavior.STORED))
            throw new IllegalArgumentException("Invalid utility selection: " + id);
        if (behavior == Behavior.SONAR) {
            if (sonar == null) sonar = new SonarProfile();
            sonar.validate();
        } else if (behavior == Behavior.FLASHLIGHT) {
            if (flashlight == null) flashlight = new FlashlightProfile();
            flashlight.validate();
        } else if (behavior == Behavior.GRAPPLING_HOOK) {
            if (grapple == null) grapple = new GrappleProfile();
            grapple.validate();
        }
    }
}
