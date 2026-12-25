package official.sketchbook.game.gameObject_related.vehicle;


import official.sketchbook.engine.world_gen.blueprint.embedded.PaletteColor;
import official.sketchbook.game.components_related.interfaces.liquid.MultiLiquidInteractableObjectII;
import official.sketchbook.engine.components.interfaces.render.CompositeRenderableObjectII;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.engine.obj_tree.BaseRoomGameObject;
import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.world_gen.model.PlayableRoom;

import java.util.List;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public class Submarine extends BaseRoomGameObject implements
    MultiLiquidInteractableObjectII,
    Vehicle,
    CompositeRenderableObjectII {
    public static final RoomObjectScope SCOPE = RoomObjectScope.GLOBAL;


    private final List<SubmarineNode> submarineNodeList;

    private final String name;
    private String stateFileName;

    public final List<PaletteColor> palette = new java.util.ArrayList<>();
    public int renderIndex = -1;

    public boolean disposed = false;

    /// Importante ter em mente que a posição passada deverá ser o centro do sub, passado em pixels
    public Submarine(
        String name,
        PhysicalGameObjectDataManager worldDataManager,
        PlayableRoom ownerRoom,
        List<SubmarineNode> submarineNodeList
    ) {
        this(name, worldDataManager, ownerRoom, submarineNodeList, SCOPE);
    }

    public Submarine(String name, PhysicalGameObjectDataManager worldDataManager, PlayableRoom ownerRoom,
                     List<SubmarineNode> submarineNodeList, RoomObjectScope scope) {
        super(worldDataManager, ownerRoom, scope);

        this.name = name;

        this.submarineNodeList = submarineNodeList;

        initObject();
    }

    public Submarine(
        PhysicalGameObjectDataManager worldDataManager,
        PlayableRoom ownerRoom,
        List<SubmarineNode> submarineNodeList
    ) {
        this(
            "",
            worldDataManager,
            ownerRoom,
            submarineNodeList
        );
    }

    @Override
    public void initObject() {
        for (int i = 0; i < submarineNodeList.size(); i++) {
            SubmarineNode node = submarineNodeList.get(i);
            node.initObject();
            node.setVehicle(this);
        }
    }

    @Override
    protected void executeUpdate(float delta) {
        for (int i = 0; i < submarineNodeList.size(); i++) {
            submarineNodeList.get(i).update(delta);
        }
    }

    @Override
    protected void executePostUpdate() {
        for (int i = 0; i < submarineNodeList.size(); i++) {
            submarineNodeList.get(i).postUpdate();
        }
    }

    @Override
    protected void onObjectDestruction() {

    }

    @Override
    public void executeDispose() {
        super.executeDispose();
        for (int i = 0; i < submarineNodeList.size(); i++) {
            submarineNodeList.get(i).dispose();
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        CompositeRenderableObjectII.super.render(batch);
        // Uma imagem pode atravessar a junção entre duas seções.
        for (int i=0;i<submarineNodeList.size();i++) {
            var node=submarineNodeList.get(i);
            if (node.canRender()) node.drawImages(batch);
        }
    }

    @Override
    public List<SubmarineNode> getSections() {
        return submarineNodeList;
    }

    @Override
    public int getRenderIndex() {
        return renderIndex;
    }

    @Override
    public List<SubmarineNode> getRenderableObjList() {
        return submarineNodeList;
    }


    @Override
    public void onLiquidExit() {

    }

    @Override
    public void onLiquidEnter() {

    }

    @Override
    public void inLiquidUpdate() {

    }

    public String getStateFileName() {
        return stateFileName;
    }

    public void bindStateFile(String fileName) {
        if (fileName.contains("/") || fileName.contains("\\") || !fileName.endsWith(".json")) {
            throw new IllegalArgumentException("Invalid state file");
        }
        stateFileName = fileName;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public List<SubmarineNode> getLiquidIObj() {
        return submarineNodeList;
    }
}
