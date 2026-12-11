package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.joml.Vector3d;

/**
 * A scripted burn into a circular orbit (the owner's ask of 2026-12-10, {@code scene orbit launch}): a step of the ship layer, after the
 * pulls, that pushes an armed ship toward the circle's speed where it is now, prograde (the way it already goes round, or anticlockwise
 * seen from above, as the orbit scenes' decks go, from rest), no harder than {@link #CAP} blocks a second squared, a Drone's thrust (the owner's answer). It goes through the
 * same speed change as a black hole's pull, with no fuel and no thruster blocks. It is thrust, so the ship's blocks feel it (unlike a
 * field's pull, {@code ship/motion/ShipG}). Once the change it wants is under {@link #CUT_OFF} it stops for good; it also gives up after
 * {@link #MOST_SECONDS} seconds of burning. Kept only while the server runs.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class OrbitBurn {
    /** The burn's most push, blocks a second squared: a Drone's ({@link OrbitMath#ESCAPE_THRUST}). */
    public static final double CAP = OrbitMath.ESCAPE_THRUST;
    /** The change in speed, blocks a second, under which the burn is done: in orbit, near enough. */
    public static final double CUT_OFF = 0.05;
    /** The most seconds a burn may run before it gives up: one that cannot reach its circle (inside where gravity beats the cap). */
    public static final double MOST_SECONDS = 30;

    /** An armed burn: toward the circle round {@code centre} pulled with {@code gm}, at most {@code cap}, burning {@code seconds} so far. */
    public record Burn(Vec3 centre, double gm, double cap, double seconds) {}

    /** How a burn ended: after {@code seconds} of burning, in orbit ({@code reached}) or given up. */
    public record Ended(double seconds, boolean reached) {}

    private static final Map<UUID, Burn> BURNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Ended> ENDED = new ConcurrentHashMap<>();

    private OrbitBurn() {}

    /** Arms a burn for {@code ship}, toward the circle round {@code centre} pulled with {@code gm}, at most {@code cap}. */
    public static void arm(ServerSubLevel ship, Vec3 centre, double gm, double cap) {
        ENDED.remove(ship.getUniqueId());
        BURNS.put(ship.getUniqueId(), new Burn(centre, gm, cap, 0));
    }

    /** Whether {@code ship} has a burn armed or running. */
    public static boolean burning(UUID ship) {
        return BURNS.containsKey(ship);
    }

    /** How {@code ship}'s last burn ended, or null while it burns or if it had none. */
    @Nullable
    public static Ended ended(UUID ship) {
        return ENDED.get(ship);
    }

    /** Forgets {@code ship}'s burn, armed or ended: its scene took it away. */
    public static void forget(UUID ship) {
        BURNS.remove(ship);
        ENDED.remove(ship);
    }

    /**
     * The speed across the line to the centre, blocks a second, from which the burn keeps the way a ship already goes round ({@code debug
     * burn}): slower than this, it goes anticlockwise seen from above, as the scenes' decks do.
     */
    public static final double ALONG_MIN = 0.1;

    /**
     * The change in speed the burn wants at {@code at} going {@code velocity}: to the circle's speed round {@code centre} pulled with
     * {@code gm} there, along the way the ship already goes round (its speed across the line to the centre, so a ship going clockwise or
     * above the hole's plane keeps its own circle) once that is at least {@link #ALONG_MIN}, else anticlockwise seen from above (none for a
     * point straight over or under the centre).
     */
    public static Vec3 wanted(Vec3 centre, double gm, Vec3 at, Vec3 velocity) {
        Vec3 out = at.subtract(centre);
        double r = out.length();
        if (r < 1e-9) {
            return Vec3.ZERO;
        }
        Vec3 across = velocity.subtract(out.scale(velocity.dot(out) / (r * r)));
        Vec3 along = across.length() >= ALONG_MIN ? across : new Vec3(-out.z, 0, out.x);
        if (along.lengthSqr() < 1e-9) {
            return Vec3.ZERO;
        }
        return along.normalize().scale(OrbitMath.circularSpeed(gm, r)).subtract(velocity);
    }

    /** {@code want} cut to at most {@code cap} for {@code seconds}: the burn's change over one step. */
    public static Vec3 capped(Vec3 want, double cap, double seconds) {
        double most = cap * seconds;
        double length = want.length();
        return length <= most ? want : want.scale(most / length);
    }

    /**
     * A step of the ship layer, after the pulls: an armed ship's burn over the step's {@code seconds}, ended for good once the change it
     * wants is under {@link #CUT_OFF} or it has burned {@link #MOST_SECONDS}. Returns the change in speed, blocks a second.
     */
    public static Vec3 burn(ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        UUID id = ship.getUniqueId();
        Burn burn = BURNS.get(id);
        if (burn == null) {
            return Vec3.ZERO;
        }
        Vector3d at = ship.logicalPose().position();
        Vector3d v = handle.getLinearVelocity(new Vector3d());
        Vec3 want = wanted(burn.centre(), burn.gm(), new Vec3(at.x, at.y, at.z), new Vec3(v.x, v.y, v.z));
        boolean reached = want.length() < CUT_OFF;
        if (reached || burn.seconds() >= MOST_SECONDS) {
            BURNS.remove(id);
            ENDED.put(id, new Ended(burn.seconds(), reached));
            return Vec3.ZERO;
        }
        Vec3 change = capped(want, burn.cap(), seconds);
        handle.addLinearAndAngularVelocity(new Vector3d(change.x, change.y, change.z), new Vector3d());
        BURNS.put(id, new Burn(burn.centre(), burn.gm(), burn.cap(), burn.seconds() + seconds));
        return change;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BURNS.clear();
        ENDED.clear();
    }
}
