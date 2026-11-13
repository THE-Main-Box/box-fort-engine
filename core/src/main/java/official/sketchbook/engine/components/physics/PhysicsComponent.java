package official.sketchbook.engine.components.physics;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Fixture;
import com.badlogic.gdx.physics.box2d.MassData;
import com.badlogic.gdx.utils.Array;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.PhysicalObjectII;
import official.sketchbook.engine.components.interfaces.util.Component;

import static official.sketchbook.PhysicsConfiguration.*;


public class PhysicsComponent implements Component {

    // ============================================================
    // CONSTANTES DO PIPELINE DE MASSA
    // ============================================================

    /// Massa mínima aceita; abaixo disso usamos FALLBACK_MASS
    private static final float MIN_MASS = 1e-4f;
    private static final float FALLBACK_MASS = 0.4f;

    /// Tolerâncias para considerar que um valor realmente mudou (evita reaplicar MassData à toa)
    private static final float MASS_EPSILON = 1e-5f;
    private static final float CENTER_EPSILON = 1e-5f;

    /// Volume mínimo aceito; abaixo disso vira 0
    private static final float MIN_VOLUME = 1e-4f;

    /// Objeto dono do componente
    protected PhysicalObjectII object;

    /// Componente de transformação do dono, referenciado
    protected Transform transform;

    /// Buffer da posição do corpo
    protected final Vector2 tmpPos;
    /// Buffer de impulso a ser aplicado no corpo
    protected final Vector2 tmpImpulse;
    /// Buffer de velocidade a ser aplicado no corpo
    protected final Vector2 tmpVel;

    /// Buffer de diferença de dimensões
    public float
        halfWidth,      //Meia largura
        halfHeight;     //Meia altura

    /// Dita com quem podemos colidir
    private final short maskBit;
    /// Dita quem somos na questão de colisão
    private final short categoryBit;

    /// Propriedades da body
    private final float
        density,
        frict,
        rest;

    /// Valor auxiliar de obtenção de dado de deltaTime
    protected float deltaTime;

    private boolean disposed = false;

    // ============================================================
    // MASSA MANUAL (massa / centro de massa / volume)
    // ============================================================

    /**
     * Quando true, este componente é o ÚNICO escritor de MassData do body.
     * As fixtures do body devem ter density = 0; a massa vem de setMass /
     * setCenterOfMass e é aplicada via body.setMassData(...).
     * Quando false (padrão), nada aqui toca o body: o comportamento antigo
     * (massa vinda da density das fixtures) é preservado.
     */
    private boolean manualMassEnabled = false;

    /// Massa atual em kg (unidades do Box2D)
    private float mass = 0f;
    /// Centro de massa LOCAL ao body, em metros
    private float centerX = 0f, centerY = 0f;
    /// Volume (em 2D: área) usado apenas para calcular a densidade do objeto; não toca o body
    private float volume = 0f;

    /// Houve alteração de massa/centro ainda não aplicada ao body
    private boolean massDirty = false;
    /// Já recebemos ao menos um valor de massa (antes disso não aplicamos nada)
    private boolean massInitialized = false;

    /// Incrementado a cada mudança efetiva de massa, centro ou volume (consumidores podem cachear por versão)
    private int massDataVersion = 0;

    /// Buffer reutilizável para body.setMassData (sem alocação por frame)
    private final MassData massDataBuffer = new MassData();
    private final Vector2 centerBuffer = new Vector2();

    /// Sonda de geometria: massa e inércia (em torno do centróide) das fixtures com density 1
    private boolean probeValid = false;
    private float probeMass = 0f;
    private float probeInertiaAboutCentroid = 0f;


    public PhysicsComponent(
        PhysicalObjectII object,
        int categoryBit,
        int maskBit,
        float density,
        float frict,
        float rest
    ) {
        this.object = object;
        this.transform = object.getTransform();

        this.categoryBit = (short) categoryBit;
        this.maskBit = (short) maskBit;

        this.density = density;
        this.frict = frict;
        this.rest = rest;

        this.tmpImpulse = new Vector2();
        this.tmpVel = new Vector2();
        this.tmpPos = new Vector2();


        this.halfWidth = transform.dimensions.x / 2;

        this.halfHeight = transform.dimensions.y / 2;
    }

    // ============================================================
    // API DE MASSA
    // ============================================================

    /**
     * Liga/desliga o modo de massa manual. Ao ligar, marca sujo para que o
     * próximo resolveMassData() aplique o que já foi definido.
     */
    public final void enableManualMass(boolean enabled) {
        if (manualMassEnabled == enabled) return;
        manualMassEnabled = enabled;
        if (enabled && massInitialized) massDirty = true;
    }

