package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.blackhole.BlackHoleOrbits;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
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

    private static String said(Optional<VesselStanding> standing) {
        return standing.map(s -> s.standing().name() + String.format(Locale.ROOT, " at %.2f r", s.depth())).orElse("not counted");
    }

    private static Vec3 middle(HeldDecks.Deck deck) {
        Vector3d at = deck.ship().logicalPose().position();
        return new Vec3(at.x, at.y, at.z);
    }

    private static Vec3 speed(HeldDecks.Deck deck) {
        Vector3d v = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d());
        return new Vec3(v.x, v.y, v.z);
    }

    /** Gives the deck exactly {@code want}, and no turning. */
    private static void setSpeed(HeldDecks.Deck deck, Vec3 want) {
        RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
        Vector3d now = handle.getLinearVelocity(new Vector3d());
        Vector3d turning = handle.getAngularVelocity(new Vector3d());
        handle.addLinearAndAngularVelocity(new Vector3d(want.x - now.x, want.y - now.y, want.z - now.z), turning.negate());
    }

    /** A free deck flying round a black hole, and the chunks forced round it. */
    private static final class Flight {
        final Set<Long> forced = new HashSet<>();
        HeldDecks.Deck deck;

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

        void end(ServerLevel space) {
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
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(from.scale(out * hole.edge())));
        Flight flight = new Flight();
        helper.onEachTick(() -> flight.follow(space));
        // The 3 x 3 inEntityTickingArea forces is the flight's to let go of.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                flight.forced.add(ChunkPos.asLong((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz));
            }
        }
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            flight.deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            double d = middle(flight.deck).distanceTo(hole.centre());
            setSpeed(flight.deck, along.scale(circle * OrbitMath.circularSpeed(hole.strength(), d)));
            test.accept(flight);
        });
    }

    /**
     * A deck on a circle 5 edge radii out is counted in neither for its first seconds, and in orbit once {@code orbitEnterSeconds} of
     * looks have judged it so (n1129d-bh5-hysteresis), at about 5 r.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aDeckOnACircleIsCountedInOrbitAfterItsSeconds(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        withFreeDeck(helper, new Vec3(1, 0, 0), 5, new Vec3(0, 0, 1), 1.0, flight -> {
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
                        helper.succeed();
                    } finally {
                        flight.end(space);
                    }
                });
            });
        });
    }

    /** A deck left still 12 edge radii out (it falls) is counted in neither, even after {@code orbitEnterSeconds}. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aStillDeckIsCountedInNeither(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int enter = Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get();
        withFreeDeck(helper, new Vec3(-1, 0, 0), 12, new Vec3(0, 0, 1), 0.0, flight -> helper.runAfterDelay((enter + 3) * 20, () -> {
            try {
                Optional<VesselStanding> now = standing(space, flight.deck);
                String seen = String.format(Locale.ROOT, "%s, falling at %.2f b/s", said(now), speed(flight.deck).length());
                helper.assertTrue(now.isPresent() && now.get().standing() == VesselStanding.Standing.NONE, "a still deck is not counted in neither: " + seen);
                helper.succeed();
            } finally {
                flight.end(space);
            }
        }));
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
            // Only along its way, slower: it is at the far pass of an ellipse whose closest pass is halfway between edge and inner band.
            Vec3 at = middle(flight.deck);
            Vec3 out = at.subtract(hole.centre());
            double d = out.length();
            Vec3 radial = out.scale(1 / d);
            Vec3 v = speed(flight.deck);
            Vec3 way = v.subtract(radial.scale(v.dot(radial))).normalize();
            double peri = (hole.edge() + hole.innerBand()) / 2;
            double far = Math.sqrt(2 * hole.strength() * peri / (d * (d + peri)));
            setSpeed(flight.deck, way.scale(far));
            helper.runAfterDelay(30, () -> {
                Optional<VesselStanding> soon = standing(space, flight.deck);
                if (soon.isEmpty() || soon.get().standing() != VesselStanding.Standing.ORBIT) {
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
                setSpeed(flight.deck, speed(flight.deck).scale(1.5));
                helper.runAfterDelay((leave + 2) * 20, () -> {
                    try {
                        java.util.List<String> now = TestEventListeners.ORBIT_EVENTS.getOrDefault(name, java.util.List.of());
                        helper.assertTrue(now.equals(java.util.List.of("entered", "left UNBOUND")),
                                "too fast to come round, the deck was told " + now + ", not once in and once out unbound; it is " + said(standing(space, flight.deck)));
                        helper.succeed();
                    } finally {
                        flight.end(space);
                        TestEventListeners.ORBIT_EVENTS.remove(name);
                    }
                });
            });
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
     * is it counted in neither (n1129d-bh5-save-state; an Anchor's first tick after a load can misread, L100).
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
