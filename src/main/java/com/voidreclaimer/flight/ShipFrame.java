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
    /** How far the jump the frame coasts from went, blocks, until this client's copy of the hull is through it ({@link #through}); 0 for no jump. */
    private double jumpLeft;
    /**
     * Ticks the carried frame still coasts, counted down once a {@link #tick}: not read off the game clock, which a client's time packet
     * sets outright every 20 server ticks, so a client a few ticks ahead of a slow host would see its clock go back past the carry.
     */
    private int coastLeft;
    /**
     * How far the body is moved this tick on top of its own speed while the frame coasts, blocks: the coast's speed times the server's
     * ticks past one that the coast moved on to keep pace with this client's copy of the hull ({@link #paceTo}), so the body keeps pace with its copy of the
     * hull. Zero on the server and wherever the copies moved one tick (rejoin-drift-cause).
     */
    private Vec3 coastCarry = Vec3.ZERO;
    /** The server's ticks the coast moved on this tick ({@link #pace}): 1 when it does not coast. */
    private double coastPace = 1.0;
    /** The vessel the coast is for: a steer in the coast keeps it coasting while that vessel is still the frame (see {@link #coasts}). */
    @Nullable
    private UUID coasting;
    /**
     * The vessel the body's key picked as the dampener's frame ({@link DampenerPick}, Ctrl+Z), held while within {@code flight.dampenerPickRange}
     * rather than {@code flight.shipFrameRange}: null for none. Boarding a vessel lets it go, that vessel then being the ship last on.
     */
    @Nullable
    private UUID picked;
    /**
     * While a frame picked with the key settles: the speed the frame is taken to go at, blocks a tick, which starts at the speed of the
     * frame before the pick and goes toward the new frame's at the body's brake rate, so a pick never changes the body's speed in the world
     * on its tick and the dampener brings it to the new frame's speed as it brakes to rest (n1212c-q-dampener-pick-no-jump).
     */
    private Vec3 eased = Vec3.ZERO;
    private boolean easing;
    /**
     * Whether a pick with the key is in force, of a vessel or of deep space, until the body next boards a vessel. Sable's count of the
     * vessel it counted the body on at the pick ({@link #sableAtPick}) is not boarding: that count goes on after a body leaves a deck.
     */
    private boolean keyed;
    /** The vessel Sable counted the body on when the key was pressed, while it still does: null once Sable counts it on nothing. */
    @Nullable
    private UUID sableAtPick;

    /** The vessel the body sat aboard last tick, at its Helm or in another seat, or null: who gets up leaves with its speed ({@link #leftSeat}). */
    @Nullable
    private UUID seatedOn;
    /** Ticks a pilot who just got up still keeps the vessel's speed through a teleport ({@link #serverMoved}). */
    private int upLeft;

    /**
     * For this many ticks after a pilot gets up, a teleport leaves them the vessel's speed: vanilla sends one with the news that the seat is
     * empty, and one zeroes the speed.
     */
    static final int UP_TICKS = 20;
    /**
     * Where the body was as this last ran, and the furthest from it, in blocks, a server's move may set it down for the body to keep the
     * vessel's speed ({@link #serverMoved}): relief's few blocks and vanilla's correction of a refused move, with the way a fast ship goes
     * while the word travels. An admin's /tp or a chorus fruit goes further, and one that does not leaves the body by its own ship.
     */
    @Nullable
    private Vec3 lastAt;
    static final double SHORT_MOVE = 8.0;

    /** The least a picked frame settles by, blocks a tick each tick, for a body whose brake is weak or none: it settles in the end. */
    static final double LEAST_EASE = 0.005;

    /**
     * For this many ticks after a carry, a carried frame coasts rather than read the vessel's poses: a client's copy of a vessel moved in
     * one step glides to its new place for about two seconds after, read in the LAN look as frame speeds of 510 b/s and then 85 down to
     * 27 b/s, which flung the guest off the deck (rejoin-dampener-frame); the server's history of the move reads wrong for its 20-tick window.
     */
    public static final int SETTLE_TICKS = 60;

    /**
     * The most server ticks a client's coast moves on in one tick: 12, more than half a second's. A client that stalls (0.42 s in the LAN
     * look of rejoin-drift-cause, just after the kick) sees its copy of the hull come back 9 ticks on in two of its ticks, and a coast that
     * does not catch that up stays behind for good. The carry is a move, not a speed, so it flings nothing.
     */
    public static final double MOST_PACE = 12.0;

    /**
     * How far off the coast's path, blocks, this client's copy of the hull's middle may be for the coast to keep pace with it: past that it
     * is a copy not yet moved from before the carry (37 blocks off in the look's first tick), and the coast goes on a tick a tick.
     */
    public static final double PACE_OFF_PATH = 2.0;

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
            com.voidreclaimer.debug.CarriedTrace.serverTick(player, speed(player), coastLeft(player));
        }
    }

    /** Works out this tick's ship and speed. Public for tests, whose players do not tick by themselves. */
    public static void tick(Player player) {
        tick(player, player.level().isClientSide());
    }

    /**
     * As {@link #tick(Player)}. {@code own}: this side holds the body's speed (a player's client), so a pilot who got up since the last tick
     * is given the vessel's speed where they stand. Vanilla sets a rider's speed to nothing each tick, so a pilot getting up from a ship under
     * way stood still in the world and the hull ran into them and pushed them out; with the dampener off nothing ever brought them back.
     * The server keeps no speed for a player, and one set there would lie stale until something read it. Only a body that flies or drifts is
     * given it: one that walks (a deck over ruined Earth) is carried by Sable at the deck's speed already, and would go at twice it.
     */
    public static void tick(Player player, boolean own) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        UUID seat = frame.seatedOn;
        frame.lastAt = player.position();
        work(player, frame);
        // A rider of any other seat aboard (Create's) is on the ship by Sable's own count.
        SubLevel at = player.isPassenger() ? Aboard.shipOf(player) : null;
        frame.seatedOn = at == null ? null : at.getUniqueId();
        com.voidreclaimer.debug.CarriedTrace.seat(player, seat);
        frame.upLeft = nextCoast(frame.upLeft);
        if (leftSeat(seat, player.isPassenger(), com.voidreclaimer.space.hold.Holds.isHeld(player), frame.carried != null, frame.ship)) {
            if (own) {
                offChair(player, frame.held(player.level()));
            }
            // Sable hands who leaves its ship the same speed as its inherited velocity: only one of the two counts, or the pilot shoots
            // forward at up to twice the ship's speed, into the cockpit's front.
            if (own) {
                ThrusterFlight.dropShipSpeed(player);
            }
            // Thrusters off in zero-G it drifts on at that speed; both sides mark it, as for a body let go by a frame.
            if (com.voidreclaimer.space.hold.Drift.leaveSeat(player, frame.speed)) {
                frame.upLeft = own ? UP_TICKS : 0;
            } else if (own && ThrusterFlight.isActive(player)) {
                player.setDeltaMovement(frame.speed);
                frame.upLeft = UP_TICKS;
            }
        }
    }

    /** Whether {@code player} was given the vessel's speed this very tick, so Sable's own handing over of it ({@code ThrusterFlight.takeShipSpeed}) is dropped. */
    static boolean gaveSpeed(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).upLeft == UP_TICKS;
    }

    /**
     * Puts a pilot who got up where the server set them, on the chair's base ({@link com.voidreclaimer.ship.HelmSeat#offChair}): a client only
     * hears that the seat is gone and leaves its player at the seat's own spot, inside the base, and the hull then shoves them out of it.
     */
    private static void offChair(Player player, @Nullable SubLevel ship) {
        if (ship == null) {
            return;
        }
        Vec3 feet = ship.logicalPose().transformPositionInverse(player.position());
        Vec3 clear = com.voidreclaimer.ship.HelmSeat.offChair(player.level(), feet, player);
        if (clear != feet) {
            player.setPos(ship.logicalPose().transformPosition(clear));
        }
    }

    /**
     * Whether {@code player}, who no longer sits, sat aboard {@code vessel} when this last ran: a hold that starts on a client in the same tick
     * as it hears the seat is gone finds the speed vanilla zeroed, and would take it for one of the whole ship's speed backwards.
     */
    public static boolean justUp(Player player, UUID vessel) {
        return !player.isPassenger() && vessel.equals(player.getData(ModAttachments.SHIP_FRAME).seatedOn);
    }

    /**
     * Whether a body that sat at the Helm of {@code seat} last tick got up and is still by that vessel, its frame now ({@code frame}): not one
     * in another seat, held in a frame (which has its speed), carried by an orbit catch-up (which gives it), or moved out of reach. Pure.
     */
    static boolean leftSeat(@Nullable UUID seat, boolean riding, boolean held, boolean carried, @Nullable UUID frame) {
        return seat != null && !riding && !held && !carried && seat.equals(frame);
    }

    private static void work(Player player, ShipFrame frame) {
        Level level = player.level();
        SubLevel aboard = aboard(player, frame);
        boolean steering = player.getData(ModAttachments.FLIGHT_INPUT).isThrusting();
        UUID aboardId = aboard == null ? null : aboard.getUniqueId();
        frame.coastFall = null;
        frame.coastCarry = Vec3.ZERO;
        frame.coastPace = 1.0;
        // Sable tracking the body to the vessel it coasts for, inside the coast, counts for nothing until the coast is over: the frame would
        // read that vessel's poses (a client's copy still gliding from the carry) or the server's history across the jump (carried-frame-tracked-early).
        // A Helm seat or a hold aboard still counts at once, as before.
        boolean tracked = aboard != null && !trackedInCoast(frame.coastLeft, frame.coasting, aboardId, Aboard.bySable(player));
        frame.ship = held(aboardId, frame.ship, frame.carried);
        if (frame.carried != null && carriedAfter(tracked, frame.carried, steering) == null) {
            frame.endCarried(level, tracked ? "Sable tracks the body to a ship"
                    : "the first steer; the vessel stays the ship last on, until the range rule ends it");
        }
        if (tracked) {
            // Boarding picks the vessel by itself, as before the key: a pick, or deep space picked, lasts until then.
            frame.picked = null;
            frame.keyed = false;
            frame.sableAtPick = null;
            // Aboard, the body is on the vessel: the frame is its speed at once, as boarding always was.
            frame.easing = false;
        }
        frame.coastLeft = coastAfterAboard(frame.coastLeft, tracked);
        SubLevel ship = aboard != null ? aboard : frame.held(level);
        if (!tracked && coasts(frame.coastLeft, frame.coasting, frame.ship)) {
            // The hull's speed at the carry, falling as the body would: a body coasting with the hull under the same pull keeps with it.
            // A steer in the coast keeps it: the client's copy of the vessel still glides from the carry, and its poses read hundreds of b/s.
            // The pull is taken at the hull's middle as it coasts, which the hull falls by (rejoin-coast-jump).
            // On a client it moves on by as many of the server's ticks as takes its middle to this client's copy of the hull's, not a tick a
            // tick: the copy moves on at the pace the server's ticks come in, slower when the server is slow and in a jump after a stall. The
            // body is carried by the difference, so it keeps its place on that copy. Only the copy's place is read, not its speed, which
            // reads hundreds of b/s while it glides from the carry (rejoin-drift-cause).
            SubLevel copy = level.isClientSide() ? frame.held(level) : null;
            Vec3 copyAt = copy == null ? null : middleOf(copy);
            if (frame.jumpLeft > 0.0 && copyAt != null && through(copyAt, frame.coastMiddle, frame.jumpLeft)) {
                frame.jumpLeft = 0.0;
            }
            // A copy still on the far side of a jump says nothing of the pace: hundreds of blocks ahead on the path, as when a ship jumps
            // back the way it came, it threw the body on at MOST_PACE.
            double pace = level.isClientSide() && frame.jumpLeft == 0.0 ? pace(paceTo(frame.coast, frame.coastMiddle, copyAt)) : 1.0;
            CoastStep step = coastStep(frame.coast, frame.coastMiddle, frame.coastPull(player), frame.coastLeft == SETTLE_TICKS, pace);
            frame.coast = step.coast();
            frame.coastMiddle = step.middle();
            frame.coastFall = step.fall();
            frame.coastCarry = step.carry();
            frame.coastPace = pace;
            frame.coastLeft = nextCoast(frame.coastLeft);
            frame.speed = frame.coast;
            return;
        }
        if (ship != null && aboard == null && distance(ship.boundingBox(), player.position())
                > range(ship.getUniqueId().equals(frame.picked), Config.SHIP_FRAME_RANGE.get(), Config.DAMPENER_PICK_RANGE.get())) {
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
        if (frame.picked != null && !frame.picked.equals(frame.ship)) {
            // The picked vessel went (out of reach, or gone) before its frame settled: the settling ends with it, and the server's speed
            // check keeps the speed it carried as a lost frame's drift (FlightTracker.carry), as for any frame lost.
            frame.picked = null;
            frame.easing = false;
        }
        Vec3 real = ship == null ? Vec3.ZERO : ShipMotion.speedAt(level, ship, player.position());
        if (frame.easing) {
            frame.eased = approach(frame.eased, real, Math.max(LEAST_EASE, Handling.of(player).brakeDeceleration()));
            frame.easing = !frame.eased.equals(real);
            frame.speed = frame.eased;
        } else {
            frame.speed = real;
        }
    }

    /** {@code from} moved toward {@code to} by no more than {@code most}, or {@code to} itself once within it. Pure. */
    static Vec3 approach(Vec3 from, Vec3 to, double most) {
        Vec3 left = to.subtract(from);
        double length = left.length();
        return length <= most ? to : from.add(left.scale(most / length));
    }

    /**
     * Whether a pick of {@code vessel} keeps the coast a catch-up's carry started ({@link #coasts}): it names the vessel coasted with,
     * while the coast still runs, so the frame does not change. Pure.
     */
    static boolean keepsCoast(@Nullable UUID vessel, @Nullable UUID coasting, int left) {
        return vessel != null && vessel.equals(coasting) && settling(left);
    }

    /**
     * Whether the body flies in a frame this tick for the server's speed check: a vessel's, or one still settling after a pick (deep space
     * picked from a vessel's frame settles from the vessel's speed to rest).
     */
    public static boolean framed(Player player) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        // A vessel this side has: a carried one not loaded yet is no frame, its drift kept, as before the key.
        return frame.held(player.level()) != null || frame.easing;
    }

    /**
     * The speed a picked frame settles from: the frame the body flies in now, as this side has it. On the server that is what its speed
     * check carries ({@link FlightTracker#lastCarry}): out of a frame, the drift kept from the last one, which can be the speed of a frame
     * the server dropped at the range's edge while its client still flies in it.
     */
    private static Vec3 settleFrom(Player player, ShipFrame frame) {
        if (player.level().isClientSide() || frame.easing || frame.held(player.level()) != null) {
            return frame.speed;
        }
        return player.getData(ModAttachments.FLIGHT_TRACKER).lastCarry();
    }

    /** Sable's count at the pick, kept after this tick's count {@code raw}: forgotten once Sable counts the body on nothing. Pure. */
    @Nullable
    static UUID sableAfter(@Nullable UUID raw, @Nullable UUID atPick) {
        return raw == null ? null : atPick;
    }

    /** Whether Sable's count {@code raw} is the one it had at the pick ({@code atPick}), still going on, and so not boarding. Pure. */
    static boolean stale(@Nullable UUID raw, @Nullable UUID atPick) {
        return raw != null && raw.equals(atPick);
    }

    /** How far off a frame's vessel may be before the frame goes: the key's reach for a picked vessel, else the frame's own range. Pure. */
    static double range(boolean picked, double frameRange, double pickRange) {
        return picked ? pickRange : frameRange;
    }

    /**
     * Makes {@code vessel} the dampener's frame, or deep space's for null until the body next boards a vessel ({@link DampenerPick}, which
     * checks the vessel first). Ends a catch-up's carried frame and its coast (the player chose a frame of their own), but for a pick of the
     * vessel coasted with ({@link #keepsCoast}). The new frame settles from the old one's speed ({@link #approach}), never in one tick.
     */
    static void pick(Player player, @Nullable UUID vessel) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        boolean keep = keepsCoast(vessel, frame.coasting, frame.coastLeft);
        if (frame.carried != null) {
            frame.endCarried(player.level(), vessel == null ? "deep space picked with the key" : "a vessel picked with the key");
        }
        if (!keep) {
            frame.coastLeft = 0;
            // Settle from the speed of the frame before, the one the body flies in now (n1212c-q-dampener-pick-no-jump).
            frame.eased = settleFrom(player, frame);
            frame.easing = true;
        }
        SubLevel counted = Aboard.trackedBy.apply(player);
        frame.keyed = true;
        frame.sableAtPick = counted == null ? null : counted.getUniqueId();
        frame.picked = vessel;
        frame.ship = vessel;
    }

    /** The vessel picked with the key and still held, or null: for tests and {@code debug flight}. */
    @Nullable
    public static UUID picked(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).picked;
    }

    /**
     * A dimension change ends a carried frame: the vessel stays in the world left, and the client starts there with no attachments, so
     * a server still coasting at the hull's speed would judge the speed check and a pull back by a frame the client does not have.
     */
    public static void changedDimension(Player player) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        frame.seatedOn = null;
        frame.upLeft = 0;
        // A coast outlives the carry after a steer, so it ends here too.
        if (frame.carried != null || settling(frame.coastLeft)) {
            if (frame.carried != null) {
                frame.endCarried(player.level(), "a dimension change");
            }
            frame.coastLeft = 0;
            frame.coastFall = null;
            frame.coastCarry = Vec3.ZERO;
            frame.coastPace = 1.0;
            frame.ship = null;
            frame.speed = Vec3.ZERO;
        }
        // A pick with the key ends too, and a frame still settling: the client starts in the new world with none, so a server still
        // carrying the settling speed would pull the body back along its old heading.
        if (frame.keyed || frame.easing) {
            frame.keyed = false;
            frame.easing = false;
            frame.picked = null;
            frame.sableAtPick = null;
            frame.ship = null;
            frame.speed = Vec3.ZERO;
        }
    }

    /**
     * How many server ticks take a coast whose speed is {@code coast} and whose middle is {@code middle} to {@code copy}, this client's copy
     * of the hull's middle: its way along the coast's path over the coast's speed. 1, a tick, for no middle or no copy, for a coast at rest,
     * and for a copy more than {@link #PACE_OFF_PATH} off that path. Pure.
     */
    static double paceTo(Vec3 coast, @Nullable Vec3 middle, @Nullable Vec3 copy) {
        double speed = coast.length();
        if (middle == null || copy == null || speed < 1.0e-6) {
            return 1.0;
        }
        Vec3 way = copy.subtract(middle);
        double along = way.dot(coast) / speed;
        return way.subtract(coast.scale(along / speed)).length() > PACE_OFF_PATH ? 1.0 : along / speed;
    }

    /** The server's ticks a coast moves on in a tick when {@code raw}: within 0 and {@link #MOST_PACE}, 1 for not a number: pure. */
    static double pace(double raw) {
        return Double.isFinite(raw) ? Math.max(0.0, Math.min(MOST_PACE, raw)) : 1.0;
    }

    /**
     * One tick of a coast that moves on by {@code pace} of the server's ticks: the hull's speed falls by the pull at its middle for each,
     * {@code pullPerServerTick}, and its middle moves on by that speed for each; {@code carry}, the body's move on top of its own speed
     * (the coast's), takes it as far as the middle went. The {@code first} tick is the carry's own, whose speed is the hull's after it: it
     * falls by the ticks past that one only, none on the server. Pure.
     */
    static CoastStep coastStep(Vec3 coast, @Nullable Vec3 middle, Vec3 pullPerServerTick, boolean first, double pace) {
        Vec3 fall = pullPerServerTick.scale(first ? Math.max(0.0, pace - 1.0) : pace);
        Vec3 next = coast.add(fall);
        return new CoastStep(next, middle == null ? null : middle.add(next.scale(pace)), fall, next.scale(pace - 1.0));
    }

    /** {@link #coastStep}'s answer: the coast's speed and middle after the tick, what it fell by, and the body's carry, blocks (a tick). */
    record CoastStep(Vec3 coast, @Nullable Vec3 middle, Vec3 fall, Vec3 carry) {}

    /** The server's ticks {@code player}'s coast moved on this tick: the tide on the body is taken at that pace too. 1 when it does not coast. */
    public static double coastPace(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).coastPace;
    }

    /**
     * The dampener's hold share for a pull taken at {@code pace} server ticks a tick: {@code share} times the pace, so the hold is judged on
     * the paced pull over its pace, a tick's pull; the share itself for a pace not above 0, whose pull is next to none. Pure.
     */
    public static double holdShareAtPace(double share, double pace) {
        return pace > 0.0 ? share * pace : share;
    }

    /** How far {@code player}'s body is carried this tick on top of its own speed while its frame coasts ({@link #coastCarry}): zero for none. */
    public static Vec3 coastCarry(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).coastCarry;
    }

    /**
     * The server moved {@code player}, this client's own body (a teleport), on the axes not in {@code relative}: vanilla zeroes the speed
     * on those, but a body in a carried frame (a catch-up's carry, its coast or after) is at rest only at the frame's speed, the hull's,
     * 12 to 16 b/s round the innermost deck. So it keeps the frame's speed there, when the teleport leaves it in the frame: within
     * {@code flight.shipFrameRange} of the coast's middle while the frame coasts, of the vessel's box after ({@link #frameOff}). In the LAN look a teleport in the coast (vanilla's resend of
     * one the client had not answered yet, 20 ticks after the carry; a relief) left the guest at rest in the world, and the dampener took
     * 25 ticks to win the hull's speed back, by when the tide flung the guest off the deck (rejoin-drift-cause, the fourth cause).
     * A pilot who just got up ({@link #UP_TICKS}) keeps it the same way, and so does any body flying in a vessel's frame that the server
     * moved a short way ({@link #SHORT_MOVE}): relief clearing one that a hitch put in the ship's blocks left it at rest in the world, and
     * the ship's wall hit it at the ship's speed or, with the dampener off, the ship flew on without it (moved-clear-keeps-speed).
     */
    public static void serverMoved(Player player, boolean relativeX, boolean relativeY, boolean relativeZ) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        if (frame.carried == null && !settling(frame.coastLeft) && !keepsAfterSeat(player, frame) && !movedAShortWay(player, frame)) {
            return;
        }
        // Only a teleport that leaves the body in the frame keeps its speed: one away from it (an admin /tp, a debug scene's, chorus fruit)
        // would land a guest who does not steer at the hull's 12 to 16 b/s wherever it went (rejoin-drift-cause review).
        Vec3 middle = settling(frame.coastLeft) ? frame.coastMiddle : null;
        SubLevel vessel = middle == null ? frame.held(player.level()) : null;
        double off = frameOff(middle, vessel == null ? Double.POSITIVE_INFINITY : distance(vessel.boundingBox(), player.position()), player.position());
        if (off <= Config.SHIP_FRAME_RANGE.get()) {
            player.setDeltaMovement(keptInFrame(player.getDeltaMovement(), frame.speed, relativeX, relativeY, relativeZ));
        }
    }

    /**
     * Whether {@code player} flies or drifts in a vessel's frame and the server's move set it down near where it was: not one standing on
     * something, whom Sable carries at the deck's speed already where they are pulled down on it.
     */
    private static boolean movedAShortWay(Player player, ShipFrame frame) {
        return (ThrusterFlight.isActive(player) || com.voidreclaimer.space.hold.Drift.isDrifting(player)) && !player.isPassenger()
                && !com.voidreclaimer.space.hold.Holds.isHeld(player) && !player.onGround()
                && frame.held(player.level()) != null && shortMove(frame.lastAt, player.position());
    }

    /** Whether a move from {@code from} (null for not known) to {@code to} is no more than {@link #SHORT_MOVE}. Pure. */
    static boolean shortMove(@Nullable Vec3 from, Vec3 to) {
        return from != null && from.distanceToSqr(to) <= SHORT_MOVE * SHORT_MOVE;
    }

    /** Whether {@code player} got up from a seat moments ago and still goes by its own speed in the world: not held, seated again or walking. */
    private static boolean keepsAfterSeat(Player player, ShipFrame frame) {
        return settling(frame.upLeft) && (ThrusterFlight.isActive(player) || com.voidreclaimer.space.hold.Drift.isDrifting(player));
    }

    /**
     * How far {@code at}, where a teleport left the body, is from its carried frame: from the coast's {@code middle} while the frame coasts
     * (null after it, or for not known), else {@code fromVessel}, from the vessel's box (infinite for no vessel on this side). Pure.
     */
    static double frameOff(@Nullable Vec3 middle, double fromVessel, Vec3 at) {
        return middle != null ? middle.distanceTo(at) : fromVessel;
    }

    /** {@code speed} after a teleport in a frame going {@code frame}: the frame's on each axis the teleport set outright, its own on a relative one. Pure. */
    static Vec3 keptInFrame(Vec3 speed, Vec3 frame, boolean relativeX, boolean relativeY, boolean relativeZ) {
        return new Vec3(relativeX ? speed.x : frame.x, relativeY ? speed.y : frame.y, relativeZ ? speed.z : frame.z);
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
     * {@code player} keeps the frame of {@code vessel} from now until they first steer, as one carried does, but read off the vessel at once,
     * with no coast: at the end of a coast (crossing-coast-ends), and for one who stood on its deck through a portal and walks beyond, where
     * Sable counts them on nothing until they touch it (crossing-keeps-frame). On the server and, by {@code AddSpeedPayload}, on their client. One who flies in that
     * vessel's frame already, as at the end of a coast, keeps its speed until the next tick reads the vessel: a teleport that comes in between
     * leaves the body the frame's speed ({@link #serverMoved}), and none would leave it at rest in a flying hull (coast-waits-for-client).
     */
    public static void keep(Player player, UUID vessel) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        carried(player, vessel, vessel.equals(frame.ship) ? frame.speed : Vec3.ZERO, null);
        frame.coastLeft = 0;
        frame.coasting = null;
    }

    /**
     * As {@link #carried(Player, UUID, Vec3)}, with where the hull's middle was at the carry ({@code middle}, null for not known), so the
     * coast falls by the pull there, as the hull does, rather than by the pull where the body is (rejoin-coast-jump).
     */
    public static void carried(Player player, UUID vessel, Vec3 hullPerTick, @Nullable Vec3 middle) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        frame.coastMiddle = middle;
        frame.jumpLeft = 0.0;
        frame.carried = vessel;
        frame.ship = vessel;
        frame.carriedEnd = "";
        frame.coastLeft = SETTLE_TICKS;
        frame.coasting = vessel;
        frame.coast = hullPerTick;
        frame.speed = hullPerTick;
        com.voidreclaimer.debug.CarriedTrace.carried(player);
    }

    /**
     * As {@link #carried(Player, UUID, Vec3, Vec3)}, for one who jumped with {@code vessel} ({@code ship.jump.JumpedCrew}), the hull and the body
     * both moved by {@code by} (zero: no jump, the same as that). A client's body keeps its place on this client's copy of the hull, which is
     * two or three ticks behind the server's, so its coast starts from that copy's middle moved by the jump: from the server's, the body was
     * drawn back by those ticks' way once the copy arrived, half a block at 6 b/s and seven at 60. A pick still settling ends.
     */
    public static void jumped(Player player, UUID vessel, Vec3 hullPerTick, @Nullable Vec3 middle, Vec3 by) {
        carried(player, vessel, hullPerTick, middle);
        if (by.equals(Vec3.ZERO)) {
            return;
        }
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        frame.easing = false;
        SubLevel copy = player.level().isClientSide() ? frame.held(player.level()) : null;
        if (copy != null && middle != null) {
            frame.coastMiddle = jumpedCopy(middleOf(copy), middle, by);
        }
        frame.jumpLeft = by.length();
    }

    /** Where {@code copy}, a client's copy of a hull's middle, is once it went the jump {@code by} to about {@code middle}: itself if it is there by now. Pure. */
    static Vec3 jumpedCopy(Vec3 copy, Vec3 middle, Vec3 by) {
        Vec3 moved = copy.add(by);
        return copy.distanceToSqr(middle) < moved.distanceToSqr(middle) ? copy : moved;
    }

    /** Whether a client's copy of a hull's middle is through a jump of {@code jump} blocks to about {@code middle}: within a quarter of it. Pure. */
    static boolean through(Vec3 copy, @Nullable Vec3 middle, double jump) {
        return middle == null || copy.distanceTo(middle) <= Math.max(PACE_OFF_PATH, jump / 4.0);
    }

    private static Vec3 middleOf(SubLevel vessel) {
        var at = vessel.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    /**
     * The hull of {@code vessel} goes {@code hullPerTick} now, and the frame of {@code player} that coasts for it takes that speed, with its
     * place and the ticks it has to go left as they are: a pilot who steers within a jump's coast ({@code ship.jump.JumpedCrew}). Its place
     * kept, a client's coast also catches up what the hull went before the word came ({@link #paceTo}). Nothing once the coast is over: the
     * frame reads the vessel by itself then. On the server and, by {@code AddSpeedPayload}, on their client.
     */
    public static void follow(Player player, UUID vessel, Vec3 hullPerTick) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        if (coasts(frame.coastLeft, frame.coasting, vessel)) {
            frame.coast = hullPerTick;
            frame.speed = hullPerTick;
        }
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

    /** The speed {@code player}'s frame coasts at for {@code vessel}, blocks a tick, or null when it does not coast for it. */
    @Nullable
    public static Vec3 coastFor(Player player, UUID vessel) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        return settling(frame.coastLeft) && vessel.equals(frame.coasting) ? frame.coast : null;
    }

    /** Ticks {@code player}'s carried frame still coasts: 0 for none ({@link #SETTLE_TICKS}). */
    public static int coastLeft(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).coastLeft;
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
                + (frame.carried == null ? frame.carriedEnd : "; kept from a catch-up's carry until the first steer, then while in range")
                + (frame.picked == null ? (frame.keyed ? "; deep space picked with the key, until the body boards a vessel" : "")
                        : "; picked with the key, kept while within " + Config.DAMPENER_PICK_RANGE.get() + " blocks")
                + (frame.easing ? String.format(java.util.Locale.ROOT, "; settling from the frame before, at %.1f b/s now", frame.eased.length() * 20.0) : "");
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

    /**
     * The ship the body is on right now: the shared rule, {@link Aboard#shipOf}, but while a pick with the key is in force, Sable's count
     * of the vessel it counted the body on at the pick is not boarding ({@link #stale}): it goes on after a body leaves a deck, and would
     * undo the pick the tick after. Held or seated always is; so is Sable counting another vessel, or the same one after a gap.
     */
    @Nullable
    private static SubLevel aboard(Player player, ShipFrame frame) {
        SubLevel firm = Aboard.heldOrSeated(player);
        if (firm != null || !frame.keyed) {
            return firm != null ? firm : Aboard.trackedNear(player);
        }
        SubLevel raw = Aboard.trackedBy.apply(player);
        UUID counted = raw == null ? null : raw.getUniqueId();
        frame.sableAtPick = sableAfter(counted, frame.sableAtPick);
        return stale(counted, frame.sableAtPick) ? null : Aboard.trackedNear(player);
    }

    /** How far {@code point} is from {@code ship}'s box: for tests. */
    public static double distanceTo(SubLevel ship, Vec3 point) {
        return distance(ship.boundingBox(), point);
    }

    /** How far {@code point} is from {@code box}: 0 inside it ({@link Aboard#distance}). */
    static double distance(BoundingBox3dc box, Vec3 point) {
        return Aboard.distance(box, point);
    }

    static double distance(double minX, double maxX, double x, double minY, double maxY, double y, double minZ, double maxZ, double z) {
        return Aboard.distance(minX, maxX, x, minY, maxY, y, minZ, maxZ, z);
    }
}
