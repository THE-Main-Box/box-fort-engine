package official.sketchbook.game.screen_related.objectManagementSystem;

import official.sketchbook.game.dataManager_related.RoomSession;
import official.sketchbook.engine.screen_related.BaseScreen;
import official.sketchbook.engine.screen_related.SingleThreadUpdateSystem;

public class GameUpdateSystem extends SingleThreadUpdateSystem {

    protected final RoomSession rooms;

    public GameUpdateSystem(RoomSession rooms, BaseScreen screen) {
        super(screen);
        this.rooms = rooms;

    }

    @Override
    protected void executeUpdate(float delta) {
        super.executeUpdate(delta);

        rooms.update(delta);
        if (screen instanceof official.sketchbook.game.screen_related.screens.PlayScreen play) play.syncActiveRoom();
    }

    @Override
    protected void executeDispose() {
        rooms.dispose();
    }
}
