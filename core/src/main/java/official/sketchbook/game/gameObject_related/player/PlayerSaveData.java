package official.sketchbook.game.gameObject_related.player;


import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.util.exceptions.SaveDataException;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveDataInstance;
import official.sketchbook.engine.world_gen.model.PlayableRoom;

import static official.sketchbook.game.util.constants.WorldConstants.PlayerConstants.HEIGHT;
import static official.sketchbook.game.util.constants.WorldConstants.PlayerConstants.WIDTH;

public class PlayerSaveData extends SaveDataInstance<Player> {

    public static final String TYPE_KEY = "player";

    private boolean
        mirrorX,
        mirrorY,
        canInteract;

    private float
        x,
        y,
        z,
        rotation,
        mass,
        volume;

    @Override
    public void loadFields(SaveData data) {

        x = data.getFloatRequired("x");
        y = data.getFloatRequired("y");
        z = data.getFloatRequired("z");

        mirrorX = data.getBoolean("mirror_x", false);
        mirrorY = data.getBoolean("mirror_y", false);

        rotation = data.getFloatRequired("rotation");

        mass = data.getFloatRequired("mass");
        volume = data.getFloat("volume", WIDTH * HEIGHT);

        canInteract = data.getBoolean("can_interact", true);
    }

    private static PhysicalGameObjectDataManager worldDataManager;
    private static PlayableRoom ownerRoom;

    protected Player executeInstantiation() {
        if(ownerRoom == null || worldDataManager == null) {
            throw new SaveDataException(
                "instantiation",
                "PlayerSaveData: dependências de runtime não foram setadas antes de instanciar"
            );
        }
        Player player = new Player(
            worldDataManager,
            ownerRoom,
            x,
            y,
            z,
            rotation,
            WIDTH,
            HEIGHT,
            mirrorX,
            mirrorY
        );

        player.getLiquidInteractionC().setVolume(
            volume
        );

        player.getLiquidInteractionC().setMass(
            mass
        );

        player.getLiquidInteractionC().setCanInteract(
            canInteract
        );

        worldDataManager = null;
        ownerRoom = null;

        return player;
    }

    public static void setWorldDataManager(PhysicalGameObjectDataManager worldDataManager) {
        PlayerSaveData.worldDataManager = worldDataManager;
    }

    public static void setOwnerRoom(PlayableRoom ownerRoom) {
        PlayerSaveData.ownerRoom = ownerRoom;
    }

    @Override
    public SaveData save(Player instance) {
        return instance.save();
    }
}
