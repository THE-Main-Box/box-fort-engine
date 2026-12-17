package official.sketchbook.game.components_related.physics;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Fixture;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.components.ray_cast.RayCastData;
import official.sketchbook.engine.util.helper.body.BodyTagHelper;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;

import java.util.List;

import static official.sketchbook.DebugConfiguration.show_ray_cast;
import static official.sketchbook.PhysicsConfiguration.toMeters;
import static official.sketchbook.game.util.enumerators.CollisionLayers.VEHICLE;

/**
 * Detecta outro DockingPart por raycast, um raio por weld point.
 * <p>
 * Cada raio sai do weld point (já em metros, espaço do body) na direção
 * mundial da porta (getRotation()) e anda dockRadius metros. Não depende
 * de largura/altura/eixo: a direção vem sempre de getRotation(), então
 * funciona igual pra qualquer orientação da peça.
 * <p>
 * Roda no postUpdate, igual ao RayCastGroundDetectionComponent — depois
 * do step, com o body já na posição/ângulo final do frame.
 */
public class RayCastDockDetectionComponent implements Component {
    private static final float RAY_INSET_METERS = 0.005f;

    /// Liga logs de diagnóstico de cada raio disparado — desligar depois de validar o fluxo
    public static boolean DOCK_DEBUG_LOG = true;

    private DockingPart owner;
    private final RayCastPool pool;

    /// Alcance do raio, em PIXELS (mesma convenção do resto do jogo — ex:
    /// RayCastGroundDetectionComponent.rayLength). Convertido pra metros só
    /// na hora de montar o raio, em detectDock().
    public float dockRadius = 20f;

    private boolean disposed = false;

    /// Candidato encontrado neste frame (um por weld point, o primeiro hit válido conta)
    private DockingPart detected;

    /// Buffers reaproveitados a cada detectDock() — evita alocar Vector2 por raio/frame
    private final Vector2 localWeldBuffer = new Vector2();
    private final Vector2 rayStart = new Vector2();
    private final Vector2 rayEnd = new Vector2();

    public RayCastDockDetectionComponent(DockingPart owner, RayCastPool pool) {
        this.owner = owner;
        this.pool = pool;
    }

    @Override
    public void update(float delta) {

    }

    @Override
    public void postUpdate() {
        // Este componente NÃO é registrado sozinho no componentManager do node —
        // quem chama detectDock() é o VehicleDockComponent dono, explicitamente,
        // dentro do próprio executePostUpdate() dele. Isso evita depender da
        // ORDEM de registro de dois componentes distintos pra garantir que o
        // raycast já rodou neste frame antes de ser lido.
    }

    @Override
    public void initObject() {

    }

    /**
     * Roda o raycast e atualiza o candidato detectado. Chamado explicitamente pelo
     * VehicleDockComponent dono, no início do executePostUpdate() dele — não é
     * chamado automaticamente pelo ciclo de vida deste componente.
     */
    public void detectDock() {
        detected = null;

        List<Vector2> weldPoints = owner.getWeldPoints();

        Vector2 direction = owner.getRotation(); // já mundial/unitário, atualizado pelo body

        for (int i = 0; i < weldPoints.size(); i++) {

            localWeldBuffer.set(weldPoints.get(i)); // não muta o Vector2 armazenado no dock

            rayStart.set(owner.getOwner().getBody().getWorldPoint(localWeldBuffer));

            rayEnd.set(rayStart).mulAdd(direction, toMeters(dockRadius));
            // Com as faces encostadas, o Box2D pode ignorar um raio iniciado dentro da outra porta.
            rayStart.mulAdd(direction, -RAY_INSET_METERS);

            RayCastData result = pool.cast(
                rayStart.x, rayStart.y,
                rayEnd.x, rayEnd.y,
                false,
                VEHICLE.bit() // A porta interna de passageiros ocupa o mesmo espaço do dock.
            );

            boolean hit = result.hasHit();
            DockingPart candidate = hit ? extractDockingPart(result.fixture) : null;

            if (!show_ray_cast)
                pool.free(result);

            if (candidate != null && candidate != owner) {
                detected = candidate;
                return; // primeiro weld point com hit válido já basta
            }
        }
    }

    private DockingPart extractDockingPart(Fixture fixture) {
        GameObjectTag tag = BodyTagHelper.getFromFixtureTag(fixture);
        if (tag == null) return null;

        return tag.owner instanceof DockingPart ? (DockingPart) tag.owner : null;
    }

    public DockingPart getDetected() {
        return detected;
    }

    public boolean hasDetected() {
        return detected != null;
    }

    @Override
    public void executeDispose() {

    }

    @Override
    public void nullifyReferences() {
        owner = null;
        detected = null;
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }
}
