package official.sketchbook.engine.util.helper.object;


import official.sketchbook.game.util.enumerators.ObjectType;

public class GameObjectTag {
    public final ObjectType type;
    public final Object owner;

    public GameObjectTag(ObjectType type, Object owner) {
        this.type = type;
        this.owner = owner;
    }
}
