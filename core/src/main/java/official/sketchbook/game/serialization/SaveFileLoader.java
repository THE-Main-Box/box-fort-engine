package official.sketchbook.game.serialization;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.components.sys_utils.system_utilitary.ControllerGroup;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;
import official.sketchbook.game.components_related.vehicle.VehicleDockComponent;
import official.sketchbook.game.components_related.vehicle.propulsion.VehicleEngineConfig;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;
import official.sketchbook.game.gameObject_related.vehicle.Submarine;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.SubmarinePart;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.game.util.helper.body.DockWeldPointHelper;
import official.sketchbook.game.util.path.SerializationPaths;
import official.sketchbook.engine.util.serialization.instantiation.SaveDataInstanceRegistry;
import official.sketchbook.engine.util.serialization.persistance.SaveManager;
import official.sketchbook.engine.world_gen.blueprint.room.RoomBlueprint;
import official.sketchbook.game.world_gen.serialization.vehicle.submarine.SubmarinePersistence;
import official.sketchbook.engine.world_gen.model.PhysicalPlayableRoom;
import official.sketchbook.engine.world_gen.model.PlayableRoom;
import official.sketchbook.engine.world_gen.model.TilePhysicsConfig;
import official.sketchbook.engine.world_gen.util.LayerGenerationRegistry;
import official.sketchbook.engine.world_gen.util.RoomGenerator;
import official.sketchbook.game.components_related.vehicle.VehicleControllerComponent;
import official.sketchbook.game.components_related.vehicle.VehicleDoor;
import official.sketchbook.game.components_related.vehicle.propulsion.VehicleEngineComponent;
import official.sketchbook.game.dataManager_related.GameObjectDataManager;
import official.sketchbook.game.gameObject_related.player.Player;
import official.sketchbook.game.gameObject_related.player.PlayerSaveData;
import official.sketchbook.game.world_gen.generation_strategies.LiquidGenerationStrategy;
import official.sketchbook.game.world_gen.generation_strategies.StandardTileGenerationStrategy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static official.sketchbook.game.util.enumerators.CollisionLayers.*;
import static official.sketchbook.game.util.constants.WorldConstants.TILE_SIZE_PX;
import static official.sketchbook.game.world_gen.serialization.vehicle.submarine.utils.SubmarineComponentUtils.generateComponentId;

/**
 * Orquestrador central de carregamento de um save: sala primeiro,
 * objetos depois ? nessa ordem, sempre, porque objetos de sala
 * (Player, ve�culos) precisam de uma {@link PlayableRoom} pronta.
 * <p>
 * Constru�do com 1 argumento (s� o {@link GameObjectDataManager}) ?
 * usa {@link SaveDataInstanceRegistry#GLOBAL} internamente pra montar
 * seu pr�prio {@link SaveManager}, em vez de exigir que quem cria este
 * loader tamb�m monte um SaveManager na m�o. Isso bate com o registro
 * autom�tico via {@code static{}} de cada classe savable (Player,
 * etc): o registry global j� est� populado antes de qualquer coisa
 * aqui rodar.
 */
public class SaveFileLoader {

    private final GameObjectDataManager objectManager;
    private final SaveManager saveManager;
    private final SubmarinePersistence submarinePersistence;

    public SaveFileLoader(GameObjectDataManager objectManager) {
        this.objectManager = objectManager;
        this.saveManager = new SaveManager(SaveDataInstanceRegistry.GLOBAL);
        this.submarinePersistence = new SubmarinePersistence(saveManager, objectManager);
    }


    /**
     * Ponto de entrada �nico: carrega um save inteiro, na ordem
     * correta.
     */
    public void loadSaveFile() {
        loadRoomLiquid();
        loadRoomStructure();

        PlayableRoom room = loadCurrentRoom(); // cria a sala, define os estilos por camada

        loadPlayer(room);

        Submarine sm =testSubmarinePersistence(room);
        sm.markToDestroy();
        loadVehicles(room);

    }


//    private void saveTestRoomPersistence() {
//        int
//            width = 234,
//            height = 42;
//
//        RoomBlueprint bp = new RoomBlueprint(
//            "flooded_test_room",
//            width,
//            height,
//            new int[]{0, 1},
//            initBaseTileMap(
//                2,
//                height,
//                width
//            )
//        );
//
//        saveManager.save(
//            SerializationPaths.Blueprints.BP_ROOMS,
//            bp.name + ".json",
//            RoomBlueprintSaveData.TYPE_KEY,
//            bp
//        );
//    }

