package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.body.CrashRules;
import com.voidreclaimer.debug.CrashTrace;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.ShipCrash;
import com.voidreclaimer.ship.motion.ShipSpeedLimit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Fast ships' crashes ({@code ship/ShipCrash}): the owner's answer of 2026-11-05, a hit over 150 blocks a second breaks more than 32 blocks,
 * and a bounce breaks no more than a dead stop. A 9 by 9 iron deck flown flat into a 9 by 9 glass plate: glass is the weakest, so the glass
 * broken is the hit's count of blocks, 32 up to 150 and 42 at 200.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipCrashGameTests {
    private static volatile Integer mostBefore;
    private static volatile Double pastBefore;
    private static volatile Double safeBefore;
    private static volatile Boolean breaksBefore;

    private ShipCrashGameTests() {}

    /**
     * The sweep's setup, then crashes on with the owner's numbers, whatever an older config file says. For a test in a batch that
     * puts them back after it with {@link #afterCrashes}: {@code ship_crash_fast}, {@code ship_crash_off}, or {@code CCPeripheralGameTests}'
     * {@code cc_ship_crash}.
     */
    public static void setup() {
        // Read before the sweep's setup turns breaking off, or breaksBefore is always false.
        if (mostBefore == null) {
            mostBefore = Config.CRASH_MOST_BLOCKS.get();
            pastBefore = Config.CRASH_MORE_PAST.get();
            safeBefore = Config.CRASH_SAFE_SPEED.get();
            breaksBefore = Config.CRASH_BREAKS_BLOCKS.get();
        }
        ShipSpeedLimitGameTests.sweepSetup();
        Config.CRASH_BREAKS_BLOCKS.set(true);
        Config.CRASH_MOST_BLOCKS.set(32);
        Config.CRASH_MORE_PAST.set(150.0);
        Config.CRASH_SAFE_SPEED.set(5.0);
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_crash_fast")
    public static void afterCrashes(ServerLevel level) {
        if (mostBefore != null) {
            Config.CRASH_MOST_BLOCKS.set(mostBefore);
            Config.CRASH_MORE_PAST.set(pastBefore);
            Config.CRASH_SAFE_SPEED.set(safeBefore);
            Config.CRASH_BREAKS_BLOCKS.set(breaksBefore);
        }
        ShipSpeedLimitGameTests.sweepRestore();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_crash_off")
    public static void afterCrashesOff(ServerLevel level) {
        afterCrashes(level);
    }

    /** At the limit, 200, a hit breaks 42 blocks: a third more than 32. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aShipHitAt200BreaksMoreThan32Blocks(GameTestHelper helper) {
        setup();
        crash(helper, new BlockPos(5_000, 200, 4_600), null, "a dead stop at 200");
    }

    /** With a full bounce the deck's speed changes by 400, but it closed at 200: it breaks what a dead stop would, 42, not 85. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aBounceBreaksNoMoreThanADeadStop(GameTestHelper helper) {
        setup();
        crash(helper, new BlockPos(5_000, 200, 4_800), TestEventListeners.BOUNCE, "a full bounce at 200");
    }

    /**
     * Crashes switched off and on again: a ship that stopped meanwhile is not taken for one that has just hit something, at the speed it
     * had before they went off. A deck flies at 60, crashes go off, it stops beside a glass wall, crashes come back on: nothing breaks.
     * Its batch is its own: crashes are off everywhere for those four ticks, and beside it in {@code ship_crash_fast} a deck that met its
     * wall then broke and wore nothing (three tests failed so in one verify run, 2026-11-19, and passed run alone).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_off")
    public static void aSpeedFromBeforeCrashesWentOffIsNotAHit(GameTestHelper helper) {
        setup();
        BlockPos pos = new BlockPos(5_000, 200, 5_000);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(40, 8, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(10, () -> {
                ShipSpeed.set(deck.ship(), new Vec3(60, 0, 0));
                helper.runAfterDelay(5, () -> {
                    Config.CRASH_BREAKS_BLOCKS.set(false);
                    helper.runAfterDelay(2, () -> {
                        ShipSpeed.set(deck.ship(), Vec3.ZERO);
                        helper.runAfterDelay(2, () -> {
                            // A glass wall along the deck's leading edge, where a hit at its old speed would look.
                            Vec3 middle = deck.world(deck.local(0, -0.5, 0));
                            java.util.List<BlockPos> wall = new java.util.ArrayList<>();
                            for (int dz = -4; dz <= 4; dz++) {
                                BlockPos at = BlockPos.containing(middle.add(5.0, 0, dz));
                                space.setBlock(at, Blocks.GLASS.defaultBlockState(), 2);
                                wall.add(at);
                            }
                            Config.CRASH_BREAKS_BLOCKS.set(true);
                            helper.runAfterDelay(5, () -> {
                                long broken = wall.stream().filter(at -> !space.getBlockState(at).is(Blocks.GLASS)).count();
                                String facts = String.format(Locale.ROOT, "%d of 9 glass broke, the deck going %.2f", broken,
                                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship()).getLinearVelocity(new org.joml.Vector3d()).length());
                                VoidReclaimer.LOGGER.info("SHIPCRASH crashes back on: {}", facts);
                                if (!deck.ship().isRemoved()) {
                                    deck.remove(space);
                                }
                                helper.assertTrue(broken == 0, "a speed from before crashes went off was taken for a hit: " + facts);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A speed set on purpose ({@code ShipCrash.forget}, as the orbit catch-up does when it puts a vessel back on its orbit, black holes
     * Phase 5) is not read as a hit: two decks at rest in open space are set going at 30 in the same tick, and the crash check traces the
     * change for the one it was not told of, not for the one it forgot.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_crash_fast")
    public static void aSpeedSetOnPurposeIsNotReadAsAHit(GameTestHelper helper) {
        setup();
        BlockPos pos = new BlockPos(5_000, 200, 7_200);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(40, 8, 30))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck told = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck forgot = HeldDecks.build(space, pos.offset(0, 0, 20), 4, new Quaterniond(), (level, top) -> {});
            long[] at = new long[1];
            helper.runAfterDelay(10, () -> {
                ShipSpeed.set(told.ship(), new Vec3(30, 0, 0));
                ShipSpeed.set(forgot.ship(), new Vec3(30, 0, 0));
                ShipCrash.forget(forgot.ship().getUniqueId());
                at[0] = space.getGameTime();
                helper.runAfterDelay(3, () -> {
                    try {
                        CrashTrace toldTrace = ShipCrash.trace(told.ship());
                        CrashTrace forgotTrace = ShipCrash.trace(forgot.ship());
                        // The change shows in the tick it is set or, if Sable takes it in its next step, the one after: either counts.
                        helper.assertTrue(toldTrace != null && toldTrace.ticks().stream().anyMatch(tick -> tick.tick - at[0] <= 1 && tick.speed > 25),
                                "the crash check did not trace the deck set going at 30 that it was not told of: "
                                + (toldTrace == null ? "no trace" : toldTrace.ticks().stream().map(tick -> (tick.tick - at[0]) + ":" + tick.speed).toList()));
                        VoidReclaimer.LOGGER.info("SHIPCRASH a speed set on purpose: the change shows {} ticks after it is set", toldTrace.ticks().stream()
                                .filter(tick -> tick.speed > 25).map(tick -> tick.tick - at[0]).toList());
                        helper.assertTrue(forgotTrace == null || forgotTrace.ticks().stream().noneMatch(tick -> tick.tick >= at[0] && tick.tick - at[0] <= 1),
                                "the crash check read a speed set on purpose as a change: " + (forgotTrace == null ? "" : forgotTrace.ticks().stream()
                                        .map(tick -> (tick.tick - at[0]) + ":" + tick.speed).toList()));
                    } finally {
                        told.remove(space);
                        forgot.remove(space);
                    }
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The owner's rule of 2026-11-06, "real stop only": a deck at rest against a glass wall thrusts away from it at 30. Its speed changed by
     * 30 all at once, back toward the wall, but it never closed on the wall: nothing breaks.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aShipSpeedingAwayFromABlockBreaksNothing(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 5_200), new Quaterniond(), 0, (space, deck, wall) -> {
            ShipSpeed.set(deck.ship(), new Vec3(-30, 0, 0));
            helper.runAfterDelay(5, () -> end(helper, space, deck, wall, "speeding away at 30", false));
        });
    }

    /**
     * "Real stop only": a deck brakes hard, a tick at a time, from 24 to 7, 2.5 and 0, and stops short of a glass wall two blocks off. The
     * change from 24 to 7 comes under a block from the wall, but the deck goes on toward it: nothing breaks. The last steps are under the
     * safe speed. Each step must come a tick after the last, or the deck flies further than planned and the test says so.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aShipBrakingShortOfAWallBreaksNothing(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 5_400), new Quaterniond(), 2,
                (space, deck, wall) -> brake(helper, space, deck, wall, new double[] {24, 7, 2.5, 0}, 0, space.getGameTime()));
    }

    /**
     * A touch, not only a stop (i150): a deck going 24 and stopped dead in a tick, 0.8 short of a glass wall two blocks off, lost all its
     * speed toward the wall but never touched it. The quarter rule alone counted that as a crash; nothing breaks.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aShipStoppedDeadShortOfAWallBreaksNothing(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 6_800), new Quaterniond(), 2,
                (space, deck, wall) -> brake(helper, space, deck, wall, new double[] {24, 0}, 0, space.getGameTime()));
    }

    /** Sets the deck going at {@code speeds[step]}, the next a tick later, a new task each time; then waits and looks. */
    private static void brake(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, List<BlockPos> wall, double[] speeds, int step,
            long start) {
        VoidReclaimer.LOGGER.info(String.format(Locale.ROOT, "SHIPCRASH braking, step %d: going %.2f, %.3f short of the wall", step,
                speed(deck), gap(deck, wall)));
        helper.assertTrue(space.getGameTime() == start + step, "the braking skipped a tick: step " + step + " came at tick "
                + (space.getGameTime() - start) + ", so the deck flew further than planned");
        if (step == speeds.length) {
            helper.runAfterDelay(5, () -> end(helper, space, deck, wall, "braking short of a wall", false));
            return;
        }
        ShipSpeed.set(deck.ship(), new Vec3(speeds[step], 0, 0));
        helper.runAfterDelay(1, () -> brake(helper, space, deck, wall, speeds, step + 1, start));
    }

    /** "Real stop only" still counts a slow crash: a deck flown at 12 into a glass wall a block off breaks some of it. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aSlowRealCrashStillBreaks(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 5_600), new Quaterniond(), 1, (space, deck, wall) -> {
            ShipSpeed.set(deck.ship(), new Vec3(12, 0, 0));
            helper.runAfterDelay(20, () -> end(helper, space, deck, wall, "a crash at 12", true));
        });
    }

    /**
     * A ship's crash breaks nothing where its pilot may not build (the owner's answer n1201a-g-crash-protect): the crash of {@link
     * #aSlowRealCrashStillBreaks}, with a pilot in adventure mode at a Helm on the deck, leaves the whole wall. With nobody at a Helm the
     * same crash breaks some of it, as that test shows; with a pilot who may build, {@link #aCrashBreaksWhereItsPilotMayBuild}.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aCrashBreaksNothingWhereItsPilotMayNotBuild(GameTestHelper helper) {
        setup();
        piloted(helper, new BlockPos(5_000, 200, 6_400), GameType.ADVENTURE, false, (space, deck, wall, front, shakes) ->
                end(helper, space, deck, wall, "a crash with its pilot in adventure mode", false));
    }

    /**
     * The twin of {@link #aCrashBreaksNothingWhereItsPilotMayNotBuild} (the 12-03 audit, gameplay-1): the same crash with its pilot in
     * survival mode breaks the wall's glass, and the deck's own front row of glass too. The deck's blocks sit in its plot, about 20 million
     * blocks out, so this shows the pilot's right to build holds there as well. Most real crashes have someone at the Helm.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aCrashBreaksWhereItsPilotMayBuild(GameTestHelper helper) {
        setup();
        piloted(helper, new BlockPos(5_000, 200, 9_000), GameType.SURVIVAL, true, (space, deck, wall, front, shakes) -> {
            long wallBroken = wall.stream().filter(at -> !space.getBlockState(at).is(Blocks.GLASS)).count();
            long frontBroken = front.stream().filter(at -> !space.getBlockState(at).is(Blocks.GLASS)).count();
            String facts = String.format(Locale.ROOT, "a crash with its pilot in survival mode: %d of %d wall glass and %d of %d of the deck's"
                    + " own glass broke, the deck going %.2f, %.3f short of the wall", wallBroken, wall.size(), frontBroken, front.size(),
                    speed(deck), gap(deck, wall));
            VoidReclaimer.LOGGER.info("SHIPCRASH {}", facts);
            if (!deck.ship().isRemoved()) {
                deck.remove(space);
            }
            helper.assertTrue(front.size() == 9, "the deck's front row of glass is not aboard: " + facts);
            helper.assertTrue(wallBroken > 0, "a crash whose pilot may build broke none of the wall: " + facts);
            helper.assertTrue(frontBroken > 0, "a crash whose pilot may build broke none of the deck's own glass: " + facts);
            // The crash shake (crash damage PR 2): the pilot aboard is told the hit's g.
            com.voidreclaimer.network.CrashShakePayload shake = shakes.lastSent(com.voidreclaimer.network.CrashShakePayload.class);
            helper.assertTrue(shake != null && shake.g() > com.voidreclaimer.ship.CrashShake.g(Config.CRASH_SAFE_SPEED.get()),
                    "the pilot aboard was told no hit harder than the safe speed: " + shake);
            helper.succeed();
        });
    }

    /**
     * A rock (a 5 x 5 deck with no Helm, so no vessel) drifting at 12 into a resting vessel (a 3 x 3 deck with glass along its back and a
     * pilot at its Helm): the vessel's glass breaks, its crew gets a crash report for it, and its pilot is shaken, as the rock is the
     * heavier and moves the vessel hard (sublevel-crash).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aHeavyRockDriftingIntoAVesselBreaksReportsAndShakes(GameTestHelper helper) {
        setup();
        rammedByARock(helper, new BlockPos(1_548_008, 120, 8), 2, 12, true);
    }

    /**
     * A rock of one block drifting at 20 into the same vessel: its glass breaks and its crew gets a report, but the vessel, much the heavier,
     * hardly moves, so its pilot is not shaken (the shake goes by the vessel's own change of speed). At 12 a rock that light breaks no glass:
     * a hit breaks by the mass of the body whose speed it stopped ({@code CrashRules.hardness}), a rock's as a vessel's.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aSmallRockDriftingIntoAVesselBreaksAndReports(GameTestHelper helper) {
        setup();
        rammedByARock(helper, new BlockPos(1_548_008, 120, 40), 0, 20, false);
    }

    /** The vessel at {@code pos}, a rock {@code 2 * half + 1} blocks square west of it, sent east at {@code speed}; {@code shaken}: whether its pilot must be shaken. */
    private static void rammedByARock(GameTestHelper helper, BlockPos pos, int half, double speed, boolean shaken) {
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            clear(space, pos);
            HeldDecks.Deck vessel = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3);
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlock(top.below().offset(-1, 0, dz), Blocks.GLASS.defaultBlockState(), 3);
                }
            });
            HeldDecks.Deck rock = HeldDecks.build(space, pos.offset(-5 - half, 0, 0), half, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(10, () -> {
                com.voidreclaimer.ship.HelmBlockEntity helm = null;
                for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, vessel.ship())) {
                    if (space.getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity found) {
                        helm = found;
                    }
                }
                Vec3 seat = vessel.world(vessel.top());
                net.minecraft.server.level.ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
                if (helm == null || !helm.seat(pilot)) {
                    TestPlayers.remove(pilot);
                    vessel.remove(space);
                    rock.remove(space);
                    helper.fail(helm == null ? "no Helm aboard" : "the pilot could not sit at the Helm");
                    return;
                }
                pilot.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS,
                        com.voidreclaimer.flight.FlightSettings.DEFAULT.withDampener(false));
                pilot.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT, com.voidreclaimer.ship.PilotInput.NONE);
                TestPlayers.Recorder shakes = TestPlayers.record(pilot, com.voidreclaimer.network.CrashShakePayload.TYPE);
                int glassBefore = glassOn(space, vessel);
                ShipSpeed.set(rock.ship(), new Vec3(speed, 0, 0));
                helper.runAfterDelay(40, () -> {
                    int glassAfter = glassOn(space, vessel);
                    com.voidreclaimer.ship.CrashReport.Tally report = com.voidreclaimer.ship.CrashReport.last(vessel.ship().getUniqueId());
                    com.voidreclaimer.network.CrashShakePayload shake = shakes.lastSent(com.voidreclaimer.network.CrashShakePayload.class);
                    TestPlayers.remove(pilot);
                    vessel.remove(space);
                    rock.remove(space);
                    String facts = "glass " + glassBefore + " then " + glassAfter + ", report " + report + ", shake " + (shake == null ? "none" : shake.g() + " g");
                    helper.assertTrue(glassBefore == 3 && glassAfter < 3, "the rock broke none of the vessel's glass: " + facts);
                    helper.assertTrue(report != null && report.broken() > 0, "the vessel's crew got no crash report: " + facts);
                    helper.assertTrue((shake != null) == shaken, (shaken ? "the pilot was not shaken: " : "the pilot was shaken by a rock that hardly moved the vessel: ") + facts);
                    helper.succeed();
                });
            });
        });
    }

    /** The glass along the vessel's back row, read at its places in the plot ({@code Ships.blocksOf} lists only block entities). */
    private static int glassOn(ServerLevel space, HeldDecks.Deck deck) {
        BlockPos deckAt = BlockPos.containing(deck.top().x, deck.top().y - 0.5, deck.top().z);
        int glass = 0;
        for (int dz = -1; dz <= 1; dz++) {
            if (space.getBlockState(deckAt.offset(-1, 0, dz)).is(Blocks.GLASS)) {
                glass++;
            }
        }
        return glass;
    }

    /** What a piloted crash test checks once the deck has flown into the wall; {@code front} is the deck's glass, in its plot, from before. */
    private interface Piloted {
        void run(ServerLevel space, HeldDecks.Deck deck, List<BlockPos> wall, List<BlockPos> front, TestPlayers.Recorder shakes);
    }

    /**
     * A deck with a Helm on it, by a glass wall a block off (and, with {@code glassFront}, its own +x row is glass, so the ship's side can
     * break too); a test player in {@code mode} sits at the Helm, holds no key, and the deck is flown at 12 into the wall. Twenty ticks
     * later the player goes and {@code check} looks.
     */
    private static void piloted(GameTestHelper helper, BlockPos pos, GameType mode, boolean glassFront, Piloted check) {
        byAWall(helper, pos, new Quaterniond(), 1, dz -> Blocks.GLASS.defaultBlockState(), (level, top) -> {
                    level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3);
                    if (glassFront) {
                        for (int dz = -4; dz <= 4; dz++) {
                            level.setBlock(top.below().offset(4, 0, dz), Blocks.GLASS.defaultBlockState(), 3);
                        }
                    }
                }, (space, deck, wall) -> {
                    com.voidreclaimer.ship.HelmBlockEntity helm = null;
                    for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, deck.ship())) {
                        if (space.getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity found) {
                            helm = found;
                        }
                    }
                    // The deck's front row in its plot, found from the Helm's place there (the assembly moves the blocks, it doesn't turn them).
                    List<BlockPos> front = new ArrayList<>();
                    for (int dz = -4; dz <= 4 && helm != null; dz++) {
                        BlockPos at = helm.getBlockPos().offset(4, -1, dz);
                        if (space.getBlockState(at).is(Blocks.GLASS)) {
                            front.add(at);
                        }
                    }
                    Vec3 seat = deck.world(deck.top());
                    net.minecraft.server.level.ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
                    boolean seated = helm != null && helm.seat(pilot);
                    if (!seated || !ShipCrash.pilots(space, deck.ship()).contains(pilot)) {
                        TestPlayers.remove(pilot);
                        deck.remove(space);
                        helper.fail(helm == null ? "no Helm aboard" : seated ? "the crash does not see the seated pilot" : "the pilot could not sit at the Helm");
                        return;
                    }
                    // Nothing at the Helm slows the deck: no key held, the dampener off (and there is no thruster to brake with).
                    pilot.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS,
                            com.voidreclaimer.flight.FlightSettings.DEFAULT.withDampener(false));
                    pilot.setData(com.voidreclaimer.registry.ModAttachments.PILOT_INPUT, com.voidreclaimer.ship.PilotInput.NONE);
                    pilot.setGameMode(mode);
                    TestPlayers.Recorder shakes = TestPlayers.record(pilot, com.voidreclaimer.network.CrashShakePayload.TYPE);
                    ShipSpeed.set(deck.ship(), new Vec3(12, 0, 0));
                    helper.runAfterDelay(20, () -> {
                        TestPlayers.remove(pilot);
                        check.run(space, deck, wall, front, shakes);
                    });
                });
    }

    /**
     * A deck turned 10 degrees hits the wall corner first at 12: its centre keeps much of its speed and turns, but the corner stopped, so
     * it still breaks some of the wall.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aSlowCrashOffTheCentreStillBreaks(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 5_800), new Quaterniond().rotateY(Math.toRadians(10)), 1, (space, deck, wall) -> {
            ShipSpeed.set(deck.ship(), new Vec3(12, 0, 0));
            helper.runAfterDelay(20, () -> end(helper, space, deck, wall, "a corner-first crash at 12", true));
        });
    }

    /**
     * A corner that hits first goes off along the wall (i150's review): a deck yawed 45 degrees and spinning at 90 degrees a second, flown
     * at 15 into a glass wall a block off, under the sweep's speed. Its corner block's change of speed points well off the wall's normal,
     * so the look along it can meet the glass beside the one it touches; the touch test looks through every block of the wall its box
     * reaches, so it still breaks some.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aSpinningCornerFirstCrashStillBreaks(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 7_000), new Quaterniond().rotateY(Math.toRadians(45)), 1, (space, deck, wall) -> {
            ShipSpeed.set(deck.ship(), new Vec3(15, 0, 0));
            ShipSpeed.spin(deck.ship(), new Vec3(0, 90, 0));
            helper.runAfterDelay(20, () -> end(helper, space, deck, wall, "a spinning corner-first crash at 15", true));
        });
    }

    /**
     * A deck at rest set spinning at 180 degrees a second sweeps an arm into a glass block beside it: its centre never moved, but it hit.
     * The arm, three blocks out from the deck's +x edge, meets the glass head on with the centre of its tip block well inside it, out of the
     * deck's own corners' reach. Before, a post a block off the edge was only clipped by the deck's corner, the corner block's centre never
     * more than a sixth of a block into it, so whether the look from that centre found the post went by where the spin stood on each tick:
     * 1 of 3 glass broke, or none (the T14's CI on 69594834).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aSpinningShipsEdgeStillBreaks(GameTestHelper helper) {
        setup();
        BlockPos pos = new BlockPos(5_000, 200, 6_000);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            clear(space, pos);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                for (int dx = 5; dx <= 7; dx++) {
                    level.setBlock(pos.offset(dx, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(10, () -> {
                // Turning about +y, the arm swings toward -z: its tip block's centre, 7 blocks out, passes 0.4 of a block inside this glass,
                // 6.7 blocks from the middle at its nearest, past the 6.4 the deck's corners reach.
                List<BlockPos> post = List.of(pos.offset(7, 0, -2));
                for (BlockPos at : post) {
                    space.setBlock(at, Blocks.GLASS.defaultBlockState(), 2);
                }
                ShipSpeed.spin(deck.ship(), new Vec3(0, 180, 0));
                helper.runAfterDelay(30, () -> end(helper, space, deck, post, "an arm spinning at 180 degrees a second", true));
            });
        });
    }

    /**
     * i113's review, finding 1: a beam 41 blocks long drifting at 3 blocks a second toward a glass wall beside its +x half and spinning
     * that half into it, its tip at about 110. The sweep stops it at the wall, its turn included (the turn stop), and the crash goes by
     * how fast the point that touched closed, not by the drift of its middle, so glass breaks; before the sweep counted spin, Sable's
     * contact took the spin off and the crash counted that.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_spin")
    public static void aDriftingBeamSpunIntoGlassBreaksIt(GameTestHelper helper) {
        setup();
        BlockPos pos = new BlockPos(5_000, 200, 7_400);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-26, -3, -26), pos.offset(26, 3, 26))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            for (int dx = -20; dx <= 20; dx++) {
                space.setBlock(pos.east(dx), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
            var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
            dev.ryanhcode.sable.sublevel.ServerSubLevel beam = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(),
                    gathered.boundingBox());
            beam.setName("vr_test_spin_crash_" + pos.getZ());
            helper.runAfterDelay(10, () -> {
                // A glass wall a block off the beam's -z face, from 12 blocks out to past its tip: the +x half swings into it about +y.
                List<BlockPos> wall = new ArrayList<>();
                for (int dx = 12; dx <= 23; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos at = pos.offset(dx, dy, -2);
                        space.setBlock(at, Blocks.GLASS.defaultBlockState(), 2);
                        wall.add(at);
                    }
                }
                ShipSpeed.set(beam, new Vec3(0, 0, -3));
                ShipSpeed.spin(beam, new Vec3(0, Math.toDegrees(110.0 / 20.5), 0));
                helper.runAfterDelay(20, () -> {
                    long broken = wall.stream().filter(at -> !space.getBlockState(at).is(Blocks.GLASS)).count();
                    var sweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(beam);
                    String facts = String.format(Locale.ROOT, "a beam drifting at 3 and spinning its tip at 110: %d of %d glass broke; swept %s", broken, wall.size(),
                            sweeps == null ? "never" : sweeps.fastSteps + " fast steps, " + sweeps.swept + " slowed, " + sweeps.stopped + " stopped");
                    VoidReclaimer.LOGGER.info("SHIPCRASH {}", facts);
                    if (!beam.isRemoved()) {
                        dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(beam,
                                dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                    }
                    for (BlockPos at : wall) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                    }
                    helper.assertTrue(broken > 0 && sweeps != null && sweeps.stopped > 0, "a crash by spin went by the drift: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_crash_spin")
    public static void afterSpinCrash(ServerLevel level) {
        afterCrashes(level);
    }

    private static final double[] BENCH_YAWS = {0, 10, 30, 45};
    private static final double[] BENCH_SPEEDS = {8, 15, 22, 30};
    private static final double[] BENCH_SPINS = {0, 90};

    /**
     * What a crash breaks, as numbers (i152, 2026-11-12): a 9 by 9 deck yawed 0, 10, 30 and 45 degrees, still or spinning at 90 degrees a
     * second, flown at 8 to 30 blocks a second into a glass wall 13 long, one block off. Logged as `CRASHBENCH` lines: the glass broken,
     * and the speed the deck kept. It checks nothing. Run by name: `tools/gametest.sh main shipCrashYawBench`.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "ship_crash_yaw_bench")
    public static void shipCrashYawBench(GameTestHelper helper) {
        setup();
        benchSpeed(helper, 0);
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_crash_yaw_bench")
    public static void afterYawBench(ServerLevel level) {
        afterCrashes(level);
    }

    /** Every yaw and spin at the speed of {@code index}, side by side, then the next speed. */
    private static void benchSpeed(GameTestHelper helper, int index) {
        if (index == BENCH_SPEEDS.length) {
            helper.succeed();
            return;
        }
        double speed = BENCH_SPEEDS[index];
        int cases = BENCH_YAWS.length * BENCH_SPINS.length;
        int[] done = {0};
        for (int y = 0; y < BENCH_YAWS.length; y++) {
            for (int s = 0; s < BENCH_SPINS.length; s++) {
                double yaw = BENCH_YAWS[y];
                double spin = BENCH_SPINS[s];
                BlockPos pos = new BlockPos(5_000 + 64 * (y * BENCH_SPINS.length + s), 200, 8_000 + 64 * index);
                byAWall(helper, pos, new Quaterniond().rotateY(Math.toRadians(yaw)), 1, (space, deck, wall) -> {
                    ShipSpeed.set(deck.ship(), new Vec3(speed, 0, 0));
                    if (spin != 0) {
                        ShipSpeed.spin(deck.ship(), new Vec3(0, spin, 0));
                    }
                    helper.runAfterDelay(30, () -> {
                        long broken = wall.stream().filter(at -> !space.getBlockState(at).is(Blocks.GLASS)).count();
                        boolean gone = deck.ship().isRemoved();
                        VoidReclaimer.LOGGER.info("CRASHBENCH {}", String.format(Locale.ROOT, "yaw %.0f, spin %.0f deg/s, %.0f b/s: %d of %d glass broke, %s",
                                yaw, spin, speed, broken, wall.size(), gone ? "the deck broke up" : String.format(Locale.ROOT, "the deck kept %.2f b/s along x", speed(deck))));
                        if (!gone) {
                            deck.remove(space);
                        }
                        for (BlockPos at : wall) {
                            space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                        }
                        if (++done[0] == cases) {
                            benchSpeed(helper, index + 1);
                        }
                    });
                });
            }
        }
    }

    private interface ByAWall {
        void run(ServerLevel space, HeldDecks.Deck deck, List<BlockPos> wall);
    }

    /**
     * A 9 by 9 deck at rest at {@code pos}, turned by {@code turn}, and a glass wall 13 blocks long across its +x side, {@code gap} blocks
     * past the first whole block clear of it; then {@code then}.
     */
    private static void byAWall(GameTestHelper helper, BlockPos pos, Quaterniond turn, int gap, ByAWall then) {
        byAWall(helper, pos, turn, gap, dz -> Blocks.GLASS.defaultBlockState(), then);
    }

    /** The same with a wall of {@code block}, by its place along the wall (-6 to 6). */
    private static void byAWall(GameTestHelper helper, BlockPos pos, Quaterniond turn, int gap,
            java.util.function.IntFunction<net.minecraft.world.level.block.state.BlockState> block, ByAWall then) {
        byAWall(helper, pos, turn, gap, block, (level, top) -> {}, then);
    }

    /** The same with whatever {@code extra} lays on the deck's top before it is assembled ({@link HeldDecks#build}). */
    private static void byAWall(GameTestHelper helper, BlockPos pos, Quaterniond turn, int gap,
            java.util.function.IntFunction<net.minecraft.world.level.block.state.BlockState> block,
            java.util.function.BiConsumer<ServerLevel, BlockPos> extra, ByAWall then) {
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            clear(space, pos);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, turn, extra);
            helper.runAfterDelay(10, () -> {
                int x = (int) Math.ceil(edge(deck) - 1.0E-6) + gap;
                List<BlockPos> wall = new ArrayList<>();
                for (int dz = -6; dz <= 6; dz++) {
                    BlockPos at = new BlockPos(x, pos.getY(), pos.getZ() + dz);
                    space.setBlock(at, block.apply(dz), 2);
                    wall.add(at);
                }
                VoidReclaimer.LOGGER.info(String.format(Locale.ROOT, "SHIPCRASH a wall %.3f off a deck of mass %.1f", gap(deck, wall),
                        deck.ship().getMassTracker().getMass()));
                then.run(space, deck, wall);
            });
        });
    }

    private static void clear(ServerLevel space, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(16, 8, 8))) {
            if (!space.getBlockState(at).isAir()) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /**
     * Block wear (step 7, PR 2): a deck flown into a wall of gondola hull just hard enough to break a whole one wears the wall instead
     * and breaks none of it (the hit is about 1.75 hard, the hull 1.5: two stages).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aSlowCrashWearsAHullItWouldHaveBroken(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 7_800), new Quaterniond(), 1, dz -> ModBlocks.GONDOLA_HULL.get().defaultBlockState(),
                (space, deck, wall) -> {
                    double speed = CrashRules.speedFor(1.75, deck.ship().getMassTracker().getMass(), Config.CRASH_SAFE_SPEED.get());
                    ShipSpeed.set(deck.ship(), new Vec3(speed, 0, 0));
                    helper.runAfterDelay(20, () -> {
                        String facts = hull(space, wall, String.format(Locale.ROOT, "a crash at %.2f", speed));
                        long gone = wall.stream().filter(at -> !space.getBlockState(at).is(ModBlocks.GONDOLA_HULL.get())).count();
                        long worn = wall.stream().filter(at -> BlockWearStage.of(space.getBlockState(at)) > BlockWearStage.WHOLE).count();
                        if (!deck.ship().isRemoved()) {
                            deck.remove(space);
                        }
                        helper.assertTrue(gone == 0 && worn > 0, "a hit just hard enough to break a whole hull did not wear it alone: " + facts);
                        helper.succeed();
                    });
                });
    }

    /**
     * A worn block is softer: a wall of gondola hull, every other block failing, hit about 1.0 hard, which a whole one (1.5) shrugs off
     * and a failing one (a quarter of that) does not. The whole ones stay whole; failing ones break.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aWornHullBreaksAtASpeedAWholeOneSurvives(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 8_200), new Quaterniond(), 1, dz -> ModBlocks.GONDOLA_HULL.get().defaultBlockState()
                .setValue(BlockWearStage.STAGE, Math.floorMod(dz, 2) == 0 ? BlockWearStage.FAILING : BlockWearStage.WHOLE), (space, deck, wall) -> {
                    double speed = CrashRules.speedFor(1.0, deck.ship().getMassTracker().getMass(), Config.CRASH_SAFE_SPEED.get());
                    ShipSpeed.set(deck.ship(), new Vec3(speed, 0, 0));
                    helper.runAfterDelay(20, () -> {
                        String facts = hull(space, wall, String.format(Locale.ROOT, "a crash at %.2f", speed));
                        long failingGone = 0;
                        boolean wholeKept = true;
                        for (BlockPos at : wall) {
                            BlockState now = space.getBlockState(at);
                            if (Math.floorMod(at.getZ() - wall.get(6).getZ(), 2) == 0) {
                                failingGone += now.is(ModBlocks.GONDOLA_HULL.get()) ? 0 : 1;
                            } else {
                                wholeKept &= now.is(ModBlocks.GONDOLA_HULL.get()) && BlockWearStage.of(now) == BlockWearStage.WHOLE;
                            }
                        }
                        if (!deck.ship().isRemoved()) {
                            deck.remove(space);
                        }
                        helper.assertTrue(wholeKept && failingGone > 0, "whole hull should outlast a hit failing hull does not: " + facts);
                        helper.succeed();
                    });
                });
    }

    /**
     * The band where a crash wears (the owner's answer of 2026-11-18, {@code n1117k-crash-step}, {@code blockWear.crashStageStep} 0.5): a
     * deck flown into a wall of gondola hull twice as hard as breaks a whole one (about 3.0 against the hull's 1.5) wears it deep and breaks
     * none. Measured 2026-11-18 at 12.26 blocks a second: the nine blocks it met all damaged (the hit lands a little under 3.0, two
     * stages), none broken; at the old step of 0.1 the same crash broke all nine.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_crash_fast")
    public static void aCrashTwiceAsHardAsAHullTakesWearsItAndBreaksNone(GameTestHelper helper) {
        setup();
        byAWall(helper, new BlockPos(5_000, 200, 8_600), new Quaterniond(), 1, dz -> ModBlocks.GONDOLA_HULL.get().defaultBlockState(),
                (space, deck, wall) -> {
                    double speed = CrashRules.speedFor(3.0, deck.ship().getMassTracker().getMass(), Config.CRASH_SAFE_SPEED.get());
                    ShipSpeed.set(deck.ship(), new Vec3(speed, 0, 0));
                    helper.runAfterDelay(20, () -> {
                        String facts = hull(space, wall, String.format(Locale.ROOT, "a crash at %.2f, step %.2f", speed, Config.BLOCK_WEAR_CRASH_STEP.get()));
                        VoidReclaimer.LOGGER.info("WEARBAND {}", facts);
                        long gone = wall.stream().filter(at -> !space.getBlockState(at).is(ModBlocks.GONDOLA_HULL.get())).count();
                        long deep = wall.stream().filter(at -> BlockWearStage.of(space.getBlockState(at)) >= BlockWearStage.DAMAGED).count();
                        if (!deck.ship().isRemoved()) {
                            deck.remove(space);
                        }
                        helper.assertTrue(gone == 0 && deep > 0, "a hit twice as hard as a whole hull takes did not wear it deep and break none: " + facts);
                        helper.succeed();
                    });
                });
    }

    /** The wall of gondola hull after a crash, for the log and a failure: each block's stage, or x where it broke. */
    private static String hull(ServerLevel space, List<BlockPos> wall, String what) {
        StringBuilder stages = new StringBuilder();
        for (BlockPos at : wall) {
            BlockState now = space.getBlockState(at);
            stages.append(now.is(ModBlocks.GONDOLA_HULL.get()) ? String.valueOf(BlockWearStage.of(now)) : "x");
        }
        String facts = what + ": the wall's stages " + stages;
        VoidReclaimer.LOGGER.info("SHIPCRASH {}", facts);
        return facts;
    }

    /** Counts the glass broken, takes the deck away, and checks some broke ({@code breaks}) or none did. */
    private static void end(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, List<BlockPos> wall, String what, boolean breaks) {
        long broken = wall.stream().filter(at -> !space.getBlockState(at).is(Blocks.GLASS)).count();
        String facts = String.format(Locale.ROOT, "%s: %d of %d glass broke, the deck going %.2f, %.3f short of the wall", what, broken,
                wall.size(), speed(deck), gap(deck, wall));
        VoidReclaimer.LOGGER.info("SHIPCRASH {}", facts);
        if (!deck.ship().isRemoved()) {
            deck.remove(space);
        }
        helper.assertTrue(breaks ? broken > 0 : broken == 0, (breaks ? "a real crash broke nothing: " : "not a real stop, but a hit: ") + facts);
        helper.succeed();
    }

    /** The deck's speed along x. */
    private static double speed(HeldDecks.Deck deck) {
        return dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship()).getLinearVelocity(new org.joml.Vector3d()).x;
    }

    /** How far the deck reaches along +x: the furthest corner of its middle layer. */
    private static double edge(HeldDecks.Deck deck) {
        double most = Double.NEGATIVE_INFINITY;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                most = Math.max(most, deck.world(deck.local(4.5 * sx, -0.5, 4.5 * sz)).x);
            }
        }
        return most;
    }

    /** From the deck's furthest +x corner to the wall's face. */
    private static double gap(HeldDecks.Deck deck, List<BlockPos> wall) {
        return wall.get(0).getX() - edge(deck);
    }

    private static void crash(GameTestHelper helper, BlockPos pos, @javax.annotation.Nullable String name, String what) {
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 20, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            if (name != null) {
                deck.ship().setName(name);
            }
            helper.runAfterDelay(20, () -> {
                BlockPos from = pos.offset(-4, 12, -4);
                BlockPos to = pos.offset(4, 12, 4);
                for (BlockPos at : BlockPos.betweenClosed(from, to)) {
                    space.setBlock(at, Blocks.GLASS.defaultBlockState(), 2);
                }
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(deck.ship(), new Vec3(0, limit, 0));
                helper.runAfterDelay(20, () -> {
                    int glass = 0;
                    for (BlockPos at : BlockPos.betweenClosed(from, to)) {
                        glass += space.getBlockState(at).is(Blocks.GLASS) ? 1 : 0;
                    }
                    int broken = 81 - glass;
                    int expected = com.voidreclaimer.body.CrashRules.mostForShip(limit, 32, 150.0);
                    String facts = String.format(Locale.ROOT, "%s: %d of 81 glass broke, the rule at %.1f says %d", what, broken, limit, expected);
                    VoidReclaimer.LOGGER.info("SHIPCRASH {}", facts);
                    helper.assertTrue(broken >= expected - 2 && broken <= expected + 1, "a fast hit's crash: " + facts);
                    if (!deck.ship().isRemoved()) {
                        deck.remove(space);
                    }
                    checkTrace(helper, deck, broken, what);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * What {@code debug crash} would say of the deck ({@link ShipCrash#trace}): a tick with a contact, and the blocks it says broke are the
     * glass that is gone, no more and no fewer.
     */
    private static void checkTrace(GameTestHelper helper, HeldDecks.Deck deck, int broken, String what) {
        CrashTrace trace = ShipCrash.trace(deck.ship());
        helper.assertTrue(trace != null, what + ": the crash check kept nothing of the deck");
        int recorded = 0;
        int contacts = 0;
        for (CrashTrace.Tick tick : trace.ticks()) {
            recorded += tick.broke.size();
            contacts += tick.contacts;
        }
        List<String> lines = trace.lines("the deck");
        helper.assertTrue(contacts >= 1, what + ": no contact in the trace: " + lines);
        helper.assertTrue(recorded == broken, what + ": the trace says " + recorded + " broke and " + broken + " are gone: " + lines);
        helper.assertTrue(lines.stream().anyMatch(line -> line.contains("result: ") && line.contains("; broke ") && !line.contains("broke nothing")), what + ": no result line: " + lines);
    }
}
