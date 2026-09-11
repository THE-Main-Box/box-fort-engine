package official.sketchbook.game.components_related.vehicle.passenger;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.game.components_related.interfaces.vehicle.VehiclePassenger;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.objects.AxisMovementData;
import official.sketchbook.engine.components.physics.MovableObjectPhysicsComponent;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;

public class VehiclePassengerPhysicsComponent extends MovableObjectPhysicsComponent implements Component {

    private VehicleSection currentSection;

    private MovementComponent moveC;

    private float
        lastSubVelX = 0f,
        lastSubVelY = 0f;

    private boolean
        initialized = false,
        disposed = false;

    // Constantes (evita recriação/lookup)
    private static final float CORRECTION_THRESHOLD = 0.001f;

    public boolean
        autoCorrect = true,
        autoApplySubMovement = true;

    private final AxisMovementData
        xAxis,
        yAxis;

    public VehiclePassengerPhysicsComponent(
        VehiclePassenger object,
        int categoryBit,
        int maskBit,
        float density,
        float frict,
        float rest
    ) {
        super(
            object,
            categoryBit,
            maskBit,
            density,
            frict,
            rest
        );

        this.moveC = object.getMoveC();

        this.xAxis = moveC.dataComponent.xAxis;
        this.yAxis = moveC.dataComponent.yAxis;
    }

    @Override
    public void update(float delta) {
        super.update(delta);
    }

    @Override
    protected void applyMovement() {
        if (currentSection == null || !autoApplySubMovement) {
            super.applyMovement();
            return;
        }

        updateVelBuffer();

        final float subVelX = currentSection.getVelX();
        final float subVelY = currentSection.getVelY();

        // Velocidade relativa atual do jogador em relação ao sub
        final float relVelX = tmpVel.x - subVelX;
        final float relVelY = tmpVel.y - subVelY;

        // Velocidade desejada relativa ao sub
        final float desiredRelX = limitAndConvertSpeedToMeters(
            xAxis.velocity, xAxis.maxVel, relVelX
        );
        final float desiredRelY = limitAndConvertSpeedToMeters(
            yAxis.velocity, yAxis.maxVel, relVelY
        );

        final float impulseX = desiredRelX != 0 ? desiredRelX - relVelX : 0;
        final float impulseY = desiredRelY != 0 ? desiredRelY - relVelY : 0;

        // --- OTIMIZAÇÃO: evita aplicar impulso nulo ---
        if (impulseX == 0f && impulseY == 0f) return;

        tmpVel.set(impulseX, impulseY);

        final float mass = object.getBody().getMass();
        applyImpulse(tmpVel.scl(mass));
    }

    @Override
    public void postUpdate() {
        if (currentSection != null) {
            updatePosBuffer();
            syncObjectToBodyPos();
            object.onObjectAndBodyPosSync();
            return;
        }

        super.postUpdate();
    }

    @Override
    public void syncObjectToBodyPos() {
        super.syncObjectToBodyPos();
        synObjectPositionToVehicle();
    }

    private void synObjectPositionToVehicle() {
        if (currentSection == null || !autoCorrect) return;

        final Body body = object.getBody();

        final float subVelX = currentSection.getVelX();
        final float subVelY = currentSection.getVelY();

        if (!initialized) {
            lastSubVelX = subVelX;
            lastSubVelY = subVelY;
            initialized = true;
            return;
        }

        final float deltaSubX = subVelX - lastSubVelX;
        final float deltaSubY = subVelY - lastSubVelY;

        // early exit
        if (Math.abs(deltaSubX) <= CORRECTION_THRESHOLD &&
            Math.abs(deltaSubY) <= CORRECTION_THRESHOLD) {

            lastSubVelX = subVelX;
            lastSubVelY = subVelY;
            return;
        }

        // --- VELOCIDADE ---
        final Vector2 vel = body.getLinearVelocity();

        body.setLinearVelocity(
            vel.x + deltaSubX,
            vel.y + deltaSubY
        );

        // --- POSIÇÃO (mantida, mas mais leve) ---
        final Vector2 pos = body.getPosition();

        body.setTransform(
            pos.x + deltaSubX * deltaTime,
            pos.y + deltaSubY * deltaTime,
            body.getAngle()
        );

        lastSubVelX = subVelX;
        lastSubVelY = subVelY;
    }

    @Override
    public void nullifyReferences() {
        super.nullifyReferences();
        this.currentSection = null;
        this.moveC = null;
    }

    public void setCurrentSection(VehicleSection section) {
        if (this.currentSection == section) return;

        this.currentSection = section;

        this.initialized = false;

        this.lastSubVelX = 0f;
        this.lastSubVelY = 0f;
    }

    public VehicleSection getCurrentSection() {
        return currentSection;
    }

    public boolean isInsideVehicle() {
        return currentSection != null;
    }
}
