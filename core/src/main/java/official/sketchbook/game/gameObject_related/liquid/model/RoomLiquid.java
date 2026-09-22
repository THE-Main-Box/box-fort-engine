package official.sketchbook.game.gameObject_related.liquid.model;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.Fixture;
import com.badlogic.gdx.physics.box2d.World;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.render.CompositeRenderableObjectII;
import official.sketchbook.engine.components.interfaces.render.OptmizedRenderableObjectII;
import official.sketchbook.engine.data_management.BaseGameObjectDataManager;
import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;
import official.sketchbook.game.gameObject_related.liquid.util.LiquidRegion;
import official.sketchbook.engine.obj_tree.BaseRoomGameObject;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.engine.util.enumerators.RoomObjectScope;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.engine.world_gen.model.PlayableRoom;

import java.util.ArrayList;
import java.util.List;

import static official.sketchbook.DebugConfiguration.show_hit_boxes;
import static official.sketchbook.game.util.enumerators.CollisionLayers.LIQUID;
import static official.sketchbook.game.util.enumerators.CollisionLayers.LIQUID_SUBMERGEABLE;


public class RoomLiquid extends BaseRoomGameObject implements Liquid, CompositeRenderableObjectII, OptmizedRenderableObjectII {

    public final List<LiquidRegion> regionList;
    public final List<Fixture> fixtureList;

    private LiquidData liquidData;
    private Body liquidBody;

    /// Bounds gerais do líquido (otimização)
    private float minX, minY, maxX, maxY;

    private boolean
        inScreen;

    public RoomLiquid(
        PhysicalGameObjectDataManager worldDataManager,
        PlayableRoom ownerRoom,
        LiquidData data,
        List<LiquidRegion> regionList
    ) {
        super(
            worldDataManager,
            ownerRoom,
            RoomObjectScope.LOCAL
        );

        this.liquidData = data;
        this.regionList = regionList;

        this.fixtureList = new ArrayList<>();

        computeBounds(); // <<< otimização
        initObject();
    }

    @Override
    public void initObject() {
        World world = getPhysicalManager().getPhysicsWorld();

        BodyDef bodyDef = new BodyDef();
        bodyDef.type = BodyDef.BodyType.StaticBody;
        bodyDef.position.set(0, 0);

        liquidBody = world.createBody(bodyDef);
        liquidBody.setUserData(new GameObjectTag(ObjectType.LIQUID, this));

        for (int i = 0; i < regionList.size(); i++) {
            //Obtemos a região que iremos gerar
            LiquidRegion region = regionList.get(i);

            //Geramos uma fixdata para podermos criar a body
            FixtureData data = new FixtureData(
                //offset geral 0 para não mover o objeto demais na posição x
                0,
                //offset geral 0 para não mover o objeto demais na posição y
                0,
                // posicionamos no centro X
                region.getX() + region.getWidth() / 2f,
                //Posicionamos no centro y
                region.getY() + region.getHeight() / 2f,
                //Como não é um circulo não adicionamos o raio
                0,
                //Largura da região recebida diretamente
                region.getWidth(),
                //Altura da região recebida diretamente
                region.getHeight(),
                //Category bit de liquido
                LIQUID.bit(),
                //Mask bit de objetos interativos com liquido
                LIQUID_SUBMERGEABLE.bit(),
                //não é circulo
                false,
                true // sensor
            );

            //Retornamos a lista de fixtures que vieram a ser criadas
            List<Fixture> fixtures = BodyCreatorHelper.createFixturesFromData(data, liquidBody);

            //Para cada uma das fixtures geradas
            for (int j = 0; j < fixtures.size(); j++) {
                //Setamos a userData deste para que marque a região de liquido dela
                fixtures.get(j).setUserData(
                    new GameObjectTag(ObjectType.LIQUID, region)
                );
            }

            //Adicionamos na lista de fixtures elas
            fixtureList.addAll(fixtures);
        }

    }

    /// Calcula AABB geral do líquido
    private void computeBounds() {
        minX = Float.MAX_VALUE;
        minY = Float.MAX_VALUE;
        maxX = Float.MIN_VALUE;
        maxY = Float.MIN_VALUE;

        for (int i = 0; i < regionList.size(); i++) {
            LiquidRegion r = regionList.get(i);

            float rx = r.getX();
            float ry = r.getY();
            float rw = r.getWidth();
            float rh = r.getHeight();

            if (rx < minX) minX = rx;
            if (ry < minY) minY = ry;
            if (rx + rw > maxX) maxX = rx + rw;
            if (ry + rh > maxY) maxY = ry + rh;
        }

    }

    @Override
    protected void executeUpdate(float delta) {
//        checkRoomObjectLiquidInteraction();
    }

    @Override
    protected void executePostUpdate() {

    }

