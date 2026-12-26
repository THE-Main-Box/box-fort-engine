package official.sketchbook.game.components_related.physics.liquid;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import com.badlogic.gdx.utils.Array;
import official.sketchbook.game.components_related.interfaces.liquid.PhysicalLiquidInteractableObjectII;
import official.sketchbook.engine.components.physics.PhysicsComponent;
import official.sketchbook.game.gameObject_related.liquid.model.LiquidData;
import official.sketchbook.game.gameObject_related.liquid.util.LiquidRegion;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

import static official.sketchbook.PhysicsConfiguration.toMeters;
import static official.sketchbook.PhysicsConfiguration.toPixels;
import static official.sketchbook.game.util.enumerators.CollisionLayers.LIQUID_SUBMERGEABLE;


public class PhysicalLiquidInteractionComponent extends LiquidInteractionComponent {


    /**
     * Abaixo desse limiar, tratamos o valor como zero. Evita que reduções
     * repetidas (ex: subtração incremental por frame) deixem mass/volume
     * presos em resíduos de ponto flutuante (ex: 1.34E-7) que nunca são
     * corrigidos porque tecnicamente não são negativos.
     */
    private static final float MIN_FRACTION_TO_APPLY_FORCE = 0.001f;

    private boolean clipDisplacedArea;

    public void setClipDisplacedArea(boolean enabled) {
        clipDisplacedArea = enabled;
    }

    private static final int MAX_POLYGON_VERTICES = 8;
    private static final int MAX_CLIPPED_POLYGON_VERTICES = MAX_POLYGON_VERTICES * 2;

    /**
     * Densidade uniforme temporária usada apenas para extrair, via
     * body.resetMassData(), a distribuição geométrica relativa (o "shape"
     * da inércia) a partir das fixtures reais. As fixtures de produção
     * mantêm density = 0 sempre: massa é controlada manualmente.
     */
    private static final float MASS_PROBE_DENSITY = 1f;

    private final float[]
        worldVertexX = new float[MAX_POLYGON_VERTICES],
        worldVertexY = new float[MAX_POLYGON_VERTICES];

    private final float[]
        clippedX = new float[MAX_CLIPPED_POLYGON_VERTICES],
        clippedY = new float[MAX_CLIPPED_POLYGON_VERTICES];

    private final Vector2
        fixtureVertexBuffer = new Vector2(),
        fixtureBuoyancyPointBuffer = new Vector2();

    private final MassData massDataBuffer = new MassData();

    private final PhysicsComponent physicsC;

    private LiquidRegion currentLiquidRegionBuffer;

    // O sensor cobre inclusive as cristas. Só regiões realmente molhadas entram no mapa base.
    private static final class WaveContact {
        final LiquidData liquid;
        final LiquidRegion region;
        int count = 1;
        boolean wet;
        float sampleX;
        float left, right;
        boolean intersectsSurface;

        WaveContact(LiquidData liquid, LiquidRegion region) {
            this.liquid = liquid;
            this.region = region;
        }
    }

    private final ArrayList<WaveContact> waveContacts = new ArrayList<>();

    @Override
    public void addLiquid(LiquidData data, LiquidRegion region) {
        if (region == null || data == null) return;
        if (region.getSurface() == null) {
            super.addLiquid(data, region);
            return;
        }
        for (int i = 0; i < waveContacts.size(); i++) {
            WaveContact contact = waveContacts.get(i);
            if (contact.region == region) {
                contact.count++;
                return;
            }
        }
        waveContacts.add(new WaveContact(data, region));
    }

    @Override
    public void removeLiquid(LiquidData data, LiquidRegion region) {
        if (region == null || region.getSurface() == null) {
            super.removeLiquid(data, region);
            return;
        }
        for (int i = 0; i < waveContacts.size(); i++) {
            WaveContact contact = waveContacts.get(i);
            if (contact.region != region) continue;
            if (--contact.count == 0) {
                if (contact.wet) super.removeLiquid(data, region);
                waveContacts.remove(i);
            }
            return;
        }
    }

    private void updateWaveContacts(float delta) {
        Body body = physicsC.getObject().getBody();
        Vector2 velocity = body.getLinearVelocity();
        for (int i = 0; i < waveContacts.size(); i++) {
            WaveContact contact = waveContacts.get(i);
            boolean wet = touchesSurface(body, contact);
            boolean changed = contact.wet != wet;
            if (changed) {
                contact.wet = wet;
                if (wet) super.addLiquid(contact.liquid, contact.region);
                else super.removeLiquid(contact.liquid, contact.region);
            }

            boolean impact = changed && (wet ? contact.intersectsSurface && velocity.y < -0.1f : velocity.y > 0.1f);
            boolean wake = wet && contact.intersectsSurface && velocity.x != 0;
            if (!impact && !wake) continue;

            float mass = body.getMass();
            float response = mass / (mass + Math.max(0.01f, contact.liquid.density) * 0.1f);
            response *= contact.liquid.waveImpactMultiplier;
            var surface = contact.region.getSurface();
            if (impact) surface.disturb(contact.sampleX, toPixels(velocity.y) * response);
            if (wake) surface.addWake(contact.left, contact.right, toPixels(velocity.x), response, delta);
        }
    }

