package official.sketchbook.game.gameObject_related.liquid.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.Fixture;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.physics.box2d.QueryCallback;
import com.badlogic.gdx.utils.Array;
import official.sketchbook.engine.util.helper.body.BodyTagHelper;
import official.sketchbook.game.components_related.interfaces.liquid.LIOBase;
import official.sketchbook.game.components_related.interfaces.liquid.MultiLiquidInteractableObjectII;
import official.sketchbook.game.components_related.physics.liquid.LiquidInteractionComponent;
import static official.sketchbook.PhysicsConfiguration.toMeters;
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
import java.util.HashSet;
import official.sketchbook.engine.simulation.liquid.WaveSurface;

import static official.sketchbook.DebugConfiguration.show_hit_boxes;
import static official.sketchbook.game.util.enumerators.CollisionLayers.LIQUID;
import static official.sketchbook.game.util.enumerators.CollisionLayers.LIQUID_SUBMERGEABLE;


public class RoomLiquid extends BaseRoomGameObject implements Liquid, CompositeRenderableObjectII, OptmizedRenderableObjectII {

    public final List<LiquidRegion> regionList;
    public final List<Fixture> fixtureList;

    private final HashSet<WaveSurface> surfaces = new HashSet<>();
    private Texture whitePixel;
    private float[] strip;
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

            var surface = region.getSurface();
            if (surface != null && surfaces.add(surface)) getPhysicalManager().registerSurface(surface);
            if (surface != null) crests.add(new CrestContacts(region));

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

    private final List<CrestContacts> crests = new ArrayList<>();

    @Override
    protected void executeUpdate(float delta) {}

    @Override
    protected void executePostUpdate() {
        for (int i = 0; i < crests.size(); i++) crests.get(i).refresh();
    }

    // O sensor termina na tile. Consulta só a faixa acima dele, sem criar outra fixture.
    private final class CrestContacts implements QueryCallback {
        private final LiquidRegion region;
        private Array<LiquidInteractionComponent> previous = new Array<>();
        private Array<LiquidInteractionComponent> current = new Array<>();

        CrestContacts(LiquidRegion region) {
            this.region = region;
        }

        void refresh() {
            float top = region.getY() + region.getHeight();
            liquidBody.getWorld().QueryAABB(this, toMeters(region.getX()), toMeters(top),
                toMeters(region.getX() + region.getWidth()), toMeters(top + region.getSurface().amplitude()));
            releaseMissing();
            var buffer = previous;
            previous = current;
            current = buffer;
        }

        @Override
        public boolean reportFixture(Fixture fixture) {
            if (fixture.isSensor() || (fixture.getFilterData().categoryBits & LIQUID_SUBMERGEABLE.bit()) == 0
                || (fixture.getFilterData().maskBits & LIQUID.bit()) == 0) return true;
            var tag = BodyTagHelper.getFromBodyTag(fixture);
            if (tag == null) return true;
            if (tag.owner instanceof LIOBase object) track(object);
            else if (tag.owner instanceof MultiLiquidInteractableObjectII multi) {
                var objects = multi.getLiquidIObj();
                for (int i = 0; i < objects.size(); i++) track(objects.get(i));
            }
            return true;
        }

        private void track(LIOBase object) {
            var component = object.getLiquidInteractionC();
            if (component == null || component.isDisposed() || !component.isCanInteract()
                || current.contains(component, true)) return;
            current.add(component);
            if (!previous.contains(component, true)) component.addLiquid(liquidData, region);
        }

        void releaseMissing() {
            for (int i = 0; i < previous.size; i++) {
                var component = previous.get(i);
                if (!component.isDisposed() && !current.contains(component, true)) {
                    component.removeLiquid(liquidData, region);
                }
            }
            previous.clear();
        }
    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();

        liquidBody = null;
        liquidData = null;
    }

    @Override
    public void executeDispose() {
        super.executeDispose();

        for (var surface : surfaces) getPhysicalManager().unregisterSurface(surface);
        surfaces.clear();
        for (var crest : crests) crest.releaseMissing();
        crests.clear();
        disposeGraphics();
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
            LiquidRegion region = regionList.get(i);
            if (!region.isInScreen()) continue;
            drawWater(batch, region);
            region.render(batch);

            if (!show_hit_boxes) continue;
            BaseGameObjectDataManager.toRender.add(
                regionList.get(i).getTransform()
            );
        }
    }

    // Um quad por intervalo, usando o SpriteBatch já aberto pelo GameRenderSystem.
    private void drawWater(SpriteBatch batch, LiquidRegion region) {
        if (whitePixel == null) {
            Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            pixel.setColor(Color.WHITE);
            pixel.fill();
            whitePixel = new Texture(pixel);
            pixel.dispose();
        }
        WaveSurface surface = region.getSurface();
        float left = region.getX();
        float right = left + region.getWidth();
        boolean flat = surface == null || !surface.isActive();
        int start = flat ? 0 : surface.segmentAt(left);
        int end = flat ? 1 : surface.segmentAt(right) + 1;
        int capacity = (end - start) * 20;
        if (strip == null || strip.length < capacity) strip = new float[capacity];
        float bottom = region.getY();
        float color = liquidData.bottomColor;
        float crest = liquidData.surfaceColor;
        int n = 0;
        float x = left, y = region.getSurfaceY(left);
        for (int i = start; i < end && x < right; i++) {
            // Só a extremidade recortada da região precisa interpolar a altura.
            float nextX = flat ? right : Math.min(right, surface.x(i + 1));
            float nextY = nextX == right ? region.getSurfaceY(right) : surface.y(i + 1);
            n = vertex(n, x, bottom, color);
            n = vertex(n, x, y, crest);
            n = vertex(n, nextX, nextY, crest);
            n = vertex(n, nextX, bottom, color);
            x = nextX;
            y = nextY;
        }
        batch.draw(whitePixel, strip, 0, n);
    }

    private int vertex(int index, float x, float y, float color) {
        strip[index] = x;
        strip[index + 1] = y;
        strip[index + 2] = color;
        return index + 5; // UV constantes em (0, 0)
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
        if (whitePixel != null) whitePixel.dispose();
        whitePixel = null;
        strip = null;
    }

    @Override
    public List<LiquidRegion> getRenderableObjList() {
        return regionList;
    }
}
