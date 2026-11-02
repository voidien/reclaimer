package com.voidreclaimer.body;

import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * How far a point on a ship goes in a tick, over the last few ticks. A client moves a ship through poses it smooths out, so what one tick's
 * change says is noisy, and a body that kept that speed would drop off a hull it is pushing. This only steadies how a body flies against a
 * hull: what a hit costs is worked out on the server, from the ship's real speed. Each side keeps its own, on its own thread.
 */
final class ShipMotion {
    private static final int TICKS = 5;
    private static final ShipMotion CLIENT = new ShipMotion();
    private static final ShipMotion SERVER = new ShipMotion();

    private record Seen(long tick, Pose3d pose) {}

    private final Map<UUID, ArrayDeque<Seen>> ships = new HashMap<>();

    static ShipMotion of(Level level) {
        return level.isClientSide ? CLIENT : SERVER;
    }

    /** How far {@code point}, in the ship's own coordinates, goes in a tick, as of game tick {@code tick}. */
    Vec3 perTick(SubLevelAccess ship, long tick, Vec3 point) {
        ArrayDeque<Seen> seen = ships.computeIfAbsent(ship.getUniqueId(), id -> new ArrayDeque<>());
        if (seen.isEmpty() || seen.peekLast().tick() != tick) {
            seen.addLast(new Seen(tick, new Pose3d(ship.logicalPose())));
        }
        while (seen.peekFirst().tick() < tick - TICKS) {
            seen.removeFirst();
        }
        Seen oldest = seen.peekFirst();
        long ticks = tick - oldest.tick();
        Vec3 now = ship.logicalPose().transformPosition(point);
        // Nothing to go on yet: this ship has only just come near a body.
        Vec3 then = ticks > 0 ? oldest.pose().transformPosition(point) : ship.lastPose().transformPosition(point);
        return now.subtract(then).scale(1.0 / Math.max(1L, ticks));
    }
}
