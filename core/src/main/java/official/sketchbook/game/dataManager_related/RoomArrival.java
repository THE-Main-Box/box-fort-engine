package official.sketchbook.game.dataManager_related;

import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.RoomTraveler;
import official.sketchbook.engine.world_gen.blueprint.room.SpawnPoint;

import static official.sketchbook.PhysicsConfiguration.*;

/** Resolve a free body centre in room pixels without modifying the saved point. */
final class RoomArrival {
    private final GameObjectDataManager destination;
    private final float halfWidth, halfHeight;
    private boolean clear;

    private RoomArrival(RoomTraveler traveler, GameObjectDataManager destination) {
        this.destination = destination;
        var size = traveler.getTransform().dimensions;
        halfWidth = size.x / 2f;
        halfHeight = size.y / 2f;
    }

    static SpawnPoint resolve(RoomTraveler traveler, GameObjectDataManager destination,
                              SpawnPoint point, boolean matchHeight, int tileSize) {
        var check = new RoomArrival(traveler, destination);
        if (matchHeight && tileSize > 0) {
            float height = destination.getCurrentRoom().roomHeightPx;
            float y = toPixels(traveler.getBody().getPosition().y) * height
                / traveler.getOwnerRoom().roomHeightPx;
            for (int offset = 0; offset < height; offset += tileSize) {
                float candidate = y + offset;
                if (!check.free(point.x, candidate)) {
                    candidate = y - offset;
                    if (offset == 0 || !check.free(point.x, candidate)) continue;
                }
                var result = new SpawnPoint();
                result.x = point.x;
                result.y = candidate;
                result.z = point.z;
                return result;
            }
        }
        return check.free(point.x, point.y) ? point : null;
    }

    private boolean free(float x, float y) {
        var room = destination.getCurrentRoom();
        if (x < halfWidth || y < halfHeight || x + halfWidth > room.roomWidthPx
            || y + halfHeight > room.roomHeightPx) return false;
        clear = true;
        destination.getPhysicsWorld().QueryAABB(fixture -> {
            if (!fixture.isSensor() && fixture.getFilterData().maskBits != 0) clear = false;
            return clear;
        }, toMeters(x-halfWidth), toMeters(y-halfHeight), toMeters(x+halfWidth), toMeters(y+halfHeight));
        return clear;
    }
}