    private boolean touchesSurface(Body body, WaveContact contact) {
        LiquidRegion region = contact.region;
        boolean wet = false;
        contact.intersectsSurface = false;
        Vector2 pos = body.getPosition();
        float cos = (float) Math.cos(body.getAngle());
        float sin = (float) Math.sin(body.getAngle());
        Array<Fixture> fixtures = body.getFixtureList();
        for (int i = 0; i < fixtures.size; i++) {
            Fixture fixture = fixtures.get(i);
            if (!isSubmersibleFixture(fixture)) continue;
            float left, right, bottom, top;
            if (fixture.getShape() instanceof CircleShape circle) {
                Vector2 center = body.getWorldPoint(circle.getPosition());
                left = center.x - circle.getRadius();
                right = center.x + circle.getRadius();
                bottom = center.y - circle.getRadius();
                top = center.y + circle.getRadius();
            } else if (fixture.getShape() instanceof PolygonShape polygon) {
                FixtureCache cache = getOrBuildFixtureCache(fixture, polygon);
                left = bottom = Float.MAX_VALUE;
                right = top = -Float.MAX_VALUE;
                for (int j = 0; j < cache.count; j++) {
                    float x = pos.x + cos * cache.localX[j] - sin * cache.localY[j];
                    float y = pos.y + sin * cache.localX[j] + cos * cache.localY[j];
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    bottom = Math.min(bottom, y);
                    top = Math.max(top, y);
                }
            } else continue;
            if (toPixels(right) < region.getX() || toPixels(left) > region.getX() + region.getWidth()
                || toPixels(top) < region.getY()) continue;
            float x = toPixels((left + right) * 0.5f);
            float depth = region.getSurfaceY(x) - toPixels(bottom);
            if (depth <= (contact.wet ? -0.1f : 0f)) continue;
            wet = true;
            if (depth <= 0 || depth > toPixels(top - bottom)) continue;

            // Uma única esteira por corpo na região, mesmo com várias fixtures no casco.
            float start = Math.max(region.getX(), toPixels(left));
            float end = Math.min(region.getX() + region.getWidth(), toPixels(right));
            contact.left = contact.intersectsSurface ? Math.min(contact.left, start) : start;
            contact.right = contact.intersectsSurface ? Math.max(contact.right, end) : end;
            contact.intersectsSurface = true;
            contact.sampleX = (contact.left + contact.right) * 0.5f;
        }
        return wet;
    }

    private final IdentityHashMap<Fixture, FixtureCache>
        fixtureCache = new IdentityHashMap<>();

    private boolean disposed = false;
    /**
     * Único gatilho para reaplicar massa/inércia/centro no Box2D.
     * Ativado apenas por mudanças que de fato alteram o comportamento
     * físico do corpo: massa e centro de massa. Volume NÃO ativa isso:
     * volume só alimenta objectDensity, a escala do empuxo (volumeScale)
     * e a massa de equilíbrio, sem precisar tocar o body.
     */
    private boolean physicsMassDataDirty = false;

    /**
     * Gatilho separado, mais barato: só recalcula objectDensity
     * (mass / volume efetivo). Nunca chama resetMassData/setMassData.
     */
    private boolean densityDirty = false;

    private boolean geometryProbeCached = false;
    private float cachedProbedMass;
    private float cachedProbedI;
    private final Vector2 cachedProbedCenter = new Vector2();

    // ============================================================
    // VOLUME (manual x automático) E FLUTUABILIDADE NEUTRA
    // ============================================================

    /**
     * Fonte do volume que o objeto desloca:
     * false (padrão) = vem da geometria do body (área das fixtures não-sensor);
     * true = vem de setVolume(), na mão (m², a mesma unidade da área das fixtures).
     * Com true, o empuxo é escalado por volume / áreaDaGeometria: um volume menor
     * que a geometria desloca menos água.
     */
    private boolean manualVolume = false;

    /// Se setVolume() já foi chamado. Com manualVolume ligado e nenhum volume definido, usa a geometria (em vez de zerar o empuxo)
    private boolean volumeAssigned = false;

    /**
     * Se true, em vez do empuxo por fixture, aplica só a força de flutuação neutra do
     * líquido atual (massa de equilíbrio * gravidade) e leva a massa do objeto à massa
     * de equilíbrio. Ignora submersão e geometria.
     */
    private boolean forceNeutralFloatEffect = false;

