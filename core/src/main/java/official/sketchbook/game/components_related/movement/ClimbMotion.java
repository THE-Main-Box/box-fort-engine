package official.sketchbook.game.components_related.movement;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import official.sketchbook.game.components_related.interfaces.interaction.Climbable;

/** Segue o eixo do suporte por velocidade, deixando o Box2D resolver obstáculos. */
public final class ClimbMotion {
    private final Vector2 start = new Vector2(), axis = new Vector2(), velocity = new Vector2();

    private float heldDistance = Float.NaN;

    public void reset() { heldDistance = Float.NaN; }

    public boolean withinReach(Body body, Climbable support, float reach) {
        support.endpoints(start,axis);
        return com.badlogic.gdx.math.Intersector.distanceSegmentPoint(start,axis,body.getPosition()) <= reach;
    }

    /** Ao soltar, conserva o movimento do suporte sem somar a velocidade de escalada ao salto. */
    public void release(Body body, Climbable support) {
        support.velocityAt(body.getPosition(),velocity);
        body.setLinearVelocity(velocity);
    }

    /** Retorna true ao alcançar a extremidade na direção solicitada. */
    public boolean move(Body body, Climbable support, int direction, float speed, float delta) {
        if (delta <= 0) return false;
        support.endpoints(start,axis);
        float length = axis.sub(start).len();
        if (length == 0) return false;
        axis.scl(1/length);
        var position = body.getPosition();
        float along = (position.x-start.x)*axis.x + (position.y-start.y)*axis.y;
        // A correção lateral não pode consumir o avanço quando uma parede impede a centralização.
        if (axis.y < -MathUtils.FLOAT_ROUNDING_ERROR) direction = -direction;
        float step = speed*delta;
        float remaining = direction > 0 ? length-along : along;
        // Hold a distance along the moving ladder, not a world coordinate. Do not accumulate
        // travel while a solid obstacle prevents climbing.
        float travel;
        if (direction == 0) {
            if (Float.isNaN(heldDistance)) heldDistance = MathUtils.clamp(along,0,length);
            travel = MathUtils.clamp(heldDistance-along,-step,step);
        } else {
            reset();
            travel = direction*MathUtils.clamp(remaining,0,step);
        }
        start.mulAdd(axis,along).sub(position).limit(step*.25f);
        start.mulAdd(axis,travel).scl(1/delta).limit(speed);
        support.velocityAt(position,velocity);
        // Compensa a gravidade apenas neste passo, sem alterar o estado da física do ator.
        velocity.add(start).mulAdd(body.getWorld().getGravity(),-delta*body.getGravityScale());
        body.setLinearVelocity(velocity);
        return direction != 0 && remaining <= step;
    }
}