    private void loadRoomStructure() {
        LayerGenerationRegistry.GLOBAL.register(
            0, // estilo "estrutura padrão"
            new StandardTileGenerationStrategy(
                TILE_SIZE_PX,
                Collections.singletonList((
                    new TilePhysicsConfig(
                        1,      // tileId da borda
                        true,   // mergeable: agrupa bordas contíguas em retângulos maiores
                        false,  // ownBodyPerCluster: false -> vai pra body compartilhada da sala
                        ObjectType.ENVIRONMENT,
                        (clusterWidthTiles, clusterHeightTiles) -> new FixtureData(
                            0f,
                            0f,
                            0f,                                  // density, restitution, friction
                            0,
                            0,                                        // globalOffsetX, globalOffsetY
                            0,
                            0,                                        // offsetX, offsetY (attachFixture soma o offset do cluster depois)
                            0,                                           // radius (não é círculo)
                            clusterWidthTiles * TILE_SIZE_PX,
                            clusterHeightTiles * TILE_SIZE_PX,
                            ENVIRONMENT.bit(),
                            (ENTITIES.bit() | PROJECTILES.bit() | SENSOR.bit() | VEHICLE.bit()),
                            false,  // isCircle
                            false   // isSensor
                        )
                    )
                ))
            )
        );
    }

    private void loadRoomLiquid() {
        // registro (uma vez, no boot do jogo — ex: static{} ou setup)
        LayerGenerationRegistry.GLOBAL.register(
            1, // estilo "líquido", por exemplo
            new LiquidGenerationStrategy(
                objectManager,
                new LiquidData("water", 2, 8f, 3f),
                2,          // tileId que representa água na grid
                TILE_SIZE_PX
            )
        );
    }

    private PlayableRoom loadCurrentRoom() {
        RoomBlueprint bp = saveManager.loadAndInstantiate(
            SerializationPaths.Blueprints.BP_ROOMS,
            "flooded_test_room.json"
        );

        PhysicalPlayableRoom currentRoom = new PhysicalPlayableRoom(
            bp.id,
            0,
            0,
            objectManager.getPhysicsWorld()
        );

        currentRoom.initRoomGrid(
            bp.grid,
            TILE_SIZE_PX
        );

        for (int layer = 0; layer < bp.layerGenerationStyles.length; layer++) {
            currentRoom.setLayerGenerationStyle(
                layer,
                bp.layerGenerationStyles[layer]
            );
        }

        objectManager.setCurrentRoom(currentRoom);

        RoomGenerator.generate(currentRoom);

        return currentRoom;
    }

//    private static final int WATER_HEIGHT_TILES = 5;

//    private int[][][] initBaseTileMap(int layers, int height, int width) {
//
//        int[][][] toReturn = new int[layers][height][width];
//
//        int structureLayer = 0;
//        int liquidLayer = 1;
//
//        for (int y = 0; y < height; y++) {
//            for (int x = 0; x < width; x++) {
//                // borda: topo, base, esquerda, direita da tela inteira
//                boolean isBorderTile =
//                    y == 0 ||
//                        y == height - 1 ||
//                        x == 0 ||
//                        x == width - 1;
//
//                toReturn[structureLayer][y][x] = isBorderTile ? 1 : 0;
//
//                // água: as WATER_HEIGHT_TILES linhas imediatamente acima do chão
//                boolean isWaterTile =
//                    y > 0 &&
//                        y <= WATER_HEIGHT_TILES;
//                toReturn[liquidLayer][y][x] = isWaterTile ? 2 : 0;
//            }
//        }
//
//        return toReturn;
//    }

    private void loadPlayer(PlayableRoom room) {

        PlayerSaveData.setWorldDataManager(objectManager);
        PlayerSaveData.setOwnerRoom(room);

        objectManager.mainPlayer = saveManager.loadAndInstantiate(
            SerializationPaths.SaveCategories.entities(),        //Path da pasta do save atual
            Player.class.getSimpleName().toLowerCase() + ".json"         //Nome do arquivo a buscar (nome da classe minúscula)
        );

    }

    private void loadVehicles(PlayableRoom currentRoom) {

        submarinePersistence.createSubmarineFromState(
            "walrus",
            currentRoom
        );
    }