    /// Soma das áreas das fixtures não-sensor (m²), calculada sob demanda
    private float geometryArea = 0f;
    private boolean geometryAreaValid = false;

    /// Fator aplicado ao empuxo total: 1 no modo automático; volume / geometryArea no manual
    private float volumeScale = 1f;
    private boolean volumeScaleDirty = true;

    /// Cache da massa de equilíbrio: só recalcula se o líquido atual, o volume efetivo ou o modo mudaram
    private LiquidData neutralLiquidCache;
    private float neutralEquilibriumMass = 0f;
    private boolean neutralDirty = true;
    private java.util.function.DoubleSupplier payload;
    private float baseMass;
    private float carriedMass;

    public void setPayloadSource(java.util.function.DoubleSupplier source) {
        payload = source;
    }

    public float getBaseMass() { return baseMass; }


    public PhysicalLiquidInteractionComponent(PhysicalLiquidInteractableObjectII owner) {
        super(owner, owner.getMoveC());
        this.physicsC = owner.getPhysicsC();
    }

    // ============================================================
    // CICLO PRINCIPAL
    // ============================================================

    @Override
    public void update(float delta) {
        if (isCanInteract() && !waveContacts.isEmpty()) updateWaveContacts(delta);
        updateLiquidState();
        updateSimulation(delta);
    }

    @Override
    protected void updateSimulation(float delta) {
        boolean shouldSimulate = isCanInteract() && !liquidAndRegionMap.isEmpty();

        cachedSubmersionFraction = shouldSimulate ? sampleSubmersion() : 0f;
        applyChange(shouldSimulate);

        // Neutro: a massa é levada à massa de equilíbrio do líquido atual ANTES de resolver os dados sujos,
        // para o MassData novo entrar no body neste mesmo frame, antes da força.
        if (payload != null) carriedMass = (float) payload.getAsDouble();
        if (forceNeutralFloatEffect && shouldSimulate && highestDensityLiquidBuffer != null) {
            syncNeutralMass();
        } else if (payload != null && mass != baseMass + carriedMass) {
            applyMass(baseMass + carriedMass);
        }

        resolveDirtyPhysicsData();

        if (!shouldSimulate
            || highestDensityLiquidBuffer == null
            || currentLiquidRegionBuffer == null) {
            return;
        }

        if (forceNeutralFloatEffect) {
            applyNeutralFloatEffect();
            applyLinearDrag(true);
        } else {
            applyBuoyancyForEachFixture();
            applyLinearDrag(false);
        }

        owner.inLiquidUpdate();
    }

    @Override
    public void postUpdate() {
    }

    @Override
    public void initObject() {
    }

    float originalRotationDamping;

    @Override
    protected void onLiquidEnter() {
    }

    @Override
    protected void onLiquidExit() {
    }

    // ============================================================
    // FLUTUABILIDADE NEUTRA
    // ============================================================

    /**
     * Massa de equilíbrio do líquido atual: densidade do líquido * volume efetivo
     * (manual ou da geometria, conforme manualVolume). É a massa em que o objeto,
     * totalmente submerso, tem peso igual ao empuxo. Recalculada só quando algo mudou.
     * Só chamar com highestDensityLiquidBuffer != null.
     */
    private float resolveNeutralMass() {
        if (neutralDirty || neutralLiquidCache != highestDensityLiquidBuffer) {
            neutralLiquidCache = highestDensityLiquidBuffer;
            neutralEquilibriumMass = highestDensityLiquidBuffer.density * getEffectiveVolume();
            neutralDirty = false;
        }

        // Neutral mode compensates the load too, without changing the saved dry mass.
        return neutralEquilibriumMass + carriedMass;
    }

    /// No modo neutro a massa do objeto é a massa de equilíbrio: peso e empuxo ficam iguais por construção
    private void syncNeutralMass() {
        float equilibriumMass = resolveNeutralMass();

        if (equilibriumMass > 0f && equilibriumMass != mass) {
            applyMass(equilibriumMass);
        }
    }

    /**
     * Força de flutuação equivalente ao líquido atual: massaDeEquilíbrio * |g| * gravityScale,
     * aplicada no centro de massa (sem torque), com submersão total (ignora fração e geometria).
     * Como syncNeutralMass iguala a massa do body à massa de equilíbrio, a força anula o peso.
     */
    private void applyNeutralFloatEffect() {
        float equilibriumMass = resolveNeutralMass();

        if (equilibriumMass <= 0f) {
            floatEffectValue = 0f;
            return;
        }

        Body body = physicsC.getObject().getBody();

        float gravity = Math.abs(body.getWorld().getGravity().y);

        floatEffectValue = equilibriumMass * gravity * body.getGravityScale();

        body.applyForceToCenter(
            0f,
            floatEffectValue,
            true
        );
    }

