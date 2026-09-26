package official.sketchbook.game.serialization;

import official.sketchbook.engine.components.sys_utils.system_utilitary.ControllerGroup;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;
import official.sketchbook.game.components_related.vehicle.VehicleDockDoorComponent;
import official.sketchbook.game.components_related.vehicle.propulsion.VehicleEngineConfig;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;
import official.sketchbook.game.gameObject_related.vehicle.Submarine;
import official.sketchbook.game.gameObject_related.vehicle.SubmarineNode;
import official.sketchbook.game.gameObject_related.vehicle.SubmarinePart;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.game.util.helper.body.DockPlacement;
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
 * objetos depois — nessa ordem, sempre, porque objetos de sala
 * (Player, veículos) precisam de uma {@link PlayableRoom} pronta.
 * <p>
 * Construído com 1 argumento (só o {@link GameObjectDataManager}) —
 * usa {@link SaveDataInstanceRegistry#GLOBAL} internamente pra montar
 * seu próprio {@link SaveManager}, em vez de exigir que quem cria este
 * loader também monte um SaveManager na mão. Isso bate com o registro
 * automático via {@code static{}} de cada classe savable (Player,
 * etc): o registry global já está populado antes de qualquer coisa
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
     * Ponto de entrada único: carrega um save inteiro, na ordem
     * correta.
     */
    public void loadSaveFile() {
        loadRoomLiquid();
        loadRoomStructure();

        PlayableRoom room = loadCurrentRoom(); // cria a sala, define os estilos por camada

        loadPlayer(room);

        Submarine sm = testSubmarinePersistence(room);
        sm.markToDestroy();
        loadVehicles(room);
    }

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

    // ============================================================
    // TESTE DE PERSISTÊNCIA — construção do submarino de teste
    // ============================================================

    private Submarine testSubmarinePersistence(PlayableRoom currentRoom) {
        SubmarineNode mainNode = createMainNode();
        SubmarineNode secondNode = createSecondNode();

        List<SubmarineNode> nodeList = new ArrayList<>();
        nodeList.add(mainNode);
        nodeList.add(secondNode);

        Submarine baseSubmarine = new Submarine(
            "walrus",
            objectManager,
            currentRoom,
            nodeList
        );

//        addTestDoor(mainNode);
        VehicleEngineComponent engine = addTestEngine(mainNode);
        addTestDocks(mainNode, secondNode);
        addTestController(mainNode, engine);

        submarinePersistence.saveAsBlueprint(baseSubmarine);
        submarinePersistence.saveSubmarineState(baseSubmarine);

        return baseSubmarine;
    }

    private SubmarineNode createMainNode() {
        List<SubmarinePart> subParts = getBaseSubmarineParts();

        // initObject() NÃO é chamado aqui de propósito: no código original, os
        // nodes eram passados pro construtor de Submarine sem initObject() manual,
        // o que sugere que Submarine chama isso internamente pra cada node da
        // lista. Chamar aqui também arriscaria gerar bodies duplicadas. Confirmar
        // olhando o construtor de Submarine antes de mudar isso.
        return new SubmarineNode(
            objectManager.getPhysicsWorld(),
            subParts,
            400, 190, 0, 0, false, false
        );
    }

    private SubmarineNode createSecondNode() {
        // posicionado à direita do principal, pra os sensores de dock se
        // tocarem assim que a física rodar
        List<SubmarinePart> secondSubParts = getSeccondSubmarineParts();

        return new SubmarineNode(
            objectManager.getPhysicsWorld(),
            secondSubParts,
            560, 190, 0, 0, false, false // 160px à direita do node principal
        );
    }

    /// closeTime = 5s, pra dar tempo de observar o fechamento automático durante o teste visual
    private void addTestDoor(SubmarineNode mainNode) {
        final float DOOR_CLOSE_TIME = 5f;

        VehicleDoor door = new VehicleDoor(
            generateComponentId(VehicleDoor.TYPE_KEY, new ArrayList<>()),
            new FixtureData(0, 0, 55, 0, 0, 9, 40, VEHICLE.bit(), VEHICLE_PASSENGER.bit(), false, false),
            new FixtureData(0, 0, 55, 0, 0, 9 * 4, 40, INTERACTABLE.bit(), INTERACTABLE_TRIGGERER.bit(), false, true),
            DOOR_CLOSE_TIME,
            false, false, false
        );

        door.attachToSection(mainNode);
        door.initObject();
        mainNode.addVehicleComponent(door);
    }

    private VehicleEngineComponent addTestEngine(SubmarineNode mainNode) {
        VehicleEngineComponent engine = new VehicleEngineComponent(
            generateComponentId(VehicleEngineComponent.TYPE_KEY, new ArrayList<>()),
            1f, 0f,      // localDirX, localDirY
            0f, 0f,      // offsetX, offsetY
            500f,        // maxForce
            -1f, 1f,     // minPower, maxPower
            0f,          // defaultPower
            10f,         // accelerationRate
            true,       // startActive
            false        // isBroken
        );

        engine.attachToSection(mainNode);
        engine.initObject();
        mainNode.addVehicleComponent(engine);

        return engine;
    }

    private void addTestDocks(
        SubmarineNode mainNode,
        SubmarineNode secondNode
    ) {
        final float DOCK_EDGE_MARGIN_PX = 0f;
        final float SOLID_WIDTH = 2.5f;
        final float SOLID_HEIGHT = 30f;
        final float SENSOR_REACH_PX = 10f;
        final float SENSOR_WIDTH =
            SOLID_WIDTH + SENSOR_REACH_PX * 2f;
        final float OFFSET = 64f;
        final float DOOR_CLOSE_TIME = 5f;

        final float CORRIDOR_EXTENSION =
            SOLID_WIDTH * 2f;

        final int CORRIDOR_CATEGORY_BIT = VEHICLE.bit();
        final int CORRIDOR_MASK_BIT = VEHICLE_PASSENGER.bit();

        DockPlacement.WithDoor mainPlacement =
            DockPlacement.withPassengerDoor(
                OFFSET, 0,
                1, 0,
                SOLID_WIDTH,
                SOLID_HEIGHT,
                VEHICLE.bit(),
                VEHICLE.bit(),
                SENSOR_WIDTH,
                SOLID_HEIGHT,
                DOCK.bit(),
                DOCK.bit(),
                SOLID_WIDTH,
                SOLID_HEIGHT,
                VEHICLE.bit(),
                VEHICLE_PASSENGER.bit(),
                DOCK_EDGE_MARGIN_PX
            );

        FixtureData mainDoorTriggerData =
            new FixtureData(
                0, 0,
                OFFSET, 0, 0,
                SOLID_WIDTH * 4f,
                SOLID_HEIGHT,
                INTERACTABLE.bit(),
                INTERACTABLE_TRIGGERER.bit(),
                false, true
            );

        FixtureData mainCorridorTopFixData =
            createExternalCorridorFixture(
                OFFSET,
                1f,
                25f,
                SOLID_WIDTH,
                10,
                CORRIDOR_EXTENSION,
                CORRIDOR_CATEGORY_BIT,
                CORRIDOR_MASK_BIT
            );

        FixtureData mainCorridorBottomFixData =
            createExternalCorridorFixture(
                OFFSET,
                1f,
                -25f,
                SOLID_WIDTH,
                10,
                CORRIDOR_EXTENSION,
                CORRIDOR_CATEGORY_BIT,
                CORRIDOR_MASK_BIT
            );

        VehicleDockDoorComponent mainDock =
            new VehicleDockDoorComponent(
                generateComponentId(DockingPart.TYPE_KEY),
                mainPlacement.placement.fixData,
                mainPlacement.placement.triggerFixData,
                mainPlacement.placement.orientation,
                new ArrayList<>(
                    List.of(mainPlacement.placement.weldPoint)
                ),
                mainPlacement.passengerFixData,
                mainDoorTriggerData,
                DOOR_CLOSE_TIME,
                mainCorridorTopFixData,
                mainCorridorBottomFixData
            );

        mainDock.attachToSection(mainNode);
        mainDock.initObject();
        mainNode.addVehicleComponent(mainDock);


        DockPlacement.WithDoor secondPlacement =
            DockPlacement.withPassengerDoor(
                -OFFSET, 0,
                -1, 0,
                SOLID_WIDTH,
                SOLID_HEIGHT,
                VEHICLE.bit(),
                VEHICLE.bit(),
                SENSOR_WIDTH,
                SOLID_HEIGHT,
                DOCK.bit(),
                DOCK.bit(),
                SOLID_WIDTH,
                SOLID_HEIGHT,
                VEHICLE.bit(),
                VEHICLE_PASSENGER.bit(),
                DOCK_EDGE_MARGIN_PX
            );

        FixtureData secondDoorTriggerData =
            new FixtureData(
                0, 0,
                -OFFSET, 0, 0,
                SOLID_WIDTH * 4f,
                SOLID_HEIGHT,
                INTERACTABLE.bit(),
                INTERACTABLE_TRIGGERER.bit(),
                false, true
            );

        FixtureData secondCorridorTopFixData =
            createExternalCorridorFixture(
                -OFFSET,
                -1f,
                25f,
                SOLID_WIDTH,
                10,
                CORRIDOR_EXTENSION,
                CORRIDOR_CATEGORY_BIT,
                CORRIDOR_MASK_BIT
            );

        FixtureData secondCorridorBottomFixData =
            createExternalCorridorFixture(
                -OFFSET,
                -1f,
                -25f,
                SOLID_WIDTH,
                10,
                CORRIDOR_EXTENSION,
                CORRIDOR_CATEGORY_BIT,
                CORRIDOR_MASK_BIT
            );

        VehicleDockDoorComponent secondDock =
            new VehicleDockDoorComponent(
                generateComponentId(DockingPart.TYPE_KEY),
                secondPlacement.placement.fixData,
                secondPlacement.placement.triggerFixData,
                secondPlacement.placement.orientation,
                new ArrayList<>(
                    List.of(secondPlacement.placement.weldPoint)
                ),
                secondPlacement.passengerFixData,
                secondDoorTriggerData,
                DOOR_CLOSE_TIME,
                secondCorridorTopFixData,
                secondCorridorBottomFixData
            );

        secondDock.attachToSection(secondNode);
        secondDock.initObject();
        secondNode.addVehicleComponent(secondDock);
    }

    private FixtureData createExternalCorridorFixture(
        float dockLocalX,
        float dockDirectionX,
        float lateralOffset,
        float solidWidth,
        float solidHeight,
        float extension,
        int categoryBit,
        int maskBit
    ) {
        float dockFaceOffset =
            dockLocalX +
                dockDirectionX * (solidWidth * 0.5f);

        float corridorCenterOffset =
            dockFaceOffset +
                dockDirectionX * (extension * 0.5f);

        return new FixtureData(
            0, 0,
            corridorCenterOffset,
            lateralOffset,
            0,
            extension,
            solidHeight,
            categoryBit,
            maskBit,
            false,
            false
        );
    }

    private void addTestController(SubmarineNode mainNode, VehicleEngineComponent engine) {
        VehicleControllerComponent controller = new VehicleControllerComponent(
            generateComponentId(VehicleControllerComponent.TYPE_KEY, new ArrayList<>()),
            null, // fixData nullable — controller não tem corpo físico
            new FixtureData(
                0, 0, 0, 0, 0,
                12 * 4, 30,
                INTERACTABLE.bit(), INTERACTABLE_TRIGGERER.bit(),
                false, true
            )
        );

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

        subParts.add(corridor);
        return subParts;
    }
}
