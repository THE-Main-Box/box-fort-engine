package official.sketchbook.game;

import com.badlogic.gdx.math.Vector2;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.MovableObjectII;
import official.sketchbook.engine.components.movement.MovementComponent;
import com.badlogic.gdx.physics.box2d.*;
import official.sketchbook.engine.util.contact_listener.MultiContactListener;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.util.contact_listeners.MovableObjectContactListener;
import official.sketchbook.game.util.enumerators.ObjectType;
import official.sketchbook.engine.util.helper.body.FixtureData;
import official.sketchbook.game.components_related.interfaces.interaction.Climbable;
import official.sketchbook.game.components_related.interfaces.interaction.InteractionTriggerer;
import official.sketchbook.game.components_related.movement.ClimbMotion;
import official.sketchbook.engine.util.helper.body.BodyCreatorHelper;
import official.sketchbook.engine.util.pools.RayCastPool;
import official.sketchbook.game.components_related.physics.StepUpComponent;

final class StepUpCheck {
    static void run() {
        sideFriction(true, false);
        sideFriction(true, true);
        sideFriction(false, false);
        holdMovingLadder();
        assert climb(.08f,false,false,0,50);
        assert climb(.04f,false,false,90,35);
        assert !climb(.08f,false,false,0,35);
        assert !climb(.08f,true,false,0,50);
        assert !climb(.08f,false,true,0,50);
        assert !climb(.08f,false,false,0,0);
    }

    private static void sideFriction(boolean movable, boolean fixtureTag) {
        var world = new World(new Vector2(0,-10),true);
        try {
            var listeners = new MultiContactListener();
            listeners.observeSolver(new MovableObjectContactListener());
            var check = new MultiContactListener.SolverObserver() {
                int walls, floor;
                @Override public void beforeSolve(Contact contact) {
                    boolean side = Math.abs(contact.getWorldManifold().getNormal().x) > .99f;
                    if (side) walls++;
                    else floor++;
                    assert Math.abs(contact.getFriction() - (side && movable ? 0f : .4f)) < .0001f;
                }
                @Override public void afterSolve(Contact contact, ContactImpulse impulse) {
                    assert Math.abs(contact.getFriction() - .4f) < .0001f;
                }
            };
            listeners.observeSolver(check);
            world.setContactListener(listeners);
            var def = new BodyDef();
            def.type = BodyDef.BodyType.DynamicBody;
            var body = world.createBody(def);
            var shape = new PolygonShape();
            shape.setAsBox(.5f,.5f);
            var actor = body.createFixture(shape,1);
            shape.dispose();
            actor.setFriction(.8f);
            var owner = new MovableObjectII() {
                public Transform getTransform() { return null; }
                public MovementComponent getMoveC() { return null; }
            };
            var tag = new GameObjectTag(ObjectType.ENTITY,movable ? owner : new Object());
            if (fixtureTag) actor.setUserData(tag);
            else body.setUserData(tag);
            box(world,0,-.6f,3,.2f,0,false);
            box(world,fixtureTag ? -.6f : .6f,0,.2f,3,0,false);
            world.step(1f/60,8,3);
            assert check.walls > 0 && check.floor > 0;
            assert actor.getFriction() == .8f;
        } finally {
            world.dispose();
        }
    }

    private static void holdMovingLadder() {
        var world=new World(new Vector2(0,-15),true);
        try {
            var definition=new BodyDef();
            definition.type=BodyDef.BodyType.DynamicBody;
            definition.position.set(.04f,.4f);
            var body=world.createBody(definition);
            var origin=new Vector2();
            var ladder=new Climbable() {
                public void endpoints(Vector2 bottom,Vector2 top) {
                    bottom.set(origin);
                    top.set(origin).add(0,1);
                }
                public void velocityAt(Vector2 point,Vector2 velocity) { velocity.set(.5f,0); }
                public boolean canInteract() { return true; }
                public void executeInteraction(InteractionTriggerer actor) {}
                public FixtureData getTriggerFixData() { return null; }
                public Vector2 getCoordinatesInMeters() { return origin; }
            };
            var motion=new ClimbMotion();
            for (int frame=0;frame<120;frame++) {
                motion.move(body,ladder,0,1,1f/60);
                if (frame==30) body.applyLinearImpulse(0,-.4f,0,0,true);
                world.step(1f/60,8,3);
                origin.x+=.5f/60;
            }
            assert body.getPosition().epsilonEquals(origin.x,.4f,.001f);
            motion.release(body,ladder);
            assert body.getLinearVelocity().epsilonEquals(.5f,0,.001f);
            assert body.getGravityScale()==1 && body.getType()==BodyDef.BodyType.DynamicBody;
        } finally {
            world.dispose();
        }
    }

    private static void box(World world,float x,float y,float w,float h,float rotation,boolean sensor) {
        var definition=new BodyDef();
        definition.position.set(x,y).rotateDeg(rotation);
        definition.angle=rotation*com.badlogic.gdx.math.MathUtils.degreesToRadians;
        var shape=new PolygonShape();
        shape.setAsBox(w/2,h/2);
        world.createBody(definition).createFixture(shape,0).setSensor(sensor);
        shape.dispose();
    }

    private static boolean climb(float height,boolean ceiling,boolean sensor,float rotation,float percent) {
        var world=new World(new Vector2(0,-15).rotateDeg(rotation),true);
        try {
            box(world,0,-.1f,3,.2f,rotation,false);
            box(world,.35f,height/2,.5f,height,rotation,sensor);
            if (ceiling) box(world,0,.25f,2,.1f,rotation,false);
            var body=BodyCreatorHelper.createCapsuleBody(world,new Vector2(0,9).rotateDeg(rotation),
                rotation,16,16,BodyDef.BodyType.DynamicBody,1,2,0,(short)1,(short)-1);
            body.setFixedRotation(true);
            var step=new StepUpComponent(()->body);
            body.setUserData(new GameObjectTag(ObjectType.ENTITY,(StepUpComponent.User)()->step));
            var listeners=new MultiContactListener();
            listeners.observeSolver(new MovableObjectContactListener());
            var check=new MultiContactListener.SolverObserver() {
                int frictionless;
                @Override public void beforeSolve(Contact c) {
                    if (!c.isTouching()) return;
                    if (step.liftingAgainst(c.getFixtureA()) || step.liftingAgainst(c.getFixtureB())) {
                        assert c.getFriction()==0;
                        frictionless++;
                    } else assert c.getFriction()>0;
                }
                @Override public void afterSolve(Contact c,ContactImpulse impulse) {
                    float expected=(float)Math.sqrt(c.getFixtureA().getFriction()*c.getFixtureB().getFriction());
                    assert Math.abs(c.getFriction()-expected)<.0001f;
                }
            };
            listeners.observeSolver(check);
            world.setContactListener(listeners);
            var settings=new StepUpComponent.Settings();
            settings.maxHeightPercent=percent;
            step.configure(settings);
            var forward=new Vector2(1,0).rotateDeg(rotation);
            var up=new Vector2(0,1).rotateDeg(rotation);
            for(int i=0;i<20;i++) {
                float vy=body.getLinearVelocity().dot(up);
                body.setLinearVelocity(forward.cpy().mulAdd(up,vy));
                step.request(forward.x,forward.y);
                step.update(1f/60);
                world.step(1f/60,8,3);
                step.postUpdate();
                if(body.getPosition().dot(forward)>.15f && body.getPosition().dot(up)>.08f+height) {
                    assert check.frictionless>0;
                    return true;
                }
            }
            return false;
        } finally {
            RayCastPool.getInstance(world).dispose();
            world.dispose();
        }
    }
}