    /// Massa na qual o objeto, totalmente submerso no líquido atual, fica em equilíbrio (0 se fora de líquido)
    public float getEquilibriumMass() {
        if (highestDensityLiquidBuffer == null) return 0f;

        return highestDensityLiquidBuffer.density * getEffectiveVolume();
    }

    // ============================================================
    // EMPUXO POR FIXTURE
    // ============================================================

    private void applyBuoyancyForEachFixture() {
        Body body = physicsC.getObject().getBody();

        resolveVolumeScale(body);

        // Volume manual zero: não desloca água, não há o que calcular
        if (volumeScale <= 0f) {
            floatEffectValue = 0f;
            return;
        }

        float liquidDensity = highestDensityLiquidBuffer.density;
        float gravity = Math.abs(body.getWorld().getGravity().y);
        boolean canRotate = !body.isFixedRotation();

        Array<Fixture> fixtures = body.getFixtureList();

        float totalBuoyancyMagnitude = 0f;
        float weightedX = 0f;
        float weightedY = 0f;

        for (int i = 0; i < fixtures.size; i++) {
            Fixture fixture = fixtures.get(i);
            if (!isSubmersibleFixture(fixture)) continue;

            float buoyancyForceMagnitude = computeFixtureBuoyancy(
                fixture, body, liquidDensity, gravity, canRotate, fixtureBuoyancyPointBuffer
            );

            if (buoyancyForceMagnitude <= 0f) continue;

            totalBuoyancyMagnitude += buoyancyForceMagnitude;

            if (canRotate) {
                weightedX += fixtureBuoyancyPointBuffer.x * buoyancyForceMagnitude;
                weightedY += fixtureBuoyancyPointBuffer.y * buoyancyForceMagnitude;
            }
        }

        floatEffectValue = totalBuoyancyMagnitude;
        if (totalBuoyancyMagnitude <= 0f) return;

        if (canRotate) {
            floatApplicationPoint.set(
                weightedX / totalBuoyancyMagnitude,
                weightedY / totalBuoyancyMagnitude
            );

            body.applyForce(
                0f,
                floatEffectValue,
                floatApplicationPoint.x,
                floatApplicationPoint.y,
                true
            );
        } else {
            body.applyForceToCenter(
                0f,
                floatEffectValue * 20f,
                true
            );
        }
    }

    private boolean isSubmersibleFixture(Fixture fixture) {
        // A solda colide com veículos, mas só o casco desloca líquido.
        return !fixture.isSensor() && (fixture.getFilterData().categoryBits & LIQUID_SUBMERGEABLE.bit()) != 0;
    }

    private float computeFixtureBuoyancy(
        Fixture fixture,
        Body body,
        float liquidDensity,
        float gravity,
        boolean canRotate,
        Vector2 outPoint
    ) {
        Shape shape = fixture.getShape();

        if (shape instanceof CircleShape) {
            return computeCircleBuoyancy(
                (CircleShape) shape,
                body,
                liquidDensity,
                gravity,
                canRotate,
                outPoint
            );
        }

        if (shape instanceof PolygonShape) {
            return computePolygonBuoyancy(
                fixture,
                (PolygonShape) shape,
                body,
                liquidDensity,
                gravity,
                canRotate,
                outPoint
            );
        }

        return 0f;
    }

    private float computeCircleBuoyancy(
        CircleShape circle,
        Body body,
        float liquidDensity,
        float gravity,
        boolean canRotate,
        Vector2 outPoint
    ) {
        Vector2 bodyPos = body.getPosition();
        float bodyAngle = body.getAngle();

        float localX = circle.getPosition().x;
        float localY = circle.getPosition().y;

        float cos = (float) Math.cos(bodyAngle);
        float sin = (float) Math.sin(bodyAngle);

        float centerX = bodyPos.x + (cos * localX - sin * localY);
        float centerY = bodyPos.y + (sin * localX + cos * localY);

        float r = circle.getRadius();

        float minY = centerY - r;
        float maxY = centerY + r;

        float surfaceY = toMeters(currentLiquidRegionBuffer.getSurfaceY(toPixels(centerX)));
        float fraction = calculateSubmersionFraction(minY, maxY, surfaceY);
        if (fraction < MIN_FRACTION_TO_APPLY_FORCE) return 0f;

        // Cálculo normal; volumeScale é 1 no modo automático e (volume manual / geometria) no manual
        float area = (float) Math.PI * r * r * volumeScale;
        float magnitude = liquidDensity * area * fraction * gravity;

        if (canRotate) {
            float depth = surfaceY - centerY;
            float clampedDepth = Math.max(-r, Math.min(r, depth));
            outPoint.set(centerX, centerY + clampedDepth * 0.5f);
        }

        return magnitude;
    }

