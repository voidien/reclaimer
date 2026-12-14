package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The one rule for which ship a player is on right now, or seated at: flight's frame ({@code flight/ShipFrame}) asks it each tick, and the
 * Control Panel's grid starts from it. In this order:
 * <ol>
 * <li>a body held in a ship's frame is on that ship (Sable never tracks a held body, held bodies plan step 2.9); a body held in the world's
 * own frame ({@link Holds#WORLD}) is not on a ship by its hold, whatever deck it stands on;</li>
 * <li>a rider of a Helm's seat is on the Helm's ship: the seat floats in the world, not on the ship, so Sable does not count it;</li>
 * <li>otherwise the ship Sable counts the body as on ({@link #trackedBy}), but only within {@code flight.shipFrameRange} blocks of it.</li>
 * </ol>
 * It reads only what each side has, so the client and the server each work it out for themselves.
 */
public final class Aboard {
    private Aboard() {}

    /** The ship {@code player} is on or seated at, or null. */
    @Nullable
    public static SubLevel shipOf(Player player) {
        SubLevel firm = heldOrSeated(player);
        return firm != null ? firm : trackedNear(player);
    }

    /** The ship {@code player} is held in or seated at, or null: the part of {@link #shipOf} that never sticks after the body leaves. */
    @Nullable
    public static SubLevel heldOrSeated(Player player) {
        SubLevel holding = holding(player);
        if (holding != null) {
            return holding;
        }
        if (player.getVehicle() instanceof HelmSeat seat) {
            return Ships.shipAt(player.level(), seat.helmPos());
        }
        return null;
    }

    /**
     * The ship Sable counts {@code player} as on, within the frame's range, or null: the part of {@link #shipOf} that Sable's own count
     * decides, which goes on after the body leaves a deck.
     */
    @Nullable
    public static SubLevel trackedNear(Player player) {
        // The ship Sable counts the body as on is taken only within the frame's range. Sable went on counting a body as on a rock that had
        // brushed it, hundreds of blocks later, and the client then flew in that rock's frame: with the rock tumbling once a minute the
        // frame went 6 b/s sixty blocks away, so thrust one way crawled and the other way doubled (replay finding 69, 2026-11-26).
        SubLevel tracked = trackedBy.apply(player);
        return tracked != null && distance(tracked.boundingBox(), player.position()) > Config.SHIP_FRAME_RANGE.get() ? null : tracked;
    }

    /**
     * Whether {@link #shipOf} takes {@code player}'s ship from Sable's tracking alone: no hold in a ship's frame and no Helm seat. A carried
     * frame's coast lets only Sable's tracking wait ({@code ShipFrame.trackedInCoast}); a seat or a hold ends it at once.
     */
    public static boolean bySable(Player player) {
        return holding(player) == null && !(player.getVehicle() instanceof HelmSeat);
    }

    @Nullable
    private static SubLevel holding(Player player) {
        Hold hold = Holds.of(player);
        return hold == null || Holds.isWorld(hold.ship) ? null : Holds.ship(player.level(), hold.ship);
    }

    /**
     * The ship Sable counts {@code player} as on. A field so that a test can say what Sable would: its own tracking is not ours to set. The
     * black hole's catch-up has its own seam for the same call ({@code Jumps.trackedBy}).
     */
    public static volatile Function<Player, SubLevel> trackedBy = Sable.HELPER::getTrackingOrVehicleSubLevel;

    /** How far {@code point} is from {@code box}: 0 inside it. */
    public static double distance(BoundingBox3dc box, Vec3 point) {
        return distance(box.minX(), box.maxX(), point.x, box.minY(), box.maxY(), point.y, box.minZ(), box.maxZ(), point.z);
    }

    /** How far ({@code x}, {@code y}, {@code z}) is from the box between the mins and the maxes: 0 inside it. Pure. */
    public static double distance(double minX, double maxX, double x, double minY, double maxY, double y, double minZ, double maxZ, double z) {
        return Math.sqrt(square(outside(minX, maxX, x)) + square(outside(minY, maxY, y)) + square(outside(minZ, maxZ, z)));
    }

    private static double outside(double min, double max, double at) {
        return Math.max(0.0, Math.max(min - at, at - max));
    }

    private static double square(double value) {
        return value * value;
    }
}
