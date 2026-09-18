package official.sketchbook.game.components_related.vehicle.docking;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.Joint;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.physics.box2d.joints.WeldJointDef;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.game.components_related.interfaces.dock.Dockable;
import official.sketchbook.game.components_related.interfaces.dock.DockingPart;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class DockManagerComponent implements Component {

    private boolean disposed = false;

    // pontos que j? est?o comprometidos numa tentativa de dock (evita disputa dupla)
    private final HashSet<DockingPart> reservedPoints = new HashSet<>();

    // joints ativas geradas por este manager ? guardadas pra permitir undock e pra dispose limpo
    private final List<ActiveDock> activeDocks = new ArrayList<>();

    public boolean tryDock(DockingPart local, DockingPart remote) {

        if (reservedPoints.contains(local) || reservedPoints.contains(remote)) {
            return false; // um dos dois j? est? em outra tentativa/dock ? este pedido perde a prioridade
        }

        if (!local.isCompatibleWith(remote)) {
            return false;
        }

        reservedPoints.add(local);
        reservedPoints.add(remote);

        dock(local, remote);
        return true;
    }

    protected void dock(DockingPart local, DockingPart remote) {

        Dockable localOwner = local.getOwner();
        Dockable remoteOwner = remote.getOwner();

        Body bodyA = localOwner.getBody();
        Body bodyB = remoteOwner.getBody();

        World world = bodyA.getWorld();

        List<Vector2> localWeldPoints = local.getWeldPoints();
        List<Vector2> remoteWeldPoints = remote.getWeldPoints();

        int weldCount = Math.min(localWeldPoints.size(), remoteWeldPoints.size());

        List<Joint> createdJoints = new ArrayList<>(weldCount);

        for (int i = 0; i < weldCount; i++) {

            WeldJointDef jointDef = new WeldJointDef();

            jointDef.bodyA = bodyA;
            jointDef.bodyB = bodyB;

            jointDef.localAnchorA.set(localWeldPoints.get(i));
            jointDef.localAnchorB.set(remoteWeldPoints.get(i));

            jointDef.referenceAngle = bodyB.getAngle() - bodyA.getAngle();

            jointDef.collideConnected = false;

            Joint joint = world.createJoint(jointDef);
            createdJoints.add(joint);
        }

        ActiveDock activeDock = new ActiveDock(local, remote, createdJoints);
        activeDocks.add(activeDock);

        // o outro lado tamb?m precisa saber que est? dockado, pra poder
        // desfazer a partir de qualquer um dos dois managers
        remoteOwner.getDockingManagerC().registerRemoteDock(remote, local, createdJoints);
    }

    /**
     * Chamado pelo OUTRO manager quando ELE criou o dock ? registra a
     * mesma conex?o deste lado, sem recriar as joints (elas j? existem,
     * s?o compartilhadas pelas duas bodies fisicamente).
     */
    void registerRemoteDock(DockingPart local, DockingPart remote, List<Joint> sharedJoints) {
        reservedPoints.add(local);
        reservedPoints.add(remote);
        activeDocks.add(new ActiveDock(local, remote, sharedJoints));
    }

    public void unDock(DockingPart local, DockingPart remote) {

        ActiveDock found = null;

        for (int i = 0; i < activeDocks.size(); i++) {
            ActiveDock candidate = activeDocks.get(i);
            if (candidate.local() == local && candidate.remote() == remote) {
                found = candidate;
                break;
            }
        }

        if (found == null) return;

        executeUndock(found);
    }

    protected void executeUndock(ActiveDock activeDock) {

        List<Joint> joints = activeDock.joints();

        for (int i = 0; i < joints.size(); i++) {
            Joint joint = joints.get(i);
            joint.getBodyA().getWorld().destroyJoint(joint);
        }

        activeDocks.remove(activeDock);

        reservedPoints.remove(activeDock.local());
        reservedPoints.remove(activeDock.remote());

        // avisa o lado remoto pra tamb?m limpar sua pr?pria entrada,
        // sem tentar destruir as joints de novo (j? destru?das acima)
        Dockable remoteOwner = activeDock.remote().getOwner();
        remoteOwner.getDockingManagerC().removeLocalEntryOnly(activeDock.remote(), activeDock.local());
    }

    void removeLocalEntryOnly(DockingPart local, DockingPart remote) {
        for (int i = activeDocks.size() - 1; i >= 0; i--) {
            ActiveDock candidate = activeDocks.get(i);
            if (candidate.local() == local && candidate.remote() == remote) {
                activeDocks.remove(i);
                break;
            }
        }

        reservedPoints.remove(local);
        reservedPoints.remove(remote);
    }

    @Override
    public void update(float delta) {

    }

    @Override
    public void postUpdate() {

    }

    @Override
    public void initObject() {

    }

    @Override
    public void nullifyReferences() {
        // limpa refer?ncias pra n?o segurar Body/World/DockingPart vivos
        // al?m do necess?rio ap?s dispose
        activeDocks.clear();
        reservedPoints.clear();
    }

    @Override
    public void executeDispose() {
        // desfaz TODAS as joints que este manager criou/participou,
        // pra n?o deixar Joint ?rf? no World quando o node ? destru?do
        for (int i = activeDocks.size() - 1; i >= 0; i--) {
            executeUndock(activeDocks.get(i));
        }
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