    private float computePolygonBuoyancy(
        Fixture fixture,
        PolygonShape poly,
        Body body,
        float liquidDensity,
        float gravity,
        boolean canRotate,
        Vector2 outPoint
    ) {
        FixtureCache cache = getOrBuildFixtureCache(fixture, poly);
        int count = cache.count;

        Vector2 bodyPos = body.getPosition();
        float bodyAngle = body.getAngle();
        float cos = (float) Math.cos(bodyAngle);
        float sin = (float) Math.sin(bodyAngle);

        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;

        for (int i = 0; i < count; i++) {
            float lx = cache.localX[i];
            float ly = cache.localY[i];

            float wx = bodyPos.x + (cos * lx - sin * ly);
            float wy = bodyPos.y + (sin * lx + cos * ly);

            minX = Math.min(minX, wx);
            maxX = Math.max(maxX, wx);
            worldVertexX[i] = wx;
            worldVertexY[i] = wy;

            if (wy < minY) minY = wy;
            if (wy > maxY) maxY = wy;
        }

        float surfaceY = toMeters(currentLiquidRegionBuffer.getSurfaceY(toPixels((minX + maxX) * 0.5f)));
        float fraction = calculateSubmersionFraction(minY, maxY, surfaceY);
        if (fraction < MIN_FRACTION_TO_APPLY_FORCE) return 0f;

        // Em cascos triangulados, a fração de altura não representa a área de cada triângulo.
        if (clipDisplacedArea) {
            float submerged;
            if (fraction >= 1f) {
                submerged = cache.area;
                if (canRotate) computePolygonCentroid(worldVertexX,worldVertexY,count,outPoint);
            } else {
                int n = buildClippedPolygon(count,surfaceY,clippedX,clippedY);
                if (n < 3) return 0;
                submerged = computePolygonCentroid(clippedX,clippedY,n,outPoint);
            }
            return liquidDensity * submerged * volumeScale * gravity;
        }

        // Cálculo normal; volumeScale é 1 no modo automático e (volume manual / geometria) no manual
        float area = cache.area * volumeScale;
        if (area <= 0f) return 0f;

        float magnitude = liquidDensity * area * fraction * gravity;

        if (!canRotate) return magnitude;

        if (fraction >= 1f) {
            outPoint.set(body.getWorldPoint(massDataBuffer.center));
            return magnitude;
        }

        int clippedCount = buildClippedPolygon(count, surfaceY, clippedX, clippedY);
        boolean found = clippedCount >= 3 && computePolygonCentroid(clippedX, clippedY, clippedCount, outPoint)>0;

        if (!found) {
            outPoint.set((worldVertexX[0] + worldVertexX[count - 1]) * 0.5f, (minY + maxY) * 0.5f);
        }

        return magnitude;
    }

    private FixtureCache getOrBuildFixtureCache(Fixture fixture, PolygonShape poly) {
        FixtureCache cache = fixtureCache.get(fixture);
        if (cache != null) return cache;

        int count = poly.getVertexCount();
        float[] xs = new float[count];
        float[] ys = new float[count];

        float area = 0f;

        for (int i = 0; i < count; i++) {
            poly.getVertex(i, fixtureVertexBuffer);
            xs[i] = fixtureVertexBuffer.x;
            ys[i] = fixtureVertexBuffer.y;
        }

        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            area += (xs[i] * ys[next]) - (xs[next] * ys[i]);
        }

        area = Math.abs(area) * 0.5f;

