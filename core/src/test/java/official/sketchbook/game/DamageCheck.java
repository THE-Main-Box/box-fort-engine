package official.sketchbook.game;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import official.sketchbook.engine.util.contact_listener.MultiContactListener;
import official.sketchbook.engine.util.helper.object.GameObjectTag;
import official.sketchbook.game.damage.*;
import official.sketchbook.game.gameObject_related.vehicle.SubmarinePart;
import official.sketchbook.game.util.enumerators.ObjectType;

import java.util.ArrayList;

final class DamageCheck {
    static void run() {
        var buffer=new DamageBuffer();
        var received=new ArrayList<Damage.Hit>();
        var dealt=new ArrayList<Damage.Hit>();
        var part=new SubmarinePart(1,"test") {
            @Override public void onDamageReceive(Damage.Hit hit) { received.add(hit); }
        };
        var other=new SubmarinePart(2,"other");
        buffer.add(new ContinuousDamage(new Damage.Config(10),dealt::add,part,.75f));
        buffer.add(new AreaDamage(new Damage.Config(5),dealt::add,(radius,visit)->{
            visit.accept(part);
            visit.accept(part);
            if (radius>=2) visit.accept(other);
        },2,2));
        buffer.update(.5f);
        assert part.life().value()==90 && other.life().value()==100;
        buffer.update(.5f);
        buffer.update(1);
        assert part.life().value()==87.5f && other.life().value()==95;
        assert received.size()==3 && dealt.size()==4;
        buffer.add(new Damage.Instant(new Damage.Config(500),dealt::add,part));
        buffer.update(1);
        assert part.life().value()==0 && dealt.get(4).applied()==87.5f;
        assert received.get(3)==dealt.get(4);
        impacts(false);
        impacts(true);
    }

    private static void impacts(boolean reverse) {
        var world=new World(new Vector2(),true);
        var shape=new CircleShape();
        try {
            var buffer=new DamageBuffer();
            var collisions=new CollisionDamage(buffer,new CollisionDamage.Settings(2,3));
            var listeners=new MultiContactListener();
            listeners.observeSolver(collisions);
            world.setContactListener(listeners);
            var wall=world.createBody(new BodyDef());
            var targets=new SubmarinePart[3];
            shape.setRadius(.5f);
            for (int i=0;i<3;i++) {
                int k=reverse?2-i:i;
                targets[k]=new SubmarinePart(k,"test");
                shape.setPosition(new Vector2(0,k*3));
                var f=wall.createFixture(shape,0);
                f.setUserData(new GameObjectTag(ObjectType.VEHICLE,targets[k]));
                f.setSensor(k==2);
                var moving=new BodyDef();
                moving.type=BodyDef.BodyType.DynamicBody;
                moving.position.set(-.99f,k*3);
                moving.linearVelocity.set(k==0?3:10,0);
                shape.setPosition(Vector2.Zero);
                world.createBody(moving).createFixture(shape,1);
            }
            world.step(1f/60,8,3);
            collisions.finishStep();
            assert targets[1].life().value()==100;
            buffer.update(1f/60);
            assert targets[0].life().value()==97 : targets[0].life().value();
            assert targets[1].life().value()==76 : targets[1].life().value();
            assert targets[2].life().value()==100;
            world.step(1f/60,8,3);
            collisions.finishStep();
            buffer.update(1f/60);
            assert targets[1].life().value()==76;
        } finally {
            shape.dispose();
            world.dispose();
        }
    }
}