    //    private void checkRoomObjectLiquidInteraction(){
//        List<BaseRoomGameObject> objList = ownerRoom.roomGameObjectList;
//        currentInsideBuffer.clear();
//
//        // Coleta quem está dentro AGORA
//        for (int i = 0; i < objList.size(); i++) {
//            BaseRoomGameObject obj = objList.get(i);
//
//            // evita dupla detecção no mesmo frame
//            if (obj instanceof MultiLiquidInteractableObjectII) {
//                processCompositeObject((MultiLiquidInteractableObjectII) obj, currentInsideBuffer);
//            } else if (obj instanceof SimpleLiquidInteractableObjectII) {
//                processSimpleObject((SimpleLiquidInteractableObjectII) obj, currentInsideBuffer);
//            }
//        }
//
//        // Detecta ENTRADAS
//        for (SimpleLiquidInteractableObjectII obj : currentInsideBuffer) {
//            if (!insideSet.contains(obj)) {
//                obj.getLiquidInteractionC().addLiquid(liquidData);
//            }
//        }
//
//        // Detecta SAÍDAS
//        for (SimpleLiquidInteractableObjectII obj : insideSet) {
//            if (!currentInsideBuffer.contains(obj)) {
//                obj.getLiquidInteractionC().removeLiquid(liquidData);
//            }
//        }
//
//        // Replace: insideSet vira cópia de currentInsideBuffer
//        insideSet.clear();
//        insideSet.addAll(currentInsideBuffer);
//    }

    // Processa objeto simples (implementa LiquidInteractableObjectII)
//    private void processSimpleObject(SimpleLiquidInteractableObjectII obj, Set<SimpleLiquidInteractableObjectII> currentInside) {
//        TransformComponent t = obj.getTransformC();
//        if (t == null) return;
//
//        if (isInsideLiquid(t)) {
//            currentInside.add(obj);
//        }
//    }
//
//    /// Processa objeto composto (implementa MultiLiquidInteractableObject)
//    private void processCompositeObject(
//        MultiLiquidInteractableObjectII composite,
//        Set<SimpleLiquidInteractableObjectII> currentInside
//    ) {
//        List<? extends SimpleLiquidInteractableObjectII> liquidObjs = composite.getLiquidIObj();
//
//        for (int i = 0; i < liquidObjs.size(); i++) {
//            SimpleLiquidInteractableObjectII obj = liquidObjs.get(i);
//            TransformComponent t = obj.getTransformC();
//            if (t == null) continue;
//
//            if (isInsideLiquid(t)) {
//                currentInside.add(obj);
//            }
//        }
//    }

    // AABB simples: detecta overlap entre objeto e qualquer região do líquido
//    private boolean isInsideLiquid(TransformComponent t) {
//        float x = t.x;
//        float y = t.y;
//        float w = t.width;
//        float h = t.height;
//
//        // early reject (ganho grande)
//        if (x + w < minX || x > maxX || y + h < minY || y > maxY) {
//            return false;
//        }
//
//        for (int i = 0; i < regionList.size(); i++) {
//            LiquidRegion r = regionList.get(i);
//
//            // ← Copia locais pra evitar múltiplas chamadas de getter
//            float rx = r.getX();
//            float ry = r.getY();
//            float rw = r.getWidth();
//            float rh = r.getHeight();
//
//            if (x < rx + rw && x + w > rx && y < ry + rh && y + h > ry) {
//                return true;
//            }
//        }
//
//        return false;
//    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();

        liquidBody = null;
        liquidData = null;
    }

    @Override
    public void executeDispose() {
        super.executeDispose();

        regionList.clear();
        fixtureList.clear();

        if (liquidBody != null) {
            liquidBody.getWorld().destroyBody(liquidBody);
        }
    }

    public PhysicalGameObjectDataManager getPhysicalManager() {
        return (PhysicalGameObjectDataManager) this.objectManager;
    }

    public List<LiquidRegion> getRegionList() {
        return regionList;
    }

    @Override
    public LiquidData getLiquidData() {
        return liquidData;
    }

    @Override
    public int getRenderIndex() {
        return 0;
    }

    @Override
    public void updateVisuals(float delta) {
        for (int i = 0; i < regionList.size(); i++){
            regionList.get(i).updateVisuals(delta);
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        for (int i = 0; i < regionList.size(); i++){
            regionList.get(i).render(batch);

            if(!show_hit_boxes) return;
            BaseGameObjectDataManager.toRender.add(
                regionList.get(i).getTransform()
            );
        }
    }

    @Override
    public boolean canRender() {
        return true;
    }

    @Override
    public boolean isInScreen() {
        return inScreen;
    }

    @Override
    public void setInScreen(boolean inScreen) {
        this.inScreen = inScreen;
    }

    @Override
    public Transform getTransform() {
        return null;
    }

    @Override
    public void disposeGraphics() {

    }

    @Override
    public List<LiquidRegion> getRenderableObjList() {
        return regionList;
    }
}