    public final boolean isManualMassEnabled() {
        return manualMassEnabled;
    }

    /**
     * Define a massa (kg). Valores abaixo de 1e-4 viram 0.4f. Só marca sujo
     * se o valor mudou além da tolerância.
     */
    public final void setMass(float newMass) {
        if (newMass < MIN_MASS) newMass = FALLBACK_MASS;

        if (massInitialized && Math.abs(newMass - mass) <= MASS_EPSILON) return;

        mass = newMass;
        massInitialized = true;
        massDirty = true;
        massDataVersion++;
    }

    /**
     * Define o centro de massa em coordenadas LOCAIS ao body, em METROS.
     */
    public final void setCenterOfMass(float x, float y) {
        if (Math.abs(x - centerX) <= CENTER_EPSILON && Math.abs(y - centerY) <= CENTER_EPSILON) return;

        centerX = x;
        centerY = y;
        massDirty = true;
        massDataVersion++;
    }

    /**
     * Define massa e centro de massa de uma vez (caminho usado pelo SubmarineNode).
     */
    public final void setMassProperties(float newMass, float x, float y) {
        setMass(newMass);
        setCenterOfMass(x, y);
    }

    /**
     * Define o volume (em 2D, área). Não toca o body: só afeta getObjectDensity().
     */
    public final void setVolume(float newVolume) {
        if (newVolume < MIN_VOLUME) newVolume = 0f;
        if (newVolume == volume) return;

        volume = newVolume;
        massDataVersion++;
    }

    public final float getMass() {
        return mass;
    }

    public final float getCenterOfMassX() {
        return centerX;
    }

    public final float getCenterOfMassY() {
        return centerY;
    }

    public final float getVolume() {
        return volume;
    }

    /// Densidade do objeto como um todo (massa / volume); 0 se não houver volume
    public final float getObjectDensity() {
        return volume > 0f ? mass / volume : 0f;
    }

    /// Versão dos dados de massa; muda quando massa, centro ou volume mudam
    public final int getMassDataVersion() {
        return massDataVersion;
    }

    /// Deve ser chamado se a geometria (fixtures) do body mudar
    public final void invalidateGeometryProbe() {
        probeValid = false;
        if (massInitialized) massDirty = true;
    }

    /**
     * Aplica ao body os dados de massa pendentes. Barato quando não há nada
     * sujo (um boolean). Chamado automaticamente em update(), mas pode ser
     * chamado diretamente (ex.: logo após criar o body), SEMPRE fora do
     * step do Box2D (nunca dentro de callbacks de contato).
     */
    public final void resolveMassData() {
        if (!manualMassEnabled || !massDirty || !massInitialized || disposed) return;

        final Body body = object.getBody();
        if (body == null) return;

        if (!ensureGeometryProbe(body)) return; // sem fixtures físicas ainda: continua sujo

        final float scale = mass / probeMass;

        // Inércia em torno do centro de massa escalada pela massa; MassData.I é em torno da ORIGEM do body
        final float inertiaAboutCenter = probeInertiaAboutCentroid * scale;
        final float inertiaAboutOrigin = inertiaAboutCenter + mass * (centerX * centerX + centerY * centerY);

        centerBuffer.set(centerX, centerY);
//        massDataBuffer.setMass(mass);
        massDataBuffer.mass = mass;
//        massDataBuffer.setCenter(centerBuffer);
        massDataBuffer.center.set(centerBuffer);

//        massDataBuffer.setI(inertiaAboutOrigin);
        massDataBuffer.I = inertiaAboutOrigin;

        body.setMassData(massDataBuffer);

        massDirty = false;
    }

    /**
     * Mede UMA vez a massa e a inércia da geometria com density 1 nas
     * fixtures não-sensor. As densities originais são restauradas. Retorna
     * false se não há fixture física para medir.
     */
    private boolean ensureGeometryProbe(Body body) {
        if (probeValid) return true;

        final Array<Fixture> fixtures = body.getFixtureList();
        final int count = fixtures.size;
        if (count == 0) return false;

        final float[] savedDensities = new float[count]; // alocação única (só roda na sonda)
        boolean hasPhysical = false;

        for (int i = 0; i < count; i++) {
            Fixture f = fixtures.get(i);
            savedDensities[i] = f.getDensity();

            if (f.isSensor()) {
                f.setDensity(0f);
            } else {
                f.setDensity(1f);
                hasPhysical = true;
            }
        }

        if (hasPhysical) {
            body.resetMassData();

            final float m1 = body.getMass();
            final Vector2 localCenter = body.getLocalCenter();
            final float inertiaOrigin = body.getInertia();

            probeMass = m1;
            probeInertiaAboutCentroid = inertiaOrigin
                - m1 * (localCenter.x * localCenter.x + localCenter.y * localCenter.y);
            probeValid = m1 > 0f;
        }

        for (int i = 0; i < count; i++) {
            fixtures.get(i).setDensity(savedDensities[i]);
        }

        return probeValid;
    }

