package official.sketchbook.game.world_gen.serialization.player;

import com.badlogic.gdx.math.Vector3;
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
    public static final String PLAYER_FILE = "player.json";

    @SaveField(required = false, identifier = true) public String name;
    @SaveField(value = "mirror_x", required = false) public boolean mirrorX;
    @SaveField(value = "mirror_y", required = false) public boolean mirrorY;
    @SaveField public float rotation;
    @SaveField public float mass;
    @SaveField(required = false) public float volume = toMeters(toMeters(WIDTH * HEIGHT));
    @SaveField(value = "can_interact", required = false) public boolean canInteract = true;
    @SaveField(value = "forced_neutral_mass", required = false) public boolean forcedNeutralMass;

    public static PlayerBlueprint capture(Player player) {
        var bp = new PlayerBlueprint();
        var transform = player.getTransform();
        var liquid = player.getLiquidInteractionC();
        bp.name = player.blueprintName;
        bp.mirrorX = transform.mirrorX;
        bp.mirrorY = transform.mirrorY;
        bp.rotation = transform.rotation.z;
        bp.mass = liquid.getMass();
        bp.volume = liquid.getVolume();
        bp.canInteract = liquid.isCanInteract();
        bp.forcedNeutralMass = player.isForcedNeutralMass();
        return bp;
    }

    @OnInstantiate
    public Player instantiate(PhysicalGameObjectDataManager manager, PlayableRoom room, Vector3 spawn) {
        var player = new Player(manager, room, spawn.x, spawn.y, spawn.z, rotation, WIDTH, HEIGHT, mirrorX, mirrorY);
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
