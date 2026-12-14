package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The body's dampener frame key (Ctrl+Z away from a Helm; Space Engineers' relative dampeners): aimed at a vessel within
 * {@code flight.dampenerPickRange} blocks, it makes that vessel the dampener's frame ({@link ShipFrame}); aimed at nothing, it gives
 * deep space's frame until the body next boards a vessel. The client finds the vessel it aims at and names it to the server
 * ({@code PickDampenerFramePayload}), which checks it by its own copy and answers with its verdict ({@code DampenerFrameVerdictPayload});
 * the client takes the frame only from that answer, so the two never fly different frames. Each player's frame is their own.
 */
public final class DampenerPick {
    private DampenerPick() {}

    /**
     * The vessel {@code player} aims at within the key's reach, the nearest along the look, or null: on either side. Loose rocks are no
     * vessels ({@link #pickable}). The server checks the vessel's reach from the body again ({@link #pick}).
     */
    @Nullable
    public static SubLevel aimed(Player player) {
        SubLevelContainer container = SubLevelContainer.getContainer(player.level());
        if (container == null) {
            return null;
        }
        double range = Config.DAMPENER_PICK_RANGE.get();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0f);
        SubLevel best = null;
        double nearest = Double.MAX_VALUE;
        for (SubLevel ship : container.getAllSubLevels()) {
            if (ship.isRemoved() || !pickable(ship.getName())) {
                continue;
            }
            BoundingBox3dc box = ship.boundingBox();
            double along = rayHit(eye, look, box.minX(), box.maxX(), box.minY(), box.maxY(), box.minZ(), box.maxZ());
            if (along >= 0.0 && along <= range && along < nearest) {
                nearest = along;
                best = ship;
            }
        }
        return best;
    }

    /**
     * The server's ruling on the key: picks {@code vessel} as {@code player}'s dampener frame, or deep space's for null; true if taken. A
     * vessel that is not there, is a loose rock, or is further than {@code flight.dampenerPickRange} from the body is refused and the frame
     * left as it was: the server never takes the client's word for it.
     */
    public static boolean pick(Player player, @Nullable UUID vessel) {
        if (vessel == null) {
            ShipFrame.pick(player, null);
            return true;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(player.level());
        SubLevel ship = container == null ? null : container.getSubLevel(vessel);
        boolean found = ship != null && !ship.isRemoved() && pickable(ship.getName());
        if (!allowed(found, found ? ShipFrame.distance(ship.boundingBox(), player.position()) : 0.0, Config.DAMPENER_PICK_RANGE.get())) {
            return false;
        }
        ShipFrame.pick(player, vessel);
        return true;
    }

    /** The client's side of a verdict the server sent: takes the frame the server took, which it checked already. */
    public static void taken(Player player, @Nullable UUID vessel) {
        ShipFrame.pick(player, vessel);
    }

    /**
     * Whether a sub-level by this name may be the frame: any but a loose rock, a towed one or a piece broken off one (their names are the
     * rock's own, {@code asteroid/RockJoints.isRock}). Pure.
     */
    public static boolean pickable(@Nullable String name) {
        return !com.voidreclaimer.asteroid.AsteroidTugBlockEntity.ROCK_NAME.equals(name) && !com.voidreclaimer.asteroid.Fracture.PIECE_NAME.equals(name);
    }

    /** Whether a vessel named by the key may be the frame: it is there ({@code found}) and {@code distance} from the body is within {@code range}. Pure. */
    static boolean allowed(boolean found, double distance, double range) {
        return found && distance <= range;
    }

    /**
     * How far along the ray from {@code from} in the direction {@code look} it first meets the box between the mins and maxes: 0 from
     * inside it, -1 for a miss or a box behind. In units of {@code look}'s length. Pure.
     */
    static double rayHit(Vec3 from, Vec3 look, double minX, double maxX, double minY, double maxY, double minZ, double maxZ) {
        double near = 0.0;
        double far = Double.MAX_VALUE;
        double[] start = {from.x, from.y, from.z};
        double[] way = {look.x, look.y, look.z};
        double[] mins = {minX, minY, minZ};
        double[] maxes = {maxX, maxY, maxZ};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(way[axis]) < 1.0e-12) {
                if (start[axis] < mins[axis] || start[axis] > maxes[axis]) {
                    return -1.0;
                }
                continue;
            }
            double a = (mins[axis] - start[axis]) / way[axis];
            double b = (maxes[axis] - start[axis]) / way[axis];
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
            if (near > far) {
                return -1.0;
            }
        }
        return near;
    }
}