    // ============================================================
    // MOVIMENTO / IMPULSOS (inalterado)
    // ============================================================

    /**
     * Aplica um impulso para alcançar uma velocidade em específico
     * (todos os valores precisam ser em píxels já que serão convertidos em metros)
     *
     * @param xSpeed    velocidade horizontal em píxels
     * @param maxXSpeed velocidade horizontal máxima permitida em píxels
     * @param ySpeed    velocidade vertical em píxels
     * @param maxYSpeed velocidade vertical máxima permitida em píxels
     */
    public void applyImpulseForSpeed(float xSpeed, float ySpeed, float maxXSpeed, float maxYSpeed) {

        updateVelBuffer();

        float desiredX = limitAndConvertSpeedToMeters(
            xSpeed,
            maxXSpeed,
            tmpVel.x
        );

        float desiredY = limitAndConvertSpeedToMeters(
            ySpeed,
            maxYSpeed,
            tmpVel.y
        );

        tmpVel.set(
            desiredX != 0
                ? desiredX - tmpVel.x
                : 0,
            desiredY != 0
                ? desiredY - tmpVel.y
                : 0
        );

        applyImpulse(
            tmpVel.scl(
                object.getBody().getMass()
            )
        );
    }

    //converte os valores de velocidade em pixel para metros, e os limita com base em uma velocidade maxima passada
    public final float limitAndConvertSpeedToMeters(float speedToApply, float maxSpeed, float currentSpeed) {
        if (speedToApply != 0) {
            return Math.max(
                -toMeters(maxSpeed),
                Math.min(
                    toMeters(speedToApply),
                    toMeters(maxSpeed)
                )
            );
        }
        return currentSpeed; // Se speed for 0, não altera a velocidade atual
    }

    /// Aplicamos um impulso diretamente no centro do corpo do objeto
    public final void applyImpulse(Vector2 impulse) {
        object.getBody().applyLinearImpulse(
            impulse,
            object.getBody().getWorldCenter(),
            true
        );
    }

    /// Coloca o objeto na posição da body
    public void syncObjectToBodyPos() {
        transform.pos.x = (
            toPixels(tmpPos.x) - halfWidth
        );
        transform.pos.y = (
            toPixels(tmpPos.y) - halfHeight
        );
        ;
        float bodyAngleDeg = object.getBody().getAngle() * MathUtils.radiansToDegrees;
        if (Math.abs(transform.rotation.z - bodyAngleDeg) >0.01f){
            transform.rotation.z = (bodyAngleDeg);
        }
    }

    public final void rotateBody(float deltaDegrees) {
        if (disposed) return;

        // Early exit para valores irrelevantes
        if (Math.abs(deltaDegrees) < 0.0001f) return;

        // Conversão para radianos e cálculo do novo ângulo
        float deltaRad = deltaDegrees * MathUtils.degreesToRadians;
        float newAngleRad = object.getBody().getAngle() + deltaRad;

        // Normalização do ângulo (sem múltiplos cálculos)
        newAngleRad = normalizeAngle(newAngleRad);

        /// Aplicação com buffer reutilizável
        tmpPos.set(object.getBody().getPosition());
        object.getBody().setTransform(tmpPos, newAngleRad);
        object.getBody().setAngularVelocity(0);
    }

    public final void setBodyRotation(float degrees) {
        if (disposed) return;

        float normalizedDegrees = degrees % 360f;
        float angleRad = normalizedDegrees * MathUtils.degreesToRadians;

        tmpPos.set(object.getBody().getPosition());
        object.getBody().setTransform(tmpPos, angleRad);
        object.getBody().setAngularVelocity(0);
    }

    private float normalizeAngle(float angleRad) {
        if (angleRad > MathUtils.PI) return angleRad - MathUtils.PI2;
        if (angleRad < -MathUtils.PI) return angleRad + MathUtils.PI2;
        return angleRad;
    }

