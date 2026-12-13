package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Aboard;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The ship a body flies relative to, so that a pilot can leave a moving ship, fly round the outside of it and get back aboard. It is the ship
 * the body was last on, in a seat or on a deck, for as long as the body stays within {@code flight.shipFrameRange} blocks of it. A ship merely
 * passing never counts: it could be going far faster than the body, and matching it would be a jolt the player did not ask for.
 * <p>{@link ThrusterFlight#step} flies in this ship's frame, so the dampener stops the body at the ship's speed and top speed is measured from
 * the ship. Out of range the frame goes and the body keeps its speed as plain momentum, for the dampener to stop in the usual way. Each side
 * works this out for itself every tick, the client from {@link ShipMotion} since its own idea of a ship's speed is noisy.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipFrame {
    @Nullable
    private UUID ship;
    private Vec3 speed = Vec3.ZERO;
    /**
     * The vessel an orbit catch-up carried this body with, back from a logout, whose frame it keeps until it first steers: null for none.
     * At the first steer it stays the ship last on ({@link #ship}), for the range rule to end, as for any ship left (n1212c-q-carried-deck-after-steer).
     */
    @Nullable
    private UUID carried;
    /** How the last carried frame ended, for {@code debug flight} and the photo facts: empty while none has. */
    private String carriedEnd = "";
    /**
     * While a carried frame settles, its speed, blocks a tick: the hull's at the carry, falling as the hull does, by the pull at its middle
     * ({@link #coastMiddle}; {@link #SETTLE_TICKS}).
     */
    private Vec3 coast = Vec3.ZERO;
    /**
     * While a carried frame coasts, where the hull's middle is, worked out from where it was at the carry and the coast's speed: the hull
     * falls by the pull there, not by the pull where the body is (on the innermost deck round a black hole the difference set a guest seated
     * two blocks off the middle 3 to 7 blocks off the deck in the coast's three seconds: rejoin-coast-jump). Null for a carry that named no
     * middle: the body's own place stands for it, as before.
     */
    @Nullable
    private Vec3 coastMiddle;
    /**
     * The pull the coasting frame fell by this tick, blocks a tick, for {@link ThrusterFlight#shipPull}, which would otherwise read it at the
     * middle of this side's copy of the vessel: on a client, a copy still gliding from the carry, tens of blocks from the hull, whose pull
     * there flung the guest off the deck at up to 10 b/s (rejoin-coast-jump). Null while the frame does not coast.
     */
    @Nullable
    private Vec3 coastFall;
    /**
     * Ticks the carried frame still coasts, counted down once a {@link #tick}: not read off the game clock, which a client's time packet
     * sets outright every 20 server ticks, so a client a few ticks ahead of a slow host would see its clock go back past the carry.
     */
    private int coastLeft;
    /** The vessel the coast is for: a steer in the coast keeps it coasting while that vessel is still the frame (see {@link #coasts}). */
    @Nullable
    private UUID coasting;

    /**
     * For this many ticks after a carry, a carried frame coasts rather than read the vessel's poses: a client's copy of a vessel moved in
     * one step glides to its new place for about two seconds after, read in the LAN look as frame speeds of 510 b/s and then 85 down to
     * 27 b/s, which flung the guest off the deck (rejoin-dampener-frame); the server's history of the move reads wrong for its 20-tick window.
     */
    public static final int SETTLE_TICKS = 60;

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onPlayerTickTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.SHIP_FRAME_ON_CLIENT, framed);
    }

    private static void onPlayerTickTimed(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide || player.isLocalPlayer()) {
            tick(player);
        }
    }

    /** Works out this tick's ship and speed. Public for tests, whose players do not tick by themselves. */
    public static void tick(Player player) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        Level level = player.level();
        SubLevel aboard = aboard(player);
        boolean steering = player.getData(ModAttachments.FLIGHT_INPUT).isThrusting();
        UUID aboardId = aboard == null ? null : aboard.getUniqueId();
        frame.coastFall = null;
        // Sable tracking the body to the vessel it coasts for, inside the coast, counts for nothing until the coast is over: the frame would
        // read that vessel's poses (a client's copy still gliding from the carry) or the server's history across the jump (carried-frame-tracked-early).
        // A Helm seat or a hold aboard still counts at once, as before.
        boolean tracked = aboard != null && !trackedInCoast(frame.coastLeft, frame.coasting, aboardId, Aboard.bySable(player));
        frame.ship = held(aboardId, frame.ship, frame.carried);
        if (frame.carried != null && carriedAfter(tracked, frame.carried, steering) == null) {
            frame.endCarried(level, tracked ? "Sable tracks the body to a ship"
                    : "the first steer; the vessel stays the ship last on, until the range rule ends it");
        }
        frame.coastLeft = coastAfterAboard(frame.coastLeft, tracked);
        SubLevel ship = aboard != null ? aboard : frame.held(level);
        if (!tracked && coasts(frame.coastLeft, frame.coasting, frame.ship)) {
            // The hull's speed at the carry, falling as the body would: a body coasting with the hull under the same pull keeps with it.
            // A steer in the coast keeps it: the client's copy of the vessel still glides from the carry, and its poses read hundreds of b/s.
            // The pull is taken at the hull's middle as it coasts, which the hull falls by (rejoin-coast-jump).
            Vec3 fall = frame.coastLeft < SETTLE_TICKS ? frame.coastPull(player) : Vec3.ZERO;
            frame.coast = frame.coast.add(fall);
            if (frame.coastMiddle != null) {
                frame.coastMiddle = frame.coastMiddle.add(frame.coast);
            }
            frame.coastFall = fall;
            frame.coastLeft = nextCoast(frame.coastLeft);
            frame.speed = frame.coast;
            return;
        }
        if (ship != null && aboard == null && distance(ship.boundingBox(), player.position()) > Config.SHIP_FRAME_RANGE.get()) {
            if (frame.carried != null) {
                frame.endCarried(level, String.format(java.util.Locale.ROOT, "out of range, %.1f blocks off", distance(ship.boundingBox(), player.position())));
            }
            ship = null;
        }
        if (ship == null && frame.carried != null) {
            // A carried vessel not loaded on this side yet (a client just through its login): kept, to be taken up once it is there.
            frame.ship = frame.carried;
            frame.speed = Vec3.ZERO;
            return;
        }
        frame.ship = ship == null ? null : ship.getUniqueId();
        frame.speed = ship == null ? Vec3.ZERO : ShipMotion.speedAt(level, ship, player.position());
    }

    /**
     * A dimension change ends a carried frame: the vessel stays in the world left, and the client starts there with no attachments, so
     * a server still coasting at the hull's speed would judge the speed check and a pull back by a frame the client does not have.
     */
    public static void changedDimension(Player player) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        // A coast outlives the carry after a steer, so it ends here too.
        if (frame.carried != null || settling(frame.coastLeft)) {
            if (frame.carried != null) {
                frame.endCarried(player.level(), "a dimension change");
            }
            frame.coastLeft = 0;
            frame.coastFall = null;
            frame.ship = null;
            frame.speed = Vec3.ZERO;
        }
    }

    /** Whether the frame coasts this tick: its coast has {@code left} ticks to go and the frame is still the vessel it is for: pure. */
    static boolean coasts(int left, @Nullable UUID coasting, @Nullable UUID frame) {
        return settling(left) && coasting != null && coasting.equals(frame);
    }

    /**
     * Whether Sable tracking the body to {@code aboard} leaves the coast going: it does while the coast has {@code left} ticks to go,
     * {@code aboard} is the vessel it is for and Sable's tracking alone counts the body on it ({@code bySable}; a Helm seat or a hold aboard
     * ends the coast as before), since Sable may take up a guest the catch-up just set on the deck within the coast, whose
     * vessel's speed then reads wrong on both sides. Tracking to another ship, or after the coast, ends it as before: pure.
     */
    static boolean trackedInCoast(int left, @Nullable UUID coasting, @Nullable UUID aboard, boolean bySable) {
        return aboard != null && bySable && coasts(left, coasting, aboard);
    }

    /**
     * A coast's ticks to go once the body is counted aboard a ship ({@code tracked}, after {@link #trackedInCoast}): none, carried or not,
     * since a coast outlives the carry after a steer and must not start again from a stale speed when the body comes back to its vessel: pure.
     */
    static int coastAfterAboard(int left, boolean tracked) {
        return tracked ? 0 : left;
    }

    /** Whether a carried frame with {@code left} ticks of its coast to go still coasts ({@link #SETTLE_TICKS}): pure. */
    static boolean settling(int left) {
        return left > 0;
    }

    /** A coast's ticks to go after one more {@link #tick}: pure. */
    static int nextCoast(int left) {
        return Math.max(0, left - 1);
    }

    private void endCarried(Level level, String why) {
        carriedEnd = "; the carried frame went at game tick " + level.getGameTime() + ": " + why;
        carried = null;
    }

    /**
     * The ship the frame holds this tick, before the range check: pure. The ship Sable counts the body on ({@code aboard}) if any; else
     * the vessel an orbit catch-up carried it with ({@code carried}: the owner's answer n1212b-q-rejoin-dampener-frame, 2026-12-12, Sable
     * does not track a guest back from a logout to the vessel again), which a steer turns into the ship last on, so that a guest steering
     * back aboard keeps it until the range rule ends it (n1212c-q-carried-deck-after-steer); else the ship it was last on ({@code last}).
     */
    @Nullable
    static UUID held(@Nullable UUID aboard, @Nullable UUID last, @Nullable UUID carried) {
        if (aboard != null) {
            return aboard;
        }
        return carried != null ? carried : last;
    }

    /**
     * The carried vessel kept after this tick: pure. Let go at the first steer (the vessel staying the ship last on, {@link #held}), or once
     * Sable counts the body on a ship itself ({@code aboard}; the caller passes false while that ship is the vessel the coast is for,
     * {@link #trackedInCoast}).
     */
    @Nullable
    static UUID carriedAfter(boolean aboard, @Nullable UUID carried, boolean steering) {
        return aboard || steering ? null : carried;
    }

    /**
     * An orbit catch-up carried {@code player} with {@code vessel}, back from a logout (an armed guest): its frame is theirs until they
     * first steer ({@link #held}). Called on the server as the guest is carried, and on their client as the kick comes ({@code AddSpeedPayload}),
     * with the hull's speed, blocks a tick (on the client, the body's own once the kick is added), for the frame to coast on at first.
     */
    public static void carried(Player player, UUID vessel, Vec3 hullPerTick) {
        carried(player, vessel, hullPerTick, null);
    }

    /**
     * As {@link #carried(Player, UUID, Vec3)}, with where the hull's middle was at the carry ({@code middle}, null for not known), so the
     * coast falls by the pull there, as the hull does, rather than by the pull where the body is (rejoin-coast-jump).
     */
    public static void carried(Player player, UUID vessel, Vec3 hullPerTick, @Nullable Vec3 middle) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        frame.coastMiddle = middle;
        frame.carried = vessel;
        frame.ship = vessel;
        frame.carriedEnd = "";
        frame.coastLeft = SETTLE_TICKS;
        frame.coasting = vessel;
        frame.coast = hullPerTick;
        frame.speed = hullPerTick;
    }

    /**
     * The pull the carried frame of {@code player} fell by this tick while it coasts, blocks a tick, or null when it does not coast: what
     * {@link ThrusterFlight#shipPull} gives then, as this side's copy of the vessel is not read in the coast (rejoin-coast-jump).
     */
    @Nullable
    public static Vec3 coastFall(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).coastFall;
    }

    /**
     * The pull the coast falls by this tick: the black hole's at the hull's middle as it coasts, or where the body is for a carry that named
     * no middle; none where the body feels no pull of its own (out of deep space, carried by another mod), as {@link ThrusterFlight#shipPull}.
     */
    private Vec3 coastPull(Player player) {
        if (coastMiddle == null) {
            return com.voidreclaimer.blackhole.BlackHoleGravity.perTick(player);
        }
        return com.voidreclaimer.api.CarriedEntities.isCarried(player) ? Vec3.ZERO
                : com.voidreclaimer.blackhole.BlackHoleGravity.perTickAt(player.level(), coastMiddle);
    }

    /** The vessel {@code player} was carried with and keeps the frame of until they first steer, or null: for tests and {@code debug flight}. */
    @Nullable
    public static UUID carried(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).carried;
    }

    /** How fast the ship is going where the body is, in blocks a tick: nothing without a ship. */
    public static Vec3 speed(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).speed;
    }

    /** The ship the body flies relative to, or null. */
    @Nullable
    public static SubLevel ship(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).held(player.level());
    }

    /**
     * The frame as this side has it, for {@code debug flight} (the server's) and the photo facts' {@code Client:} lines (the client's,
     * which is the one a body flies by): the ship, how far off it is, how fast it goes where the body is, and the ship Sable itself
     * counts the body as on, which the rule for being aboard ({@link Aboard#shipOf}) took at any distance until 2026-11-26. Replay finding 69 (2026-11-26): for 20 minutes thrust one
     * way crawled and the other way doubled, as a frame going 6 b/s would make it, and nothing printed the frame.
     */
    public static String readout(Player player) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        SubLevel ship = frame.held(player.level());
        SubLevel tracked = Aboard.trackedBy.apply(player);
        return describe(ship == null ? null : String.valueOf(ship.getName()), ship == null ? 0.0 : distance(ship.boundingBox(), player.position()),
                frame.speed.length() * com.voidreclaimer.api.body.FlightStats.TICKS_PER_SECOND, tracked == null ? null : String.valueOf(tracked.getName()))
                + (frame.carried == null ? frame.carriedEnd : "; kept from a catch-up's carry until the first steer, then while in range");
    }

    /** The wording of {@link #readout}: pure. */
    static String describe(@Nullable String ship, double distance, double perSecond, @Nullable String tracked) {
        String frame = ship == null ? "no ship's frame"
                : String.format(java.util.Locale.ROOT, "the frame of %s, %.1f blocks away, going %.1f b/s where the body is", ship, distance, perSecond);
        return frame + "; Sable counts the body as on " + (tracked == null ? "no ship" : tracked);
    }

    @Nullable
    private SubLevel held(Level level) {
        SubLevelContainer container = ship == null ? null : SubLevelContainer.getContainer(level);
        SubLevel found = container == null ? null : container.getSubLevel(ship);
        return found == null || found.isRemoved() ? null : found;
    }

    /** The ship the body is on right now: the shared rule, {@link Aboard#shipOf}. */
    @Nullable
    private static SubLevel aboard(Player player) {
        return Aboard.shipOf(player);
    }

    /** How far {@code point} is from {@code box}: 0 inside it ({@link Aboard#distance}). */
    static double distance(BoundingBox3dc box, Vec3 point) {
        return Aboard.distance(box, point);
    }

    static double distance(double minX, double maxX, double x, double minY, double maxY, double y, double minZ, double maxZ, double z) {
        return Aboard.distance(minX, maxX, x, minY, maxY, y, minZ, maxZ, z);
    }
}
