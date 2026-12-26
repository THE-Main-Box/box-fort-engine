package official.sketchbook.game.world_gen.serialization.player;

import official.sketchbook.game.components_related.physics.StepUpComponent;
import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import com.badlogic.gdx.math.Vector3;
import official.sketchbook.game.components_related.player.BreathingComponent;
import official.sketchbook.game.world_gen.serialization.inventory.InventoryBlueprint;
import official.sketchbook.game.world_gen.serialization.survival.SurvivalMetricBlueprint;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import java.util.List;
import official.sketchbook.engine.dataSavingSys.Editable;
import official.sketchbook.engine.dataSavingSys.OnInstantiate;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.dataSavingSys.SaveType;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.game.gameObject_related.player.Player;

import static official.sketchbook.PhysicsConfiguration.toMeters;
import static official.sketchbook.PhysicsConfiguration.toPixels;
import static official.sketchbook.game.util.constants.WorldConstants.PlayerConstants.*;

@Editable(kind = Editable.Kind.BLUEPRINT, name = "Player")
@SaveType("player")
public final class PlayerBlueprint implements EmbeddedSaveData {
    @SaveField(value = "room_scope", required = false) public RoomObjectScope scope = Player.SCOPE;
    public static final String PLAYER_FILE = "player.json";

    @SaveField(required = false, identifier = true) public String name;
    @SaveField(value = "mirror_x", required = false) public boolean mirrorX;
    @SaveField(value = "mirror_y", required = false) public boolean mirrorY;
    @SaveField(required = false) public float width = WIDTH;
    @SaveField(required = false) public float height = HEIGHT;
    @SaveField(required = false) public float scale = 1f;
    @SaveField(value = "sprite_drop_px", required = false) public float spriteDropPx = SPRITE_DROP_PX;
    @SaveField public float rotation;
    @SaveField public float mass;
    @SaveField(required = false) public float volume = toMeters(toMeters(WIDTH * HEIGHT));
    @SaveField(value = "can_interact", required = false) public boolean canInteract = true;
    @SaveField(value = "forced_neutral_mass", required = false) public boolean forcedNeutralMass;

    @SaveField(value = "survival_metrics", required = false)
    public List<SurvivalMetricBlueprint> survivalMetrics = SurvivalMetricBlueprint.playerDefaults();

    @SaveField(required = false)
    public InventoryBlueprint inventory = InventoryBlueprint.starter();

    @SaveField(required = false)
    public BreathingComponent.Settings breathing = new BreathingComponent.Settings();


    @SaveField(value = "step_up", required = false)
    public StepUpComponent.Settings stepUp = new StepUpComponent.Settings();

    @Override
    public void load(SaveData data) {
        EmbeddedSaveData.super.load(data);
        SurvivalMetricBlueprint.validateAll(survivalMetrics);
        if (!(scale>0 && width*scale>0 && height*scale>0 && Float.isFinite(width*scale) && Float.isFinite(height*scale)))
            throw new IllegalArgumentException("Player dimensions must be finite and positive");
        inventory.validate();
        if (!Float.isFinite(spriteDropPx)) throw new IllegalArgumentException("Invalid sprite offset");
        stepUp.validate();
        breathing.validate();
    }

    public static PlayerBlueprint capture(Player player) {
        var bp = new PlayerBlueprint();
        var transform = player.getTransform();
        var liquid = player.getLiquidInteractionC();
        bp.survivalMetrics = player.getSurvivalMetricsC().snapshot();
        bp.stepUp = player.getStepUpC().snapshot();
        bp.breathing = player.getBreathingC().snapshot();
        bp.scope = player.roomScope;
        bp.inventory = player.getInventoryC().snapshot();
        bp.name = player.blueprintName;
        bp.spriteDropPx = player.spriteDropPx;
        bp.scale = player.blueprintScale;
        bp.width = transform.dimensions.x / bp.scale;
        bp.height = transform.dimensions.y / bp.scale;
        bp.mirrorX = transform.mirrorX;
        bp.mirrorY = transform.mirrorY;
        bp.rotation = transform.rotation.z;
        bp.mass = liquid.getBaseMass();
        bp.volume = liquid.getVolume();
        bp.canInteract = liquid.isInteractionEnabled();
        bp.forcedNeutralMass = player.isForcedNeutralMass();
        return bp;
    }

    @OnInstantiate
    public Player instantiate(PhysicalGameObjectDataManager manager, PlayableRoom room, Vector3 spawn) {
        var player = new Player(manager, room, spawn.x, spawn.y, spawn.z, rotation, width * scale, height * scale, mirrorX, mirrorY, scope, spriteDropPx, scale);
        player.getSurvivalMetricsC().configure(survivalMetrics);
        player.getStepUpC().configure(stepUp);
        player.getBreathingC().configure(breathing);
        player.getInventoryC().configure(inventory);
        player.blueprintName = name;
        player.setForcedNeutralMass(forcedNeutralMass);
        var liquid = player.getLiquidInteractionC();
        // O arquivo usa m² e o setter recebe pixels².
        liquid.setVolume(toPixels(toPixels(volume)));
        liquid.setMass(mass);
        liquid.setCanInteract(canInteract);
        return player;
    }
}
