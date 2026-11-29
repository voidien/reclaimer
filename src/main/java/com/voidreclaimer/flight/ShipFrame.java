package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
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

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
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
        SubLevel ship = aboard != null ? aboard : frame.held(level);
        if (ship != null && aboard == null && distance(ship.boundingBox(), player.position()) > Config.SHIP_FRAME_RANGE.get()) {
            ship = null;
        }
        frame.ship = ship == null ? null : ship.getUniqueId();
        frame.speed = ship == null ? Vec3.ZERO : speedAt(level, ship, player.position());
    }

    /**
     * How fast the part of {@code ship} at {@code at}, a place in the world, goes, in blocks a tick, as a body in its frame goes by it:
     * {@link ShipMotion#speedAt}, and for a ship that falls ({@link #fallsWith}) what that average lags the speed now ({@link #fallLag}).
     * The frame's own speed, the speed a body let go of a hold in the ship keeps ({@code Drift.start}), and the speed a hold measures a
     * body against ({@code Holds.relativeSpeed}), so the three agree (L154). On a client the word on whether a ship is held is the one
     * for the local player's frame ({@code BlackHoleNearPayload.frameHeld}), and any other ship counts as falling.
     */
    public static Vec3 speedAt(Level level, SubLevel ship, Vec3 at) {
        Vec3 speed = ShipMotion.speedAt(level, ship, at);
        return falls(level, ship) ? speed.add(fallLag(level, ship)) : speed;
    }

    /**
     * How far behind its speed now {@code ship}'s measured speed is while a black hole pulls it, in blocks a tick (L154): {@link ShipMotion}
     * averages a ship's speed over a window, and a ship whose speed the pull adds to each tick went slower over that window than it goes
     * now, so a body flying in its frame lagged it toward its far wall, by 5 b/s at three edge radii. The pull is the one the ship falls by,
     * at its middle ({@code BlackHolePull.pull}). Only for a ship that falls ({@link #fallsWith}): one a Station Anchor holds still has no
     * pull to lag.
     */
    static Vec3 fallLag(Level level, SubLevel ship) {
        var middle = ship.logicalPose().position();
        return lag(com.voidreclaimer.blackhole.BlackHoleGravity.perTickAt(level, new Vec3(middle.x(), middle.y(), middle.z())),
                ShipMotion.window(level, ship));
    }

    /**
     * How far an average over {@code window} ticks of a speed lags the speed now when a steady {@code pull} adds to it each tick, in blocks
     * a tick: the speed of each tick is the one before it plus the pull, so the average is that of the window's ticks, pull times window/2 (the review asks for (window-1)/2 and a sum over the history). Pure, for
     * unit tests.
     */
    static Vec3 lag(Vec3 pull, int window) {
        return pull.scale(window / 2.0);
    }

    /** How fast the ship is going where the body is, in blocks a tick: nothing without a ship. */
    public static Vec3 speed(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).speed;
    }

    /**
     * Whether {@code player} falls with the ship whose frame it flies in (black holes Phase 5): a ship a black hole pulls falls by the same
     * pull, so the dampener holds the body to it and the pull goes on after ({@code ThrusterFlight.step}). One a Station Anchor holds
     * still does not fall, and a body in it feels the pull as a body outside a ship does (the kept default of 2026-11-13,
     * {@code bh5-held-body-pull}). False with no frame. The server asks the Anchors ({@link #heldStill}); a client goes by the server's
     * word, once a second ({@code BlackHoleNearPayload.frameHeld}).
     */
    public static boolean fallsWith(Player player) {
        SubLevel ship = ship(player);
        return ship != null && falls(player.level(), ship);
    }

    /** Whether {@code ship}, a body's frame, falls as a black hole pulls it: the side's word on it, as {@link #fallsWith} has it. */
    private static boolean falls(Level level, SubLevel ship) {
        return level.isClientSide() ? !com.voidreclaimer.blackhole.BlackHoleGravity.clientHole.get().frameHeld() : !heldStill(level, ship);
    }

    /** Server: whether a Station Anchor holds {@code ship} still this tick ({@code AnchorHold.holdsNow}). */
    public static boolean heldStill(Level level, @Nullable SubLevel ship) {
        return level instanceof net.minecraft.server.level.ServerLevel server && ship instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel held
                && com.voidreclaimer.station.AnchorHold.holdsNow(server, held);
    }

    /** The ship the body flies relative to, or null. */
    @Nullable
    public static SubLevel ship(Player player) {
        return player.getData(ModAttachments.SHIP_FRAME).held(player.level());
    }

    /**
     * The frame as this side has it, for {@code debug flight} (the server's) and the photo facts' {@code Client:} lines (the client's,
     * which is the one a body flies by): the ship, how far off it is, how fast it goes where the body is, and the ship Sable itself
     * counts the body as on, which {@link #aboard} took at any distance until 2026-11-26. Replay finding 69 (2026-11-26): for 20 minutes thrust one
     * way crawled and the other way doubled, as a frame going 6 b/s would make it, and nothing printed the frame.
     */
    public static String readout(Player player) {
        ShipFrame frame = player.getData(ModAttachments.SHIP_FRAME);
        SubLevel ship = frame.held(player.level());
        SubLevel tracked = trackedBy.apply(player);
        return describe(ship == null ? null : String.valueOf(ship.getName()), ship == null ? 0.0 : distance(ship.boundingBox(), player.position()),
                frame.speed.length() * com.voidreclaimer.api.body.FlightStats.TICKS_PER_SECOND, tracked == null ? null : String.valueOf(tracked.getName()));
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
     * The ship the body is on right now. A Helm's seat floats in the world, not on the ship, so Sable does not count it; nor does it track a
     * body held in a ship's frame, which is on that ship (held bodies, plan step 2.9), so one that takes off from a moving deck keeps it.
     */
    @Nullable
    private static SubLevel aboard(Player player) {
        Hold hold = Holds.of(player);
        SubLevel holding = hold == null ? null : Holds.ship(player.level(), hold.ship);
        if (holding != null) {
            return holding;
        }
        if (player.getVehicle() instanceof HelmSeat seat) {
            return Ships.shipAt(player.level(), seat.helmPos());
        }
        // The ship Sable counts the body as on is taken only within the frame's range. Sable went on counting a body as on a rock that had
        // brushed it, hundreds of blocks later, and the client then flew in that rock's frame: with the rock tumbling once a minute the
        // frame went 6 b/s sixty blocks away, so thrust one way crawled and the other way doubled (replay finding 69, 2026-11-26).
        SubLevel tracked = trackedBy.apply(player);
        return tracked != null && distance(tracked.boundingBox(), player.position()) > Config.SHIP_FRAME_RANGE.get() ? null : tracked;
    }

    /** The ship Sable counts {@code player} as on. A field so that a test can say what Sable would: its own tracking is not ours to set. */
    public static volatile java.util.function.Function<Player, SubLevel> trackedBy = Sable.HELPER::getTrackingOrVehicleSubLevel;

    /** How far {@code point} is from {@code box}: 0 inside it. */
    static double distance(BoundingBox3dc box, Vec3 point) {
        return distance(box.minX(), box.maxX(), point.x, box.minY(), box.maxY(), point.y, box.minZ(), box.maxZ(), point.z);
    }

    static double distance(double minX, double maxX, double x, double minY, double maxY, double y, double minZ, double maxZ, double z) {
        return Math.sqrt(square(outside(minX, maxX, x)) + square(outside(minY, maxY, y)) + square(outside(minZ, maxZ, z)));
    }

    private static double outside(double min, double max, double at) {
        return Math.max(0.0, Math.max(min - at, at - max));
    }

    private static double square(double value) {
        return value * value;
    }
}