    private Submarine testSubmarinePersistence(PlayableRoom currentRoom) {
        List<SubmarinePart> subParts = getBaseSubmarineParts();
        List<SubmarineNode> nodeList = new ArrayList<>();

        SubmarineNode mainNode = new SubmarineNode(
            objectManager.getPhysicsWorld(),
            subParts,
            400, 190, 0, 0, false, false
        );
        nodeList.add(mainNode);

        // --- Segundo node, posicionado ? direita do principal, pra os
        // sensores de dock se tocarem assim que a f?sica rodar ---
        List<SubmarinePart> secondSubParts = getSeccondSubmarineParts();

        SubmarineNode secondNode = new SubmarineNode(
            objectManager.getPhysicsWorld(),
            secondSubParts,
            560, 190, 0, 0, false, false // 160px ? direita do node principal
        );
        nodeList.add(secondNode);

        Submarine baseSubmarine = new Submarine(
            "walrus",
            objectManager,
            currentRoom,
            nodeList
        );

        // --- Portas ---
        // closeTime = 5s em ambas, pra dar tempo de observar o
        // comportamento de fechamento autom?tico durante o teste visual.
        final float DOOR_CLOSE_TIME = 5f;

        List<VehicleDoor> doorList = new ArrayList<>();

        VehicleDoor doorA = new VehicleDoor(
            generateComponentId(VehicleDoor.TYPE_KEY, doorList),
            new FixtureData(0, 0, 55, 0, 0, 9, 40, VEHICLE.bit(), VEHICLE_PASSENGER.bit(), false, false),
            new FixtureData(0, 0, 55, 0, 0, 9 * 4, 40, INTERACTABLE.bit(), INTERACTABLE_TRIGGERER.bit(), false, true),
            DOOR_CLOSE_TIME,
            false, false, false
        );
        doorList.add(doorA);

        for (VehicleDoor door : doorList) {
            door.attachToSection(mainNode);
            door.initObject();
            mainNode.addVehicleComponent(door);
        }


        // --- Motor ---
        List<VehicleEngineComponent> engineList = new ArrayList<>();

        VehicleEngineComponent engine = new VehicleEngineComponent(
            generateComponentId(VehicleEngineComponent.TYPE_KEY, engineList),
            1f, 0f,      // localDirX, localDirY
            0f, 0f,      // offsetX, offsetY
            500f,        // maxForce
            -1f, 1f,     // minPower, maxPower
            0f,          // defaultPower
            10f,         // accelerationRate
            true,       // startActive
            false        // isBroken
        );

        engineList.add(engine);

        engine.attachToSection(mainNode);
        engine.initObject();
        mainNode.addVehicleComponent(engine);


        //--- Dock ---

        //--- Dock ---

        // Folga além da extremidade da fixture sólida, em pixels. Começar em 0
        // (testar primeiro) e só subir se as duas fixtures soldadas colidirem
        // entre si de forma indesejada (elas já não deveriam, já que o weld
        // usa collideConnected = false, mas a aproximação PRÉ-dock passa por
        // aqui também).
        final float DOCK_EDGE_MARGIN_PX = 0f;

        FixtureData mainDockFixData = new FixtureData(
            0,
            0,
            70,
            0,
            0,
            5,
            30,
            VEHICLE.bit(),
            VEHICLE.bit() | VEHICLE_PASSENGER.bit(),
            false,
            false
        );

        Vector2 mainDockOrientation = new Vector2(1, 0);

        List<Vector2> mainWeldPoints = new ArrayList<>(List.of(
            DockWeldPointHelper.computeWeldPoint(mainDockFixData, mainDockOrientation, DOCK_EDGE_MARGIN_PX)
        ));

        VehicleDockComponent mainDock = new VehicleDockComponent(
            generateComponentId(DockingPart.TYPE_KEY),
            mainDockFixData,
            new FixtureData(
                0,
                0,
                70,
                0,
                0,
                20,
                30,
                DOCK.bit(),
                DOCK.bit(),
                false,
                true
            ),
            mainDockOrientation,
            mainWeldPoints
        );

        mainDock.attachToSection(mainNode);
        mainDock.initObject();
        mainNode.addVehicleComponent(mainDock);

        FixtureData secondDockFixData = new FixtureData(
            0,
            0,
            -70,
            0,
            0,
            5,
            30,
            VEHICLE.bit(),
            VEHICLE.bit() | VEHICLE_PASSENGER.bit(),
            false,
            false
        );

        Vector2 secondDockOrientation = new Vector2(-1, 0);

        List<Vector2> secondWeldPoints = new ArrayList<>(List.of(
            DockWeldPointHelper.computeWeldPoint(secondDockFixData, secondDockOrientation, DOCK_EDGE_MARGIN_PX)
        ));

        VehicleDockComponent secondDock = new VehicleDockComponent(
            generateComponentId(DockingPart.TYPE_KEY),
            secondDockFixData,
            new FixtureData(
                0,
                0,
                -70,
                0,
                0,
                20,
                30,
                DOCK.bit(),
                DOCK.bit(),
                false,
                true
            ),
            secondDockOrientation,
            secondWeldPoints
        );

        secondDock.attachToSection(secondNode);
        secondDock.initObject();
        secondNode.addVehicleComponent(secondDock);
        // --- Controller ---
        List<VehicleControllerComponent> controllerList = new ArrayList<>();

        VehicleControllerComponent controller = new VehicleControllerComponent(
            generateComponentId(VehicleControllerComponent.TYPE_KEY, controllerList),
            null, // fixData nullable ? controller n?o tem corpo f?sico
            new FixtureData(
                0,
                0,
                0,
                0,
                0,
                12 * 4,
                30,
                INTERACTABLE.bit(),
                INTERACTABLE_TRIGGERER.bit(),
                false,
                true
            )
        );

        controllerList.add(controller);

        controller.attachToSection(mainNode);
        controller.initObject();
        mainNode.addVehicleComponent(controller);

        ControllerGroup engineForwardGroup = controller.addGroup("engine_drive");
        ControllerGroup engineReverseGroup = controller.addGroup("engine_reverse");
        ControllerGroup turnOff = controller.addGroup("engine_off");

        engineForwardGroup.add(engine);
        engineReverseGroup.add(engine);
        turnOff.add(engine);

        engineForwardGroup.setConfig(engine, new VehicleEngineConfig(1f, true));
        engineReverseGroup.setConfig(engine, new VehicleEngineConfig(-1f, true));
        turnOff.setConfig(engine, new VehicleEngineConfig(0f, false));

        submarinePersistence.saveAsBlueprint(baseSubmarine);
        submarinePersistence.saveSubmarineState(baseSubmarine);

        return baseSubmarine;
    }