        cache = new FixtureCache(xs, ys, count, area);
        fixtureCache.put(fixture, cache);
        return cache;
    }

    // ============================================================
    // CENTROIDE / CLIPPING
    // ============================================================

    private int buildClippedPolygon(int count, float surfaceY, float[] outX, float[] outY) {
        int written = 0;

        float prevX = worldVertexX[count - 1];
        float prevY = worldVertexY[count - 1];
        float prevDepth = surfaceY - prevY;

        for (int i = 0; i < count; i++) {
            float currX = worldVertexX[i];
            float currY = worldVertexY[i];
            float currDepth = surfaceY - currY;

            boolean crossesSurface = (prevDepth >= 0f) != (currDepth >= 0f);
            if (crossesSurface && written < outX.length) {
                float t = prevDepth / (prevDepth - currDepth);
                outX[written] = prevX + (currX - prevX) * t;
                outY[written] = prevY + (currY - prevY) * t;
                written++;
            }

            if (currDepth >= 0f && written < outX.length) {
                outX[written] = currX;
                outY[written] = currY;
                written++;
            }

            prevX = currX;
            prevY = currY;
            prevDepth = currDepth;
        }

        return written;
    }

    private float computePolygonCentroid(float[] xs, float[] ys, int count, Vector2 out) {
        float signedAreaSum = 0f;
        float cxSum = 0f;
        float cySum = 0f;

        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;

            float cross = (xs[i] * ys[next]) - (xs[next] * ys[i]);
            signedAreaSum += cross;
            cxSum += (xs[i] + xs[next]) * cross;
            cySum += (ys[i] + ys[next]) * cross;
        }

        float area = signedAreaSum * 0.5f;
        if (Math.abs(area) < 1e-6f) return 0;

        float factor = 1f / (6f * area);
        out.set(cxSum * factor, cySum * factor);
        return Math.abs(area);
    }

    // ============================================================
    // GEOMETRIA AUXILIAR
    // ============================================================

    // Mede a altura submersa mesmo quando a flutuação neutra dispensa o empuxo por fixture.
    private float sampleSubmersion() {
        if (currentLiquidRegionBuffer == null) return 0f;
        var object = physicsC.getObject();
        Vector2 center = object.getBody().getPosition();
        float halfHeight = object.getTransform().dimensions.y * 0.5f;
        float y = toPixels(center.y);
        float surface = currentLiquidRegionBuffer.getSurfaceY(toPixels(center.x));
        return calculateSubmersionFraction(y - halfHeight, y + halfHeight, surface);
    }

    private float calculateSubmersionFraction(float minY, float maxY, float surfaceY) {
        if (maxY <= surfaceY) return 1f;
        if (minY >= surfaceY) return 0f;

        float effectiveHeight = maxY - minY;
        if (effectiveHeight <= 0f) return 0f;

        float fraction = (surfaceY - minY) / effectiveHeight;
        return fraction < 0f ? 0f : Math.min(fraction, 1f);
    }

    // ============================================================
    // DRAG LINEAR
    // ============================================================

    /**
     * Modo normal: idêntico ao original (inclui o "+1" e sobrescreve floatEffectValue).
     * Modo neutro: só o amortecimento, sem o "+1" (que é uma força constante para cima de valor
     * igual ao drag e tiraria o objeto do equilíbrio), e sem sobrescrever floatEffectValue,
     * que fica com a força neutra.
     */
    private void applyLinearDrag(boolean neutral) {
        if (highestDragLiquidBuffer == null) return;

        Body body = physicsC.getObject().getBody();
        float verticalVelocity = body.getLinearVelocity().y;

        float dragStrength = highestDragLiquidBuffer.drag;
        if (dragStrength <= 0f) return;

        if (neutral) {
            float neutralDrag = verticalVelocity * -dragStrength * body.getMass() * dragStrength;

            body.applyForceToCenter(
                0f,
                neutralDrag,
                true
            );
            return;
        }

        //Adicionamos um calculo pra determinar o drag de flutuabilidade, sendo este um calculo bem específico,
        // porém usamos +1 na massa pra tentar amenizar o efeito chato de quando chega a 0
        float drag = (verticalVelocity * -dragStrength * body.getMass() + 1) * dragStrength;
        body.applyForceToCenter(0f, drag, true);
    }

    // ============================================================
    // VOLUME EFETIVO / ESCALA DO EMPUXO
    // ============================================================

    /// Soma das áreas das fixtures não-sensor (m²), calculada uma vez e invalidada junto com a sonda de geometria
    private void ensureGeometryArea() {
        if (geometryAreaValid) return;

        Body body = physicsC.getObject().getBody();
        if (body == null) return;

        float total = 0f;
        Array<Fixture> fixtures = body.getFixtureList();

        for (int i = 0; i < fixtures.size; i++) {
            Fixture fixture = fixtures.get(i);
            if (!isSubmersibleFixture(fixture)) continue;

            Shape shape = fixture.getShape();

            if (shape instanceof CircleShape) {
                float r = ((CircleShape) shape).getRadius();
                total += (float) Math.PI * r * r;
            } else if (shape instanceof PolygonShape) {
                total += getOrBuildFixtureCache(fixture, (PolygonShape) shape).area;
            }
        }

        geometryArea = total;
        geometryAreaValid = true;
    }

    /// Só recalcula quando volume, modo ou geometria mudaram; no caminho normal é um boolean
    private void resolveVolumeScale(Body body) {
        if (!volumeScaleDirty) return;

        if (manualVolume && volumeAssigned) {
            ensureGeometryArea();
            volumeScale = (geometryArea > 0f)
                ? Math.max(volume, 0f) / geometryArea
                : 1f;
        } else {
            volumeScale = 1f;
        }

        volumeScaleDirty = false;
    }

    /// Volume que o objeto realmente desloca: o manual (setVolume) ou a área da geometria do body, conforme a flag
    public float getEffectiveVolume() {
        if (manualVolume && volumeAssigned) return volume;

        ensureGeometryArea();
        return geometryArea;
    }

    /// Área das fixtures não-sensor do body (m²). Útil para definir um volume manual como fração da geometria
    public float getGeometryArea() {
        ensureGeometryArea();
        return geometryArea;
    }

    // ============================================================
    // MASSA / DENSIDADE / INÉRCIA
    // ============================================================

    private void resolveDirtyPhysicsData() {
        if ((!inLiquid && payload == null) ||
            !physicsMassDataDirty && !densityDirty
        ) return;

        if (densityDirty) {
            float effectiveVolume = getEffectiveVolume();

            objectDensity = (effectiveVolume > 0f)
                ? (mass / effectiveVolume)
                : Float.MAX_VALUE
            ;

            densityDirty = false;
        }

        if (physicsMassDataDirty) {
            applyAllMassDataToBody();
            physicsMassDataDirty = false;
        }
    }

    private void ensureGeometryProbe(Body body) {
        if (geometryProbeCached) return;

        Array<Fixture> fixtures = body.getFixtureList();

        for (int i = 0; i < fixtures.size; i++) {
            Fixture fixture = fixtures.get(i);
            if (fixture.isSensor()) continue;
            fixture.setDensity(MASS_PROBE_DENSITY);
        }

        body.resetMassData();
        MassData probed = body.getMassData();

        for (int i = 0; i < fixtures.size; i++) {
            Fixture fixture = fixtures.get(i);
            if (fixture.isSensor()) continue;
            fixture.setDensity(0f);
        }

        cachedProbedMass = probed.mass;
        cachedProbedI = probed.I;
        cachedProbedCenter.set(probed.center);

        geometryProbeCached = true;
    }

    private void applyAllMassDataToBody() {
        Body body = physicsC.getObject().getBody();

        ensureGeometryProbe(body);

        if (cachedProbedMass <= 0f) {
            massDataBuffer.mass = mass;
            massDataBuffer.I = Math.max(mass * 1e-3f, 1e-4f);
            massDataBuffer.center.set(centerOfMass);
            body.setMassData(massDataBuffer);
            return;
        }

        massDataBuffer.mass = mass;
        massDataBuffer.I = getFinalI();
        massDataBuffer.center.set(centerOfMass);
        body.setMassData(massDataBuffer);
    }

    private float getFinalI() {
        float gyrationRadiusSq = cachedProbedI / cachedProbedMass;
        float iAtProbeCenter = mass * gyrationRadiusSq;

        float dx = centerOfMass.x - cachedProbedCenter.x;
        float dy = centerOfMass.y - cachedProbedCenter.y;
        float dSq = dx * dx + dy * dy;

        float finalI = iAtProbeCenter + mass * dSq;

        return (finalI > 0f) ? finalI : Math.max(mass * 1e-3f, 1e-4f);
    }

    @Override
    public void setMass(float mass) {
        baseMass = mass;
        if (payload != null) carriedMass = (float) payload.getAsDouble();
        applyMass(baseMass + carriedMass);
    }

    private void applyMass(float mass) {
        this.mass = mass;

        physicsMassDataDirty = true;
        densityDirty = true;

        markUpdateSimulationData();
    }

    @Override
    public void setVolume(float volume) {
        //Aplicamos o volume passado considerando a questão física
        this.volume = toMeters(     //Consideramos o cálculo de estabilização para metros padrão
            toMeters(volume)        //Compensamos pelo calculo de volume comum no setManual
        );
        this.volumeAssigned = true;

        // volume NÃO afeta I nem center: só densidade, escala do empuxo e massa de equilíbrio
        densityDirty = true;
        volumeScaleDirty = true;
        neutralDirty = true;

        markUpdateSimulationData();
    }

    /**
     * Define se o volume vem de setVolume() (true) ou da geometria do body (false, padrão).
     * Com true, o empuxo é escalado por volume / áreaDaGeometria; volume 0 = não desloca água.
     * Defina o volume (setVolume) junto, na mesma unidade da área das fixtures (m²).
     */
    public void setManualVolume(boolean manualVolume) {
        if (this.manualVolume == manualVolume) return;

        this.manualVolume = manualVolume;

        densityDirty = true;
        volumeScaleDirty = true;
        neutralDirty = true;

        markUpdateSimulationData();
    }

    public boolean isManualVolume() {
        return manualVolume;
    }

    /**
     * Liga/desliga a flutuabilidade neutra: em líquido, a massa vai para a massa de equilíbrio do
     * líquido atual e só a força neutra é aplicada, ignorando submersão e geometria.
     */
    public void setForceNeutralFloatEffect(boolean forceNeutralFloatEffect) {
        if (this.forceNeutralFloatEffect == forceNeutralFloatEffect) return;

        this.forceNeutralFloatEffect = forceNeutralFloatEffect;

        neutralDirty = true;

        resetSimulatedFloatation();
    }

    public boolean isForceNeutralFloatEffect() {
        return forceNeutralFloatEffect;
    }

    @Override
    public void updateCenterOfMass(float x, float y) {
        if (centerOfMass.x == x && centerOfMass.y == y) return;

        super.updateCenterOfMass(x, y);

        physicsMassDataDirty = true;

        markUpdateSimulationData();
    }

    @Override
    public void updateCenterOfMass(Vector2 centerOfMass) {
        updateCenterOfMass(centerOfMass.x, centerOfMass.y);
    }

    /// Deve ser chamado ao alterar a geometria real do corpo
    public void leaveRoom() {
        waveContacts.clear();
        liquidAndRegionMap.clear();
        fixtureCache.clear();
        invalidateGeometryProbe();
        physicsMassDataDirty = true;
    }

    public void invalidateGeometryProbe() {
        geometryProbeCached = false;

        geometryAreaValid = false;
        volumeScaleDirty = true;
        densityDirty = true;
        neutralDirty = true;
    }

    // ============================================================
    // ESTADO DE LÍQUIDO / REGIÃO
    // ============================================================

    protected boolean updateCurrentRegion() {
        if (liquidAndRegionMap.isEmpty()) {
            currentLiquidRegionBuffer = null;
            return false;
        }

        if (liquidAndRegionMap.size() == 1) {
            ArrayList<LiquidRegion> onlyList = liquidAndRegionMap.values().iterator().next();
            if (onlyList.size() == 1) {
                currentLiquidRegionBuffer = onlyList.get(0);
                return true;
            }
        }

        Vector2 objectCenter = physicsC.getObject().getBody().getWorldCenter();
        float objectCenterX = toPixels(objectCenter.x);
        float objectCenterY = toPixels(objectCenter.y);

        currentLiquidRegionBuffer = getLiquidRegion(objectCenterX, objectCenterY);

        return true;
    }

    private LiquidRegion getLiquidRegion(float objectCenterX, float objectCenterY) {
        LiquidRegion closestRegion = null;
        float closestDistance = Float.MAX_VALUE;

        for (Map.Entry<LiquidData, ArrayList<LiquidRegion>> entry : liquidAndRegionMap.entrySet()) {
            ArrayList<LiquidRegion> list = entry.getValue();

            for (int i = 0; i < list.size(); i++) {
                LiquidRegion region = list.get(i);
                if (region == null) continue;

                float regionCenterX = region.getX() + (region.getWidth() * 0.5f);
                float regionCenterY = region.getY() + (region.getHeight() * 0.5f);

                float dx = objectCenterX - regionCenterX;
                float dy = objectCenterY - regionCenterY;

                float distance = (dx * dx) + (dy * dy);

                if (distance < closestDistance) {
                    closestDistance = distance;
                    closestRegion = region;
                }
            }
        }

        return closestRegion;
    }

    protected boolean updateCurrentLiquidData() {
        if (liquidAndRegionMap.isEmpty()) {
            highestDensityLiquidBuffer = null;
            highestDragLiquidBuffer = null;
            return false;
        }

        if (liquidAndRegionMap.size() == 1) {
            LiquidData onlyData = liquidAndRegionMap.keySet().iterator().next();
            highestDensityLiquidBuffer = onlyData;
            highestDragLiquidBuffer = onlyData;
            return true;
        }

        LiquidData highestDensity = null;
        LiquidData highestDrag = null;

        for (LiquidData data : liquidAndRegionMap.keySet()) {
            if (highestDensity == null) {
                highestDensity = data;
                highestDrag = data;
                continue;
            }

            if (data.density > highestDensity.density) highestDensity = data;
            if (data.drag > highestDrag.drag) highestDrag = data;
        }

        highestDensityLiquidBuffer = highestDensity;
        highestDragLiquidBuffer = highestDrag;

        return true;
    }

    // ============================================================
    // FINALIZAÇÃO
    // ============================================================

    @Override
    public void executeDispose() {
        waveContacts.clear();
        liquidAndRegionMap.clear();
        fixtureCache.clear();
    }

    @Override
    public void nullifyReferences() {

    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    /**
     * Cache por fixture.
     * Cada polygon shape guarda vértices locais + área.
     * Isso evita chamar getVertex() e recalcular área todo frame.
     */
    private static final class FixtureCache {
        final float[] localX;
        final float[] localY;
        final int count;
        final float area;

        FixtureCache(float[] localX, float[] localY, int count, float area) {
            this.localX = localX;
            this.localY = localY;
            this.count = count;
            this.area = area;
        }
    }
}