    public final void applyTrajectoryImpulse(float height, float distance) {
        float gravity = Math.abs(object.getBody().getWorld().getGravity().y);
        float mass = object.getBody().getMass();

        float initialVelocityY = (float) Math.copySign(Math.sqrt(2 * gravity * Math.abs(height)), height);
        tmpImpulse.set(distance * mass, initialVelocityY * mass);
        applyImpulse(tmpImpulse);
    }

    /**
     * Aplicamos um impulso de acordo com a direção aplicada
     *
     * @param direction direção que devemos aplicar
     * @param magnitude força/magnitude que o corpo deve se mover naquela direção
     */
    public final void applyDirectionalImpulse(Vector2 direction, float magnitude) {
        tmpImpulse.set(direction);

        /// Normaliza apenas se necessário (len2 > 1)
        if (direction.len2() > 1) {
            tmpImpulse.nor();
        }

        applyImpulse(tmpImpulse.scl(magnitude * object.getBody().getMass()));
    }

    /// Limita a velocidade do corpo usando clamping
    public final void limitVelocity(float maxX, float maxY) {
        updateVelBuffer();

        /// Conversão feita uma vez
        float maxXInMeters = toMeters(maxX);
        float maxYInMeters = toMeters(maxY);

        float limitedX = Math.max(-maxXInMeters, Math.min(tmpVel.x, maxXInMeters));
        float limitedY = Math.max(-maxYInMeters, Math.min(tmpVel.y, maxYInMeters));

        /// Só aplica se houver diferença significativa
        if (Math.abs(tmpVel.x - limitedX) > 0.0001f || Math.abs(tmpVel.y - limitedY) > 0.0001f) {
            object.getBody().setLinearVelocity(limitedX, limitedY);
        }
    }

    /// Define a velocidade do corpo diretamente (sem impulso)
    /// Use para sistemas de movimento custom (como MovementComponent)
    public final void setVelocity(float vx, float vy) {
        if (disposed || object.getBody() == null) return;
        object.getBody().setLinearVelocity(vx, vy);
    }

    /// Define a velocidade do corpo com conversão de píxels para metros
    /// Use quando tem valores em píxels (como do MovementComponent)
    public final void setVelocityFromPixels(float vxPixels, float vyPixels) {
        if (disposed || object.getBody() == null) return;
        object.getBody().setLinearVelocity(
            toMeters(vxPixels),
            toMeters(vyPixels)
        );
    }

    /// Zera a velocidade do corpo (parada completa)
    public final void stopMovement() {
        if (disposed || object.getBody() == null) return;
        object.getBody().setLinearVelocity(0, 0);
    }

    /// Zera a velocidade do eixo X do corpo
    public final void stopMovementX() {
        if (disposed || object.getBody() == null) return;
        object.getBody().setLinearVelocity(
            object.getBody().getLinearVelocity().x,
            0
        );
    }

    /// Zera a velocidade do eixo Y do corpo
    public final void stopMovementY() {
        if (disposed || object.getBody() == null) return;
        object.getBody().setLinearVelocity(
            0,
            object.getBody().getLinearVelocity().y
        );
    }

    /// Zera a velocidade angular (parada rotacional)
    public final void stopRotation() {
        if (disposed || object.getBody() == null) return;
        object.getBody().setAngularVelocity(0);
    }

    /// Obtém a velocidade atual do corpo em píxels por segundo
    public final Vector2 getVelocityInPixels() {
        updateVelBuffer();
        return tmpVel.scl(
            PPM
        );
    }

    public Vector2 getTmpVel() {
        return tmpVel;
    }

    protected final void updateVelBuffer() {
        tmpVel.set(object.getBody().getLinearVelocity());
    }

    protected final void updatePosBuffer() {
        tmpPos.set(object.getBody().getPosition());
    }

    @Override
    public void update(float delta) {
        deltaTime = delta;
        resolveMassData();
    }

    @Override
    public void postUpdate() {
        updatePosBuffer();

        syncObjectToBodyPos();
        object.onObjectAndBodyPosSync();

    }

    @Override
    public void initObject() {

    }

    @Override
    public void executeDispose() {
        this.object.getBody().getWorld().destroyBody(object.getBody());
    }

    public void nullifyReferences() {
        this.object = null;
        this.transform = null;

    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    public PhysicalObjectII getObject() {
        return object;
    }

    public short getMaskBit() {
        return maskBit;
    }

    public short getCategoryBit() {
        return categoryBit;
    }

    public float getDensity() {
        return density;
    }

    public float getFrict() {
        return frict;
    }

    public float getRest() {
        return rest;
    }

    public float getDeltaTime() {
        return deltaTime;
    }
}