    private static List<SubmarinePart> getBaseSubmarineParts() {
        List<SubmarinePart> subParts = new ArrayList<>();

        float
            width = 120,
            height = 10;

        int
            categoryBit = VEHICLE.bit(),
            maskBit = VEHICLE_PASSENGER.bit();

        SubmarinePart corridor = new SubmarinePart(1, "corridor");

        corridor.updateBaseMass(1.5f);

        corridor.setMargins(2, 2, 2, 2);

        corridor.addInternalFixture(
            0, 0, 0, 25, 0, width, height, categoryBit, maskBit, false, false
        );

        corridor.addInternalFixture(
            0, 0, 0, -25, 0, width, height, categoryBit, maskBit, false, false
        );

        corridor.addInternalFixture(
            0, 0, width / 2, 0, 0, 10, 60, categoryBit, maskBit, false, false
        );

        subParts.add(corridor);
        return subParts;
    }

    private static List<SubmarinePart> getSeccondSubmarineParts() {
        List<SubmarinePart> subParts = new ArrayList<>();

        float
            width = 120,
            height = 10;

        int
            categoryBit = VEHICLE.bit(),
            maskBit = VEHICLE_PASSENGER.bit();

        SubmarinePart corridor = new SubmarinePart(1, "corridor");

        corridor.updateBaseMass(1.5f);

        corridor.setMargins(2, 2, 2, 2);

        corridor.addInternalFixture(
            0, 0, 0, 25, 0, width, height, categoryBit, maskBit, false, false
        );

        corridor.addInternalFixture(
            0, 0, 0, -25, 0, width, height, categoryBit, maskBit, false, false
        );

        corridor.addInternalFixture(
            0, 0, -width / 2, 0, 0, 10, 60, categoryBit, maskBit, false, false
        );

        subParts.add(corridor);
        return subParts;
    }
}
