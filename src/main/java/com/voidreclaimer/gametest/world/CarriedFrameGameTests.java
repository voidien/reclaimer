package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleGravity;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The carried frame (`flight/ShipFrame`): the frame an orbit catch-up gives a guest it carried back aboard a moved vessel, its coast, and
 * what ends it. One class, so `tools/gametest.sh main CarriedFrame` runs them all when the rule changes (the owner's "Build it" on
 * n1212c-idea-carried-frame-tests; they sat in `DimensionLockGameTests`).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CarriedFrameGameTests {
    private CarriedFrameGameTests() {}

    /**
     * A body an orbit catch-up carried keeps the vessel's frame (rejoin-dampener-frame); a dimension change ends it, so the server does not
     * go on coasting at the hull's speed in the new world, where the client has no frame (a minor finding of that change's review).
     */
    @GameTest(template = "empty")
    public static void aDimensionChangeEndsACarriedFrame(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 734_100.5, 80.0, 0.5);
        try {
            java.util.UUID vessel = java.util.UUID.randomUUID();
            com.voidreclaimer.flight.ShipFrame.carried(player, vessel, new Vec3(0.5, 0.0, 0.0));
            helper.assertTrue(vessel.equals(com.voidreclaimer.flight.ShipFrame.carried(player)), "the carry did not take");
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            player.teleportTo(player.server.overworld(), 0.5, 120.0, 0.5, 0.0F, 0.0F);
            helper.assertTrue(player.level().dimension() == Level.OVERWORLD, "the player did not reach the Overworld");
            com.voidreclaimer.flight.ShipFrame.tick(player);
            helper.assertTrue(com.voidreclaimer.flight.ShipFrame.carried(player) == null, "the carried frame outlived the dimension change");
            helper.assertTrue(com.voidreclaimer.flight.ShipFrame.speed(player).lengthSqr() == 0.0,
                    "the server still coasts at " + com.voidreclaimer.flight.ShipFrame.speed(player) + " in the new dimension");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A guest an orbit catch-up carried and set down a few blocks off the deck, who steers back aboard, keeps the vessel's frame
     * (n1212c-q-carried-deck-after-steer): the steer ends the carry, and the vessel stays the ship last on, so the usual range rule
     * ({@code flight.shipFrameRange}) ends the frame, not the steer. Before, the first steer dropped the frame and the hull flew on without them.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCarriedGuestWhoSteersKeepsTheVesselsFrameWithinRange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(734_600, 230, 9_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.setMoving(deck, 0.0, new Vec3(4.0, 0.0, 0.0));
            helper.runAfterDelay(5, () -> {
                Vec3 off = deck.world(deck.local(0.0, 3.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, off.x, off.y, off.z);
                var sables = Aboard.trackedBy;
                try {
                    // Sable tracks a guest back from a logout to nothing (rejoin-dampener-frame).
                    Aboard.trackedBy = who -> who == player ? null : sables.apply(who);
                    ShipFrame.carried(player, deck.ship().getUniqueId(), Vec3.ZERO);
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(true, false, false, false, false, false));
                    ShipFrame.tick(player);
                    helper.assertTrue(ShipFrame.carried(player) == null, "the first steer did not end the carry: " + ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "the first steer dropped the vessel's frame: " + ShipFrame.readout(player));
                    // The steer keeps the coast (n1212c-da-carried-coast-through-steer): the carry's speed, not the hull's.
                    helper.assertTrue(ShipFrame.speed(player).lengthSqr() < 1.0E-12, "the steer in the coast did not keep the carry's speed: " + ShipFrame.readout(player));
                    for (int i = 0; i <= ShipFrame.SETTLE_TICKS; i++) {
                        ShipFrame.tick(player);
                    }
                    Vec3 hull = ShipMotion.speedAt(space, deck.ship(), player.position());
                    helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "a steering guest within range lost the vessel's frame after the coast: "
                            + ShipFrame.readout(player));
                    helper.assertTrue(hull.length() > 0.05 && ShipFrame.speed(player).distanceTo(hull) <= 1.0E-6,
                            "the steering guest's frame does not go at the hull's speed " + hull + ": " + ShipFrame.speed(player));
                    double range = Config.SHIP_FRAME_RANGE.get();
                    Vec3 far = deck.world(deck.local(0.0, 3.0 + range + 12.0, 0.0));
                    player.setPos(far.x, far.y, far.z);
                    ShipFrame.tick(player);
                    helper.assertTrue(ShipFrame.ship(player) == null && ShipFrame.speed(player).lengthSqr() == 0.0,
                            "a steering guest past the range still has the vessel's frame: " + ShipFrame.readout(player));
                    // A coast that outlived the carry ends at a dimension change too.
                    Vec3 back = deck.world(deck.local(0.0, 3.0, 0.0));
                    player.setPos(back.x, back.y, back.z);
                    ShipFrame.carried(player, deck.ship().getUniqueId(), Vec3.ZERO);
                    ShipFrame.tick(player);
                    ShipFrame.changedDimension(player);
                    helper.assertTrue(ShipFrame.ship(player) == null && ShipFrame.speed(player).lengthSqr() == 0.0,
                            "a dimension change in the coast after a steer kept the vessel's frame: " + ShipFrame.readout(player));
                } finally {
                    Aboard.trackedBy = sables;
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /**
     * A guest Sable takes up on the carried vessel inside the carry's coast keeps coasting (carried-frame-tracked-early): the frame must not
     * read the vessel's speed across the jump (the server's 20-tick history, a client's gliding copy) until the coast is over, and then
     * Sable's tracking ends the carry as before and the frame goes at the hull's speed.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCarriedGuestSableTracksInTheCoastKeepsCoasting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(736_600, 230, 9_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.setMoving(deck, 0.0, new Vec3(4.0, 0.0, 0.0));
            helper.runAfterDelay(5, () -> {
                Vec3 on = deck.world(deck.local(0.0, 1.5, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, on.x, on.y, on.z);
                var sables = Aboard.trackedBy;
                try {
                    // Sable takes the guest up on the vessel at once, inside the coast.
                    Aboard.trackedBy = who -> who == player ? deck.ship() : sables.apply(who);
                    Vec3 carry = new Vec3(0.01, 0.0, 0.0);
                    ShipFrame.carried(player, deck.ship().getUniqueId(), carry);
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(false, false, false, false, false, false));
                    ShipFrame.tick(player);
                    helper.assertTrue(ShipFrame.carried(player) != null, "Sable's tracking in the coast ended the carry: " + ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.ship(player) == deck.ship(), "the tracked guest lost the vessel's frame: " + ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.speed(player).distanceTo(carry) < 1.0E-6,
                            "the tracked guest's frame read the vessel, not the coast: " + ShipFrame.speed(player));
                    for (int i = 2; i <= ShipFrame.SETTLE_TICKS / 2; i++) {
                        ShipFrame.tick(player);
                    }
                    // Mid-coast, tick 30: still the carry and its speed.
                    helper.assertTrue(ShipFrame.carried(player) != null, "the carry ended mid-coast: " + ShipFrame.readout(player));
                    helper.assertTrue(ShipFrame.speed(player).distanceTo(carry) < 1.0E-6,
                            "mid-coast the tracked guest's frame read the vessel, not the coast: " + ShipFrame.speed(player));
                    for (int i = ShipFrame.SETTLE_TICKS / 2 + 1; i <= ShipFrame.SETTLE_TICKS + 1; i++) {
                        ShipFrame.tick(player);
                    }
                    Vec3 hull = ShipMotion.speedAt(space, deck.ship(), player.position());
                    helper.assertTrue(ShipFrame.carried(player) == null, "after the coast Sable's tracking did not end the carry: " + ShipFrame.readout(player));
                    helper.assertTrue(hull.length() > 0.05 && ShipFrame.speed(player).distanceTo(hull) <= 1.0E-6,
                            "after the coast the frame does not go at the hull's speed " + hull + ": " + ShipFrame.speed(player));
                } finally {
                    Aboard.trackedBy = sables;
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /** Blocks the guest sits off the hull's middle, toward the hole: a seat on a small deck's edge. */
    private static final double COAST_OFF = 4.0;
    /** Blocks out from the guest's place to the copy of the vessel, which a client's copy still gliding from the carry is that far and more. */
    private static final double COPY_OFF = 40.0;
    /** The most the coasting guest may move from its place to the hull's middle, in blocks: it moved 0.02. */
    private static final double MOST_COAST_OFF = 0.25;

    /**
     * A guest carried back aboard a vessel round a black hole keeps their place to the hull through the carried frame's coast
     * (rejoin-coast-jump; the LAN look of rejoin-drift-recheck set them down at the deck and 13 blocks off it 10 s later). Where the pull is
     * 0.7 of the guest's thrust, too strong for their dampener to hold a free body against, the guest sits {@link #COAST_OFF} blocks off
     * the hull's middle, idle, dampener on, flown each tick by their own step as a client flies them. One is carried with a vessel whose
     * pose is {@link #COPY_OFF} blocks further out, as a client's copy is while it glides from the carry; one with a vessel not loaded,
     * as on a client just through its login. Both must keep their place to the hull's middle, which falls from the carry by the pull at it,
     * as the ship layer pulls a hull: the coast read the pull at the copy (the guest flung off at up to 10 b/s), and fell by the pull where
     * the guest is (a free fall from the seat, which the tide takes blocks off the hull's).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "carried_frame_coast")
    public static void aCoastingGuestKeepsItsPlaceToTheHullsMiddle(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        Vec3 centre = hole.centre();
        ServerPlayer probe = TestPlayers.survivalInDeepSpace(helper, centre.x, centre.y, centre.z + 10 * hole.edge());
        double accel = Handling.of(probe).acceleration();
        TestPlayers.remove(probe);
        double gm = hole.strength() / (20.0 * 20.0);
        double out = Math.sqrt(gm / (0.7 * accel));
        Vec3 away = null;
        for (Vec3 way : new Vec3[] {new Vec3(0, 0, 1), new Vec3(0, 0, -1), new Vec3(1, 0, 0), new Vec3(-1, 0, 0)}) {
            DustField field = DustField.of(space);
            boolean clear = true;
            for (double d = out - 2 * COAST_OFF; d <= out + COPY_OFF + 4; d += 2) {
                clear &= field == null || field.sample(centre.add(way.scale(d))).density() <= 0.0;
            }
            if (clear) {
                away = way;
                break;
            }
        }
        helper.assertTrue(away != null, "no way out of the black hole free of dust");
        Vec3 way = away;
        Vec3 middle = centre.add(way.scale(out));
        Vec3 seat = middle.subtract(way.scale(COAST_OFF));
        BlockPos copyAt = BlockPos.containing(centre.add(way.scale(out + COPY_OFF)));
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(centre.add(way.scale(out + COPY_OFF * 0.6))), 3, () -> {
            HeldDecks.Deck copy = HeldDecks.build(space, copyAt, 2, new Quaterniond(), (level, top) -> {});
            ServerPlayer seen = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y, seat.z);
            ServerPlayer unloaded = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y, seat.z);
            ServerPlayer[] guests = {seen, unloaded};
            String[] names = {"with the vessel's copy " + COPY_OFF + " blocks out", "with the vessel not loaded"};
            double[] worst = new double[guests.length];
            String facts;
            try {
                double hold = Config.BLACK_HOLE_DAMPENER_HOLD.get() * accel;
                Vec3 pull = BlackHoleGravity.perTickAt(space, seat);
                org.joml.Vector3dc copyMiddle = copy.ship().logicalPose().position();
                Vec3 atCopy = BlackHoleGravity.perTickAt(space, new Vec3(copyMiddle.x(), copyMiddle.y(), copyMiddle.z()));
                Vec3 tide = pull.subtract(BlackHoleGravity.perTickAt(space, middle));
                facts = String.format(Locale.ROOT, "%.1f blocks out from a %s of edge %.1f, thrust %.5f, held up to %.5f: the pull at the seat %.5f, at"
                        + " the copy %.5f, the tide %.5f", out, hole.kindId(), hole.edge(), accel, hold, pull.length(), atCopy.length(), tide.length());
                helper.assertTrue(pull.length() > hold && pull.subtract(atCopy).length() > 1.2 * hold && tide.length() < hold / 2,
                        "the test's places do not show the coast's faults: " + facts);
                // The hull goes out from the hole a little at the carry, to come back about to where it was by the coast's end.
                Vec3 hull = way.scale(BlackHoleGravity.perTickAt(space, middle).length() * ShipFrame.SETTLE_TICKS / 2.0);
                java.util.UUID[] vessels = {copy.ship().getUniqueId(), java.util.UUID.randomUUID()};
                Vec3[] speeds = new Vec3[guests.length];
                for (int g = 0; g < guests.length; g++) {
                    ServerPlayer guest = guests[g];
                    guest.setData(ModAttachments.ENERGY, new EnergyData(50f, guest.getData(ModAttachments.ENERGY).capacity(), false));
                    guest.setData(ModAttachments.FLIGHT_SETTINGS, FlightSettings.DEFAULT.withDampener(true));
                    guest.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
                    guest.setPos(seat.x, seat.y - guest.getBbHeight() / 2.0, seat.z);
                    ShipFrame.carried(guest, vessels[g], hull, middle);
                    speeds[g] = hull;
                }
                // The hull's middle, falling from the carry by the pull at it, as the ship layer pulls a hull: the carry's speed is the first tick's.
                Vec3 hullAt = middle;
                Vec3 hullSpeed = hull;
                Vec3 place = seat.subtract(middle);
                for (int t = 0; t < ShipFrame.SETTLE_TICKS; t++) {
                    if (t > 0) {
                        hullSpeed = hullSpeed.add(BlackHoleGravity.perTickAt(space, hullAt));
                    }
                    hullAt = hullAt.add(hullSpeed);
                    for (int g = 0; g < guests.length; g++) {
                        ServerPlayer guest = guests[g];
                        ShipFrame.tick(guest);
                        helper.assertTrue(ShipFrame.coastFall(guest) != null, "the guest " + names[g] + " does not coast at tick " + t + ": "
                                + ShipFrame.readout(guest));
                        speeds[g] = ThrusterFlight.step(guest, speeds[g], FlightInput.NONE);
                        Vec3 to = guest.getBoundingBox().getCenter().add(speeds[g]);
                        guest.setPos(to.x, to.y - guest.getBbHeight() / 2.0, to.z);
                        worst[g] = Math.max(worst[g], to.subtract(hullAt).distanceTo(place));
                    }
                }
                StringBuilder moved = new StringBuilder(facts);
                for (int g = 0; g < guests.length; g++) {
                    moved.append(String.format(Locale.ROOT, "; the guest %s moved at most %.3f blocks from its place to the hull's middle, going %.3f b/s"
                            + " against it at the end", names[g], worst[g], speeds[g].subtract(hullSpeed).length() * 20));
                }
                facts = moved.toString();
            } finally {
                copy.remove(space);
                for (ServerPlayer guest : guests) {
                    TestPlayers.remove(guest);
                }
            }
            VoidReclaimer.LOGGER.info("Carried coast: {}", facts);
            for (int g = 0; g < guests.length; g++) {
                helper.assertTrue(worst[g] < MOST_COAST_OFF, "the coasting guest " + names[g] + " did not keep its place to the hull: " + facts);
            }
            helper.succeed();
        });
    }

    /**
     * A server teleport keeps a carried guest at the frame's speed only when it leaves them in the frame (`ShipFrame.serverMoved`): within
     * {@code flight.shipFrameRange} of the coast's middle while it coasts. One away from it (an admin /tp, a debug scene's, chorus fruit)
     * leaves the speed as vanilla does, or a guest who does not steer lands at the hull's 12 to 16 b/s (rejoin-drift-cause review).
     */
    @GameTest(template = "empty")
    public static void aTeleportKeepsTheFramesSpeedOnlyInTheFrame(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 734_300.5, 80.0, 0.5);
        try {
            Vec3 middle = player.position();
            Vec3 hull = new Vec3(0.6, 0.0, -0.4);
            ShipFrame.carried(player, java.util.UUID.randomUUID(), hull, middle);
            double range = Config.SHIP_FRAME_RANGE.get();
            player.setPos(middle.add(range - 2.0, 0.0, 0.0));
            player.setDeltaMovement(Vec3.ZERO);
            ShipFrame.serverMoved(player, false, false, false);
            helper.assertTrue(player.getDeltaMovement().equals(hull),
                    "a teleport in the coasting frame left the guest at " + player.getDeltaMovement() + ", not the hull's " + hull);
            player.setPos(middle.add(range + 150.0, 0.0, 0.0));
            player.setDeltaMovement(Vec3.ZERO);
            ShipFrame.serverMoved(player, false, false, false);
            helper.assertTrue(player.getDeltaMovement().lengthSqr() == 0.0,
                    "a teleport out of the frame kept the hull's speed: " + player.getDeltaMovement());
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }
}
