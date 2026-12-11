package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.blackhole.BlackHoleOrbits;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.gametest.held.AnchorHoldGameTests;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.station.AnchorHold;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Where the server counts a vessel round a real black hole (black holes Phase 5, PR "orbit state", {@code blackhole/BlackHoleOrbits}):
 * a deck on a circle 5 edge radii out is counted in orbit once it has been judged so for {@code orbitEnterSeconds}, and not before; a
 * still deck is counted in neither; a deck its charged Station Anchor holds is counted held; a deck in orbit pushed onto a closest pass
 * inside the inner band is let go after {@code orbitLeaveSeconds}, and not at once; and a held station whose watch is forgotten, as at a
 * load, is never counted falling on its way back to held. The black hole nearest spawn; each deck at its own place round it, so none
 * meets another, and a free deck's chunks follow it as it flies (as a Relay aboard would keep it loaded).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleOrbitGameTests {
    private static final String BATCH = "black_hole_orbits";

    private BlackHoleOrbitGameTests() {}

    private static BlackHoles.Hole hole(GameTestHelper helper, ServerLevel space) {
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    private static Optional<VesselStanding> standing(ServerLevel space, HeldDecks.Deck deck) {
        return VesselStanding.of(space, deck.ship().getUniqueId());
    }

    /** {@code debug orbit watches}' line for the vessel named {@code name}, or every line it gave when none is for it (n1129i-debug-orbit-watches). */
    private static String watchLine(ServerLevel space, String name) {
        java.util.List<String> lines = com.voidreclaimer.debug.OrbitReadout.watches(space, 4096);
        return lines.stream().filter(line -> line.startsWith(name + ": ")).findFirst().orElse("no line for it in " + String.join(" / ", lines));
    }

    private static String said(Optional<VesselStanding> standing) {
        return standing.map(s -> s.standing().name() + String.format(Locale.ROOT, " at %.2f r", s.depth())).orElse("not counted");
    }

    private static Vec3 middle(HeldDecks.Deck deck) {
        Vector3d at = deck.ship().logicalPose().position();
        return new Vec3(at.x, at.y, at.z);
    }

    private static Vec3 speed(HeldDecks.Deck deck) {
        return deck.speed();
    }

    /** Gives the deck exactly {@code want}, and no turning. */
    private static void setSpeed(HeldDecks.Deck deck, Vec3 want) {
        RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
        Vector3d now = handle.getLinearVelocity(new Vector3d());
        Vector3d turning = handle.getAngularVelocity(new Vector3d());
        handle.addLinearAndAngularVelocity(new Vector3d(want.x - now.x, want.y - now.y, want.z - now.z), turning.negate());
    }

    /** A free deck flying round a black hole, and the chunks forced round it. */
    public static final class Flight {
        final Set<Long> forced = new HashSet<>();
        HeldDecks.Deck deck;

        /** The deck, once it is built. */
        public HeldDecks.Deck deck() {
            return deck;
        }

        /** Keeps the 3 x 3 chunks round the deck's middle forced, and lets go of any other this flight forced. */
        void follow(ServerLevel space) {
            if (deck == null || deck.ship().isRemoved()) {
                return;
            }
            ChunkPos at = new ChunkPos(BlockPos.containing(middle(deck)));
            Set<Long> wanted = new HashSet<>();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    wanted.add(ChunkPos.asLong(at.x + dx, at.z + dz));
                }
            }
            for (long chunk : wanted) {
                if (forced.add(chunk)) {
                    space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true);
                }
            }
            forced.removeIf(chunk -> {
                if (wanted.contains(chunk)) {
                    return false;
                }
                space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
                return true;
            });
        }

        /** Lets go of the chunks this flight forced and removes the deck. */
        public void end(ServerLevel space) {
            for (long chunk : forced) {
                space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            }
            forced.clear();
            if (deck != null && !deck.ship().isRemoved()) {
                deck.remove(space);
            }
        }
    }

    /**
     * A free 5 x 5 deck {@code out} edge radii from the black hole's middle along {@code from} (a unit vector in the level's plane), given
     * a circle's speed there along {@code along} times {@code circle} as it is built; its chunks follow it each tick. {@code test} runs at
     * once, with the flight.
     */
    private static void withFreeDeck(GameTestHelper helper, Vec3 from, double out, Vec3 along, double circle, Consumer<Flight> test) {
        withFreeDeck(helper, hole(helper, TestPlayers.deepSpace(helper)), from, out, along, circle, (level, top) -> {}, test);
    }

    /**
     * {@link #withFreeDeck(GameTestHelper, Vec3, double, Vec3, double, Consumer)} round {@code hole}, with {@code onDeck} setting blocks on
     * the deck as it is built (a Helm, for a test that seats a pilot aboard).
     */
    public static void withFreeDeck(GameTestHelper helper, BlackHoles.Hole hole, Vec3 from, double out, Vec3 along, double circle,
            BiConsumer<ServerLevel, BlockPos> onDeck, Consumer<Flight> test) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = BlockPos.containing(hole.centre().add(from.scale(out * hole.edge())));
        Flight flight = new Flight();
        helper.onEachTick(() -> flight.follow(space));
        // The 3 x 3 inEntityTickingArea forces is the flight's to let go of.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                flight.forced.add(ChunkPos.asLong((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz));
            }
        }
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            flight.deck = HeldDecks.build(space, pos, 2, new Quaterniond(), onDeck);
            double d = middle(flight.deck).distanceTo(hole.centre());
            setSpeed(flight.deck, along.scale(circle * OrbitMath.circularSpeed(hole.strength(), d)));
            test.accept(flight);
        });
    }

    /**
     * A deck on a circle 5 edge radii out is not counted at all until the look after the one that first saw it, in neither for its first
     * seconds, and in orbit once {@code orbitEnterSeconds} of looks have judged it so (n1129d-bh5-hysteresis), at about 5 r.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aDeckOnACircleIsCountedInOrbitAfterItsSeconds(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        // Looks come at the end of each server tick whose count is a multiple of 20, after the GameTests' own tick.
        long[] firstLook = {Long.MAX_VALUE};
        String[] tooSoon = new String[1];
        HeldDecks.Deck[] watched = new HeldDecks.Deck[1];
        helper.onEachTick(() -> {
            long tick = space.getServer().getTickCount();
            if (tooSoon[0] == null && watched[0] != null && tick <= firstLook[0] + 20 && standing(space, watched[0]).isPresent()) {
                tooSoon[0] = said(standing(space, watched[0])) + " at server tick " + tick + ", the first look at " + firstLook[0];
            }
        });
        withFreeDeck(helper, new Vec3(1, 0, 0), 5, new Vec3(0, 0, 1), 1.0, flight -> {
            long built = space.getServer().getTickCount();
            firstLook[0] = (built + 19) / 20 * 20;
            watched[0] = flight.deck;
            // Its first look is skipped and the next ones judge it: three seconds in, it has not had enough of them.
            helper.runAfterDelay(60, () -> {
                Optional<VesselStanding> early = standing(space, flight.deck);
                if (early.isEmpty() || early.get().standing() != VesselStanding.Standing.NONE) {
                    flight.end(space);
                    helper.fail("three seconds on a circle, it should be judged and not yet counted in orbit, but is " + said(early));
                    return;
                }
                helper.runAfterDelay((enter + 2) * 20 - 60 + 10, () -> {
                    try {
                        Optional<VesselStanding> now = standing(space, flight.deck);
                        String seen = String.format(Locale.ROOT, "%s, %.1f b/s, %s", said(now), speed(flight.deck).length(), flight.deck.ship().getUniqueId());
                        VoidReclaimer.LOGGER.info("ORBIT standing circle: {}", seen);
                        helper.assertTrue(now.isPresent() && now.get().standing() == VesselStanding.Standing.ORBIT,
                                "a deck on a circle is not counted in orbit after " + enter + " s of looks: " + seen);
                        helper.assertTrue(Math.abs(now.get().depth() - 5) < 0.5, "it is counted at the wrong depth: " + seen);
                        long round = hole(helper, space).spot().key();
                        helper.assertTrue(now.get().hole() == round, "it is counted round black hole " + now.get().hole() + ", not " + round);
                        helper.assertTrue(tooSoon[0] == null, "it was counted on the look that first saw it: " + tooSoon[0]);
                        helper.succeed();
                    } finally {
                        flight.end(space);
                    }
                });
            });
        });
    }

    /** A deck left still 12 edge radii out (it falls) is counted in neither, at every tick, even after {@code orbitEnterSeconds}. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aStillDeckIsCountedInNeither(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        String[] wrong = new String[1];
        HeldDecks.Deck[] still = new HeldDecks.Deck[1];
        helper.onEachTick(() -> {
            if (wrong[0] == null && still[0] != null && !still[0].ship().isRemoved()) {
                Optional<VesselStanding> now = standing(space, still[0]);
                if (now.isPresent() && now.get().standing() != VesselStanding.Standing.NONE) {
                    wrong[0] = said(now) + " at tick " + space.getGameTime();
                }
            }
        });
        withFreeDeck(helper, new Vec3(-1, 0, 0), 12, new Vec3(0, 0, 1), 0.0, flight -> {
            still[0] = flight.deck;
            helper.runAfterDelay((enter + 3) * 20, () -> {
                try {
                    Optional<VesselStanding> now = standing(space, flight.deck);
                    String seen = String.format(Locale.ROOT, "%s, falling at %.2f b/s", said(now), speed(flight.deck).length());
                    helper.assertTrue(wrong[0] == null, "a still deck was counted " + wrong[0]);
                    helper.assertTrue(now.isPresent() && now.get().standing() == VesselStanding.Standing.NONE, "a still deck is not counted in neither: " + seen);
                    helper.succeed();
                } finally {
                    flight.end(space);
                }
            });
        });
    }

    /**
     * A deck in orbit, pushed onto a closest pass halfway between the edge and the inner band, is let go only after
     * {@code orbitLeaveSeconds} of looks: still counted in orbit a second and a half on, in neither once they have passed.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = BATCH)
    public static void aDeckPushedIntoTheInnerBandLeavesOrbitAfterItsSeconds(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        int leave = Config.BLACK_HOLE_ORBIT_LEAVE_SECONDS.get();
        withFreeDeck(helper, new Vec3(-1, 0, 0), 5, new Vec3(0, 0, -1), 1.0, flight -> helper.runAfterDelay((enter + 2) * 20 + 10, () -> {
            Optional<VesselStanding> before = standing(space, flight.deck);
            if (before.isEmpty() || before.get().standing() != VesselStanding.Standing.ORBIT) {
                flight.end(space);
                helper.fail("the circling deck was never counted in orbit: " + said(before));
                return;
            }
            // Halfway between edge and inner band.
            double peri = (hole.edge() + hole.innerBand()) / 2;
            pushOntoClosestPass(hole, flight.deck, peri);
            // Twenty ticks on, exactly one look has judged it pushed: still in orbit, unless one look is all it takes to leave.
            helper.runAfterDelay(20, () -> {
                Optional<VesselStanding> soon = standing(space, flight.deck);
                if (leave >= 2 && (soon.isEmpty() || soon.get().standing() != VesselStanding.Standing.ORBIT)) {
                    flight.end(space);
                    helper.fail("pushed into the inner band, it was let go before " + leave + " s of looks: " + said(soon));
                    return;
                }
                helper.runAfterDelay((leave + 1) * 20, () -> {
                    try {
                        Optional<VesselStanding> now = standing(space, flight.deck);
                        String seen = String.format(Locale.ROOT, "%s, closest pass aimed at %.1f (edge %.1f, inner band %.1f)", said(now), peri, hole.edge(), hole.innerBand());
                        VoidReclaimer.LOGGER.info("ORBIT standing pushed: {}", seen);
                        helper.assertTrue(now.isPresent() && now.get().standing() == VesselStanding.Standing.NONE,
                                "pushed into the inner band, it is still counted in orbit after " + leave + " s of looks: " + seen);
                        helper.succeed();
                    } finally {
                        flight.end(space);
                    }
                });
            });
        }));
    }

    /**
     * A deck in orbit is told it came in once (ShipEnteredOrbitEvent); sped up to half again a circle's speed, too fast to come round, it is
     * told once that it left, not bound (ShipLeftOrbitEvent), after {@code orbitLeaveSeconds}. Its own batch: it flies where the others do.
     * {@code debug orbit watches} says each time what it was last told (n1129i-debug-orbit-watches).
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "black_hole_orbit_events")
    public static void aDeckInOrbitIsToldOnceInAndOnceOutUnbound(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        int leave = Config.BLACK_HOLE_ORBIT_LEAVE_SECONDS.get();
        String name = "vr_test_orbit_events";
        TestEventListeners.ORBIT_EVENTS.remove(name);
        withFreeDeck(helper, new Vec3(1, 0, 0), 5, new Vec3(0, 0, 1), 1.0, flight -> {
            flight.deck.ship().setName(name);
            helper.runAfterDelay((enter + 2) * 20 + 10, () -> {
                java.util.List<String> told = TestEventListeners.ORBIT_EVENTS.getOrDefault(name, java.util.List.of());
                if (!told.equals(java.util.List.of("entered"))) {
                    flight.end(space);
                    helper.fail("in orbit, the deck was told " + told + ", not once that it entered; it is " + said(standing(space, flight.deck)));
                    return;
                }
                String in = watchLine(space, name);
                if (!in.contains(": counted in orbit, ") || !in.contains("; last told it came into orbit ")) {
                    flight.end(space);
                    helper.fail("debug orbit watches did not say the deck in orbit was last told it came in: " + in);
                    return;
                }
                setSpeed(flight.deck, speed(flight.deck).scale(1.5));
                helper.runAfterDelay((leave + 2) * 20, () -> {
                    try {
                        java.util.List<String> now = TestEventListeners.ORBIT_EVENTS.getOrDefault(name, java.util.List.of());
                        helper.assertTrue(now.equals(java.util.List.of("entered", "left UNBOUND")),
                                "too fast to come round, the deck was told " + now + ", not once in and once out unbound; it is " + said(standing(space, flight.deck)));
                        String out = watchLine(space, name);
                        helper.assertTrue(out.contains(": counted in neither, ") && out.contains("; last told it left orbit (UNBOUND) "),
                                "debug orbit watches did not say the deck gone out unbound was last told it left so: " + out);
                        helper.succeed();
                    } finally {
                        flight.end(space);
                        TestEventListeners.ORBIT_EVENTS.remove(name);
                    }
                });
            });
        });
    }

    /**
     * A deck in orbit that is removed is told once that it left, as removed, at the next look (its watch let go of, not judged): the
     * promise of one left for each entered holds for a vessel that is gone. Its own batch: it flies where the events test does.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "black_hole_orbit_removed")
    public static void aDeckInOrbitThatIsRemovedIsToldItLeftRemoved(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        String name = "vr_test_orbit_removed";
        TestEventListeners.ORBIT_EVENTS.remove(name);
        withFreeDeck(helper, new Vec3(1, 0, 0), 5, new Vec3(0, 0, 1), 1.0, flight -> {
            flight.deck.ship().setName(name);
            boolean[] once = new boolean[2];
            helper.runAfterDelay((enter + 2) * 20 + 10, () -> {
                if (once[0]) {
                    return;
                }
                once[0] = true;
                java.util.List<String> told = TestEventListeners.ORBIT_EVENTS.getOrDefault(name, java.util.List.of());
                flight.end(space);
                if (!told.equals(java.util.List.of("entered"))) {
                    helper.fail("in orbit, the deck was told " + told + ", not once that it entered");
                    return;
                }
                helper.runAfterDelay(45, () -> {
                    if (once[1]) {
                        return;
                    }
                    once[1] = true;
                    try {
                        java.util.List<String> now = TestEventListeners.ORBIT_EVENTS.getOrDefault(name, java.util.List.of());
                        helper.assertTrue(now.equals(java.util.List.of("entered", "left REMOVED")), "removed in orbit, the deck was told " + now
                                + ", not once in and once out removed");
                        helper.succeed();
                    } finally {
                        TestEventListeners.ORBIT_EVENTS.remove(name);
                    }
                });
            });
        });
    }

    /**
     * Slows {@code deck} along its way only, from wherever it is, onto the far pass of an ellipse whose closest pass is {@code peri} blocks
     * from the black hole's middle.
     */
    private static void pushOntoClosestPass(BlackHoles.Hole hole, HeldDecks.Deck deck, double peri) {
        Vec3 out = middle(deck).subtract(hole.centre());
        double d = out.length();
        Vec3 radial = out.scale(1 / d);
        Vec3 v = speed(deck);
        Vec3 way = v.subtract(radial.scale(v.dot(radial))).normalize();
        setSpeed(deck, way.scale(Math.sqrt(2 * hole.strength() * peri / (d * (d + peri)))));
    }

    /**
     * A deck in orbit pushed onto a closest pass under the edge is let go at the next look, before {@code orbitLeaveSeconds} of looks
     * have passed: it is falling in.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aDeckPushedUnderTheEdgeLeavesOrbitAtOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        withFreeDeck(helper, new Vec3(0, 0, 1), 5, new Vec3(-1, 0, 0), 1.0, flight -> helper.runAfterDelay((enter + 2) * 20 + 10, () -> {
            Optional<VesselStanding> before = standing(space, flight.deck);
            if (before.isEmpty() || before.get().standing() != VesselStanding.Standing.ORBIT) {
                flight.end(space);
                helper.fail("the circling deck was never counted in orbit: " + said(before));
                return;
            }
            pushOntoClosestPass(hole, flight.deck, hole.edge() / 2);
            // Twenty ticks on, exactly one look has judged it pushed.
            helper.runAfterDelay(20, () -> {
                try {
                    Optional<VesselStanding> now = standing(space, flight.deck);
                    String seen = String.format(Locale.ROOT, "%s, closest pass aimed at %.1f (edge %.1f)", said(now), hole.edge() / 2, hole.edge());
                    VoidReclaimer.LOGGER.info("ORBIT standing under the edge: {}", seen);
                    helper.assertTrue(now.isPresent() && now.get().standing() == VesselStanding.Standing.NONE,
                            "pushed onto a closest pass under the edge, it is still counted in orbit a look later: " + seen);
                    helper.succeed();
                } finally {
                    flight.end(space);
                }
            });
        }));
    }

    /**
     * A deck three quarters of the reach out, bound but on an ellipse whose far pass lies past the reach, is never counted in orbit, at
     * any tick (n1129d-bh5-reach), though it is judged.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aDeckWhoseFarPassLeavesTheReachIsNeverCountedInOrbit(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        String[] wrong = new String[1];
        HeldDecks.Deck[] far = new HeldDecks.Deck[1];
        helper.onEachTick(() -> {
            if (wrong[0] == null && far[0] != null && !far[0].ship().isRemoved()) {
                Optional<VesselStanding> now = standing(space, far[0]);
                if (now.isPresent() && now.get().standing() == VesselStanding.Standing.ORBIT) {
                    wrong[0] = said(now) + " at tick " + space.getGameTime();
                }
            }
        });
        double out = 0.75 * hole.reach() / hole.edge();
        // At its closest pass: the speed of an ellipse reaching out to 1.3 times the reach.
        double ratio = 1.3 / 0.75;
        withFreeDeck(helper, new Vec3(0, 0, -1), out, new Vec3(1, 0, 0), Math.sqrt(2 * ratio / (1 + ratio)), flight -> {
            far[0] = flight.deck;
            helper.runAfterDelay((enter + 3) * 20, () -> {
                try {
                    Optional<VesselStanding> now = standing(space, flight.deck);
                    String seen = String.format(Locale.ROOT, "%s, %.1f of the reach's %.1f blocks out, %.2f b/s", said(now),
                            middle(flight.deck).distanceTo(hole.centre()), hole.reach(), speed(flight.deck).length());
                    VoidReclaimer.LOGGER.info("ORBIT standing past the reach: {}", seen);
                    helper.assertTrue(wrong[0] == null, "a deck whose far pass leaves the reach was counted " + wrong[0]);
                    helper.assertTrue(now.isPresent() && now.get().standing() == VesselStanding.Standing.NONE, "it is not counted in neither: " + seen);
                    helper.succeed();
                } finally {
                    flight.end(space);
                }
            });
        });
    }

    /**
     * A station whose Anchor holds it at every look but never pays a whole stop (its empty reserve fed one FE more than its upkeep each
     * tick, after the level's tick and before the look) is never counted held (n1129d-bh5-held-partial). It is judged once a look has been
     * made since its stops were first seen to run short, a second (20 ticks) after: before that its Anchor has made no stop yet, or one the
     * first feed paid for, so a look then counts it held rightly, and that standing stands until the next look, up to 19 ticks. Two verify
     * runs read such a standing: one judging from the tick its stops ran short (2026-11-29, game tick 3301), one from the tick after
     * (2026-11-30, game tick 3302, its third fed tick).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aStationWhoseStopsRunShortIsNeverCountedHeld(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(new Vec3(1, 0, -1).normalize().scale(5 * hole.edge())));
        String[] wrong = new String[1];
        int[] checks = new int[3];
        // The game tick its stops were first seen to run short, or Long.MAX_VALUE before.
        long[] shortAt = {Long.MAX_VALUE};
        HeldDecks.Deck[] fed = new HeldDecks.Deck[1];
        StationAnchorBlockEntity[] feeding = new StationAnchorBlockEntity[1];
        // It falls a few chunks in: its forced chunks follow it, or it is unloaded.
        Flight flight = new Flight();
        helper.onEachTick(() -> flight.follow(space));
        helper.onEachTick(() -> {
            if (feeding[0] == null || fed[0] == null || fed[0].ship().isRemoved()) {
                return;
            }
            feeding[0].energy().receiveEnergy(feeding[0].stationUpkeep() + 1, false);
            checks[0]++;
            if (feeding[0].holds()) {
                checks[1]++;
            }
            Optional<VesselStanding> now = standing(space, fed[0]);
            if (shortAt[0] != Long.MAX_VALUE && space.getGameTime() - shortAt[0] >= 20 && now.isPresent()) {
                checks[2]++;
                if (wrong[0] == null && now.get().standing() == VesselStanding.Standing.HELD) {
                    wrong[0] = said(now) + " at tick " + space.getGameTime() + ", its stops first seen short at tick " + shortAt[0];
                }
            }
            if (shortAt[0] == Long.MAX_VALUE && !AnchorHold.paidInFull(space, fed[0].ship())) {
                shortAt[0] = space.getGameTime();
            }
        });
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            fed[0] = deck;
            feeding[0] = anchor;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    flight.forced.add(ChunkPos.asLong((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz));
                }
            }
            flight.deck = deck;
            boolean[] once = new boolean[1];
            helper.runAfterDelay(80, () -> {
                // Scheduled from inside a scheduled step, it can be run twice (the gametest skill, "Writing GameTests"): once is enough.
                if (once[0]) {
                    return;
                }
                once[0] = true;
                try {
                    boolean inFull = AnchorHold.paidInFull(space, deck.ship());
                    String seen = String.format(Locale.ROOT, "it held at %d of %d checks, was counted at %d from a second after running short, %d FE for stops in the last second, paid in full: %s, %.1f r out",
                            checks[1], checks[0], checks[2], AnchorHold.paidForStops(space, deck.ship()), inFull, middle(deck).distanceTo(hole.centre()) / hole.edge());
                    VoidReclaimer.LOGGER.info("ORBIT standing short: {}", seen);
                    helper.assertTrue(wrong[0] == null, "a station whose stops ran short was counted " + wrong[0] + "; " + seen);
                    helper.assertTrue(!inFull, "its stops did not run short: " + seen);
                    helper.assertTrue(checks[0] > 60, "it was fed for too few ticks: " + seen);
                    helper.assertTrue(checks[2] > 40, "it was judged too few times once its stops ran short: " + seen);
                    helper.succeed();
                } finally {
                    // Fed no more: its Anchor's plot goes with the deck.
                    feeding[0] = null;
                    flight.end(space);
                }
            });
        });
    }

    /**
     * A vessel loaded again between two looks (its watch kept) is taken as just arrived: the next look says nothing new of it, and the one
     * after judges it again. A still deck 12 edge radii out falls, so each judged look moves its depth.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aDeckLoadedAgainBetweenTwoLooksIsNotJudgedOnTheNext(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        HeldDecks.Deck[] still = new HeldDecks.Deck[1];
        Flight[] flying = new Flight[1];
        long[] at = new long[2];
        double[] depth = new double[2];
        int[] phase = new int[1];
        helper.onEachTick(() -> {
            if (still[0] == null || still[0].ship().isRemoved() || phase[0] > 2) {
                return;
            }
            long tick = space.getServer().getTickCount();
            Optional<VesselStanding> now = standing(space, still[0]);
            if (phase[0] == 0 && now.isPresent() && tick % 20 == 5 && helper.getTick() > 80) {
                // Five ticks after a look: the next is 15 ticks away.
                depth[0] = now.get().depth();
                BlackHoleOrbits.missedATick(space, still[0].ship().getUniqueId());
                at[0] = tick + 16;
                at[1] = tick + 36;
                phase[0] = 1;
            } else if (phase[0] == 1 && tick == at[0]) {
                depth[1] = now.map(VesselStanding::depth).orElse(Double.NaN);
                phase[0] = 2;
            } else if (phase[0] == 2 && tick == at[1]) {
                phase[0] = 3;
                double again = now.map(VesselStanding::depth).orElse(Double.NaN);
                try {
                    String seen = String.format(Locale.ROOT, "depth %.4f r before, %.4f r after the look that took it as arrived, %.4f r after the next", depth[0], depth[1], again);
                    VoidReclaimer.LOGGER.info("ORBIT standing loaded again: {}", seen);
                    helper.assertTrue(depth[1] == depth[0], "loaded again between two looks, it was judged on the next: " + seen);
                    helper.assertTrue(Math.abs(again - depth[1]) > 1e-4, "it was not judged again on the look after: " + seen);
                    helper.succeed();
                } finally {
                    flying[0].end(space);
                }
            }
        });
        withFreeDeck(helper, new Vec3(-1, 0, 1).normalize(), 12, new Vec3(1, 0, 1).normalize(), 0.0, flight -> {
            flying[0] = flight;
            still[0] = flight.deck;
        });
    }

    /** A station its charged Anchor holds 8 edge radii out is counted held (n1129d-bh5-who-counts). */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aStationItsAnchorHoldsIsCountedHeld(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, -8 * hole.edge()));
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(70, () -> {
                try {
                    Optional<VesselStanding> now = standing(space, deck);
                    helper.assertTrue(anchor.holds(), "the Anchor does not hold");
                    helper.assertTrue(now.isPresent() && now.get().standing() == VesselStanding.Standing.HELD, "a held station is not counted held: " + said(now));
                    helper.succeed();
                } finally {
                    deck.remove(space);
                }
            });
        });
    }

    /**
     * A held station whose watch is forgotten, as at a load, is not counted for its first look and then counted held: at no tick between
     * is it counted in neither (n1129d-bh5-save-state; an Anchor's first tick after a load could misread before L100's load grace).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aHeldStationForgottenAsAtALoadIsNeverCountedFalling(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, 8 * hole.edge()));
        String[] wrong = new String[1];
        boolean[] watching = new boolean[1];
        HeldDecks.Deck[] held = new HeldDecks.Deck[1];
        helper.onEachTick(() -> {
            if (watching[0] && wrong[0] == null && held[0] != null) {
                Optional<VesselStanding> now = standing(space, held[0]);
                if (now.isPresent() && now.get().standing() != VesselStanding.Standing.HELD) {
                    wrong[0] = said(now) + " at tick " + space.getGameTime();
                }
            }
        });
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(70, () -> {
                Optional<VesselStanding> before = standing(space, deck);
                if (before.isEmpty() || before.get().standing() != VesselStanding.Standing.HELD) {
                    deck.remove(space);
                    helper.fail("the held station was never counted held: " + said(before));
                    return;
                }
                BlackHoleOrbits.forget(space, deck.ship().getUniqueId());
                held[0] = deck;
                watching[0] = true;
                helper.runAfterDelay(60, () -> {
                    try {
                        Optional<VesselStanding> now = standing(space, deck);
                        helper.assertTrue(wrong[0] == null, "forgotten as at a load, the held station was counted " + wrong[0]);
                        helper.assertTrue(now.isPresent() && now.get().standing() == VesselStanding.Standing.HELD, "it was not counted held again: " + said(now));
                        helper.succeed();
                    } finally {
                        deck.remove(space);
                    }
                });
            });
        });
    }
}
