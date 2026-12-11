package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.network.HeldMovePayload;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A parked big body at rest is answered from its last sweep ({@code RestSweep}; known issue {@code measure-tick-costs}, the owner's
 * answer of 2026-12-01, "skip the sweep while at rest"). Each test parks two Shuttles on one deck, each over a trench of its own with its
 * nacelles on the trench's raised sides, one of them a twin that sweeps anew every time ({@link Hold#neverRests}) as every parked body
 * did before. Both go through the same things on the same ticks, and the test fails at the first tick their holds part; it also checks
 * that the one that may rest does, and is swept anew where it must be.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ParkedRestGameTests {
    private static final String BATCH = "held_parked_rest";
    /** The deck's half-width: the two Shuttles stand {@link #APART} each side of its middle. */
    private static final int HALF = 24;
    /** 32 blocks between the two: no section of blocks one of them reaches is the other's, so what is done to one never wakes the other. */
    private static final int APART = 16;
    /** Cleared past the deck each way: the world's blocks either body reaches are air wherever a test moves the deck. */
    private static final int CLEAR = 24;
    private static final BlockPos STILL = new BlockPos(706_008, 230, 3_008);
    /** On a section's edge along z ({@code 3_008} is 16 times 188), so the drift's world block starts in a section the bodies don't reach. */
    private static final BlockPos DRIFT = new BlockPos(707_008, 230, 3_008);
    private static final BlockPos WALL = new BlockPos(708_008, 230, 3_008);
    private static final BlockPos READOUT = new BlockPos(709_008, 230, 3_008);
    private static final BlockPos SNAP = new BlockPos(710_008, 230, 3_008);
    private static final BlockPos STAGGER = new BlockPos(711_008, 230, 3_008);
    /** The most a rest answers in a row before it is swept anew ({@code RestSweep.RECHECK}). */
    private static final int RECHECK = 100;

    private ParkedRestGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            HeldDecks.removeShipsNear(space, STILL, 80);
            HeldDecks.removeShipsNear(space, DRIFT, 80);
            HeldDecks.removeShipsNear(space, WALL, 80);
            HeldDecks.removeShipsNear(space, READOUT, 80);
            HeldDecks.removeShipsNear(space, SNAP, 80);
            HeldDecks.removeShipsNear(space, STAGGER, 80);
        }
    }

    /**
     * On a still deck, then one moved and turned through empty space: the Shuttle that may rest does (it is answered at rest, never more
     * than {@code RestSweep.RECHECK} times in a row) and moves exactly as its twin. A block set beside it, in its reach, has it swept anew,
     * and set again to the state it has, does not; pushed, it slides to its trench's wall, its aft now over the trench's side; its nacelles taken off, it drops onto its aft there; the
     * side under its aft taken away while only its claims come in (as a real player's server takes them), the server's look for its ground
     * finds none; walked again, it drops onto its hull on the trench's floor; let go, both are lifted to the same place.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = BATCH)
    public static void aParkedShuttleAtRestMovesAsOneThatNeverRests(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, STILL, 2, () -> {
            HeldDecks.Deck deck = trenches(space, STILL);
            helper.runAfterDelay(5, () -> {
                Twins twins = Twins.park(helper, deck);
                Vector3d start = new Vector3d(deck.ship().logicalPose().position());
                int[] most = {0};
                boolean[] rechecked = {false};
                int[] answers = new int[4];
                double[] marks = new double[3];
                boolean[] lookedAnew = {false};
                boolean[] sameKept = {false};
                twins.run(270, at -> {
                    int rest = Holds.restAnswers(twins.rests);
                    if (at >= 30 && at <= 140) {
                        // A long rest: answered, and swept anew after RECHECK answers in a row.
                        rechecked[0] |= most[0] >= RECHECK && rest == 0;
                        most[0] = Math.max(most[0], rest);
                    }
                    if (at == 141) {
                        twins.both(place -> space.setBlock(place.offset(-4, 1, 5), Blocks.STONE.defaultBlockState(), 3));
                    }
                    if (at == 145) {
                        // Set again to what it is: no change, so it rests on.
                        twins.both(place -> space.setBlock(place.offset(-4, 1, 5), Blocks.STONE.defaultBlockState(), 3));
                    }
                    if (at == 150) {
                        answers[0] = rest;
                        teleport(deck, start.add(0.4, 0.3, -0.2, new Vector3d()), new Quaterniond().rotateY(Math.toRadians(15)));
                    }
                    if (at == 153) {
                        teleport(deck, start.add(0.9, -0.2, 0.3, new Vector3d()), new Quaterniond().rotateY(Math.toRadians(25)));
                    }
                    if (at == 165) {
                        answers[1] = rest;
                        marks[0] = twins.feet(twins.rests).x;
                        twins.each(hold -> hold.velocity = hold.velocity.add(-0.3, 0.0, 0.0));
                    }
                    if (at == 185) {
                        marks[1] = twins.feet(twins.rests).y;
                        twins.players(player -> Bodies.store(player, Bodies.view(player).data().withSection("nacelle_l", ItemStack.EMPTY)
                                .withSection("nacelle_r", ItemStack.EMPTY)));
                    }
                    if (at == 205) {
                        marks[2] = twins.feet(twins.rests).y;
                    }
                    if (at == 215) {
                        // The trench's side under its aft, while the server takes only its claims: its look for its ground meets it gone.
                        twins.both(place -> {
                            for (BlockPos under : BlockPos.betweenClosed(place.offset(-3, 0, -6), place.offset(-3, 0, -4))) {
                                space.setBlock(under, Blocks.AIR.defaultBlockState(), 3);
                            }
                        });
                    }
                }, at -> at >= 205 && at < 236, at -> {
                    if (at == 141) {
                        lookedAnew[0] = Holds.restAnswers(twins.rests) == 0;
                    }
                    if (at == 144) {
                        answers[2] = Holds.restAnswers(twins.rests);
                    }
                    if (at == 145) {
                        sameKept[0] = Holds.restAnswers(twins.rests) == answers[2] + 1;
                    }
                    if (at == 214) {
                        answers[3] = Holds.restAnswers(twins.rests);
                    }
                }, () -> {
                    double pushed = twins.feet(twins.rests).x - marks[0];
                    double dropped = marks[1] - marks[2];
                    double hull = marks[2] - twins.feet(twins.rests).y;
                    Twins.Gone gone = twins.release();
                    String facts = String.format(Locale.ROOT, "at rest up to %d answers in a row, swept anew after %d: %s; swept anew after the block beside: %s, rested on when it was set again: %s; "
                            + "answers before the deck moved %d, after %d; pushed %.4f along x; dropped %.4f without its nacelles, then %.4f onto its hull; "
                            + "claims answered at rest %d; let go %.6f apart",
                            most[0], RECHECK, rechecked[0], lookedAnew[0], sameKept[0], answers[0], answers[1], pushed, dropped, hull, answers[3], gone.apart());
                    VoidReclaimer.LOGGER.info("HOLD parked rest: {}", facts);
                    gone.tidy(space, deck);
                    helper.assertTrue(most[0] == RECHECK && rechecked[0], "a long rest was not answered, or not swept anew after RECHECK answers: " + facts);
                    helper.assertTrue(lookedAnew[0], "a block set in its reach did not have it swept anew: " + facts);
                    helper.assertTrue(sameKept[0], "a block set again to the state it had woke its rest: " + facts);
                    helper.assertTrue(answers[1] - answers[0] >= 14, "it did not rest on while its deck moved and turned through empty space: " + facts);
                    helper.assertTrue(Math.abs(pushed + 0.4) <= 0.01, "the push did not slide it to its trench's wall: " + facts);
                    // Its nacelles' feet 0.0125 under its own, its aft's 0.2875 over them and its hull's 0.4625 under, at scale 2.
                    helper.assertTrue(Math.abs(dropped - 0.3) <= 0.01, "without its nacelles it did not drop onto its aft: " + facts);
                    helper.assertTrue(Math.abs(hull - 0.25) <= 0.01, "with the side under its aft gone it did not drop onto its hull: " + facts);
                    helper.assertTrue(answers[3] >= 5, "its claims were not answered at rest: " + facts);
                    helper.assertTrue(gone.apart() <= 1.0E-6, "let go, the two were not lifted to the same place: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A deck that drifts: through empty space the Shuttle that may rest rests on, though its frame moves every tick; then into a world
     * block standing in its nacelle's way, which pushes it back along the deck tick by tick exactly as it pushes its twin.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aParkedShuttleOnADeckDriftingIntoAWorldBlockIsPushedAsOneThatNeverRests(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, DRIFT, 2, () -> {
            HeldDecks.Deck deck = trenches(space, DRIFT);
            // A world block 20 blocks ahead of each nacelle along the drift, at its height: in a section along z that neither reaches yet.
            BlockPos[] stones = {DRIFT.offset(-APART + 6, 3, 20), DRIFT.offset(APART + 6, 3, 20)};
            helper.runAfterDelay(5, () -> {
                for (BlockPos stone : stones) {
                    space.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
                }
                Twins twins = Twins.park(helper, deck);
                Vector3d start = new Vector3d(deck.ship().logicalPose().position());
                int[] answers = new int[2];
                double[] marks = new double[1];
                twins.run(100, at -> {
                    if (at >= 15) {
                        teleport(deck, start.add(0.0, 0.0, 0.25 * (at - 14), new Vector3d()), new Quaterniond());
                    }
                }, at -> false, at -> {
                    if (at == 14) {
                        answers[0] = Holds.restAnswers(twins.rests);
                        marks[0] = twins.feet(twins.rests).z;
                    }
                    if (at == 42) {
                        answers[1] = Holds.restAnswers(twins.rests);
                    }
                }, () -> {
                    double pushed = marks[0] - twins.feet(twins.rests).z;
                    Twins.Gone gone = twins.release();
                    String facts = String.format(Locale.ROOT, "answers as the drift began %d, before the block's section came in reach %d; pushed back %.4f along the deck",
                            answers[0], answers[1], pushed);
                    VoidReclaimer.LOGGER.info("HOLD parked rest drifting: {}", facts);
                    gone.tidy(space, deck);
                    for (BlockPos stone : stones) {
                        space.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
                    }
                    helper.assertTrue(answers[0] > 0 && answers[1] - answers[0] >= 25, "it did not rest on while its deck drifted through empty space: " + facts);
                    helper.assertTrue(pushed >= 0.2, "the world block did not push it back, so this proves nothing: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A push the world's blocks give and its deck refuses: a world block stands a little into a parked Shuttle's left nacelle, and pushing
     * it out of that would drive its right nacelle into a closed fence gate on its deck, across its way, so it stays where it is, at rest.
     * That gate stands just past a 16-block section's edge, as far from the body as the push looks for its ship's blocks but further than
     * its sweep does. Turned to stand along its way, still closed, the push goes through on that tick, as it does for its twin, and both
     * are pushed clear of the world block. Sable weighs a block that has a collision shape at its shape's middle, the same for a gate
     * either way it faces, but it weighs the deck anew when one changes, and the centre it finds can come out a rounding off (2.2E-16
     * along y, seen): a pose moved by that much wakes the rest by itself. The test puts the pose back as it was before the holds tick, as
     * a weighing that comes out exact leaves it, so only the count of that section's changes can tell. (A gate opened has no shape, so
     * Sable drops its weight and the deck's centre moves by 5E-5, as for a block mined: that is a real move, not a rounding.)
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aParkedShuttleWhosePushItsDeckRefusedIsPushedOnceTheGateTurns(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, WALL, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, WALL, HALF, CLEAR, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 top = deck.top();
                // A section's edge in the plot with room on the deck for both; the right nacelle's outer face (5.8 from the feet at
                // scale 2) stops 0.2 short of it, the push's look for its ship's blocks reaches 0.15 past it, the sweep's 0.1 short.
                double edge = Math.ceil((top.x - 12.7) / 16.0) * 16.0;
                double x = edge - 6.0 - top.x;
                BlockPos[] walls = {BlockPos.containing(edge + 0.5, top.y + 0.5, top.z - 1.0), BlockPos.containing(edge + 16.5, top.y + 0.5, top.z - 1.0)};
                for (BlockPos wall : walls) {
                    // Facing north, closed: its shape the block's whole width along x, 1.5 high. Facing east it is 0.375 to 0.625 along x.
                    space.setBlock(wall, Blocks.OAK_FENCE_GATE.defaultBlockState(), 3);
                }
                // Parked once the deck has taken its new blocks: parked on the tick they came, each took a hair of the deck's speed then
                // and crept along it, too slowly to see, for longer than the test, and never rested.
                helper.runAfterDelay(5, () -> {
                    // Resting on its hull, 0.4625 under its feet.
                    Twins twins = Twins.park(helper, deck, x, x + 16.0, 0.5);
                    BlockPos[] stones = new BlockPos[2];
                    Vector3d[] aligned = new Vector3d[1];
                    double[] marks = new double[2];
                    int[] answers = new int[1];
                    dev.ryanhcode.sable.companion.math.Pose3d[] before = new dev.ryanhcode.sable.companion.math.Pose3d[1];
                    boolean[] poseKept = {false};
                    double[] reweighed = new double[1];
                    twins.run(60, at -> {
                        if (at == 10) {
                            // A world block's corner 0.24 into the left nacelle's outer face (5.8 from the feet), 0.6 over the deck: the deck is
                            // moved by under a block so that corner falls on the world's grid.
                            Vec3 corner = deck.local(x - 6.56, 0.6, -3.0);
                            Vec3 world = deck.world(corner);
                            Vec3 grid = new Vec3(Math.round(world.x), Math.round(world.y), Math.round(world.z));
                            aligned[0] = new Vector3d(deck.ship().logicalPose().position()).add(grid.x - world.x, grid.y - world.y, grid.z - world.z);
                            teleport(deck, aligned[0], new Quaterniond());
                            stones[0] = BlockPos.containing(grid.add(0.5, 0.5, 0.5));
                            stones[1] = stones[0].offset(16, 0, 0);
                        }
                        if (at == 12) {
                            marks[0] = twins.feet(twins.rests).x;
                            for (BlockPos stone : stones) {
                                space.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
                            }
                        }
                        if (at == 35) {
                            answers[0] = Holds.restAnswers(twins.rests);
                            marks[1] = twins.feet(twins.rests).x;
                            before[0] = new dev.ryanhcode.sable.companion.math.Pose3d(deck.ship().logicalPose());
                            for (BlockPos wall : walls) {
                                space.setBlock(wall, space.getBlockState(wall).setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, Direction.EAST), 3);
                            }
                            reweighed[0] = deck.ship().logicalPose().rotationPoint().distance(before[0].rotationPoint());
                            deck.ship().logicalPose().set(before[0]);
                        }
                    }, at -> false, at -> {
                        // The holds have ticked with the gate turned: the deck's pose must still be the one put back, or the pose alone
                        // woke the rest.
                        if (at == 35) {
                            var now = deck.ship().logicalPose();
                            poseKept[0] = now.position().equals(before[0].position()) && now.rotationPoint().equals(before[0].rotationPoint())
                                    && now.orientation().equals(before[0].orientation()) && now.scale().equals(before[0].scale());
                        }
                    }, () -> {
                        double refused = marks[1] - marks[0];
                        double pushed = twins.feet(twins.rests).x - marks[1];
                        Twins.Gone gone = twins.release();
                        String facts = String.format(Locale.ROOT, "the section's edge %.1f, the feet %.4f from it; moved %.4f while the gate stood across "
                                + "(answers then %d), %.4f after it was turned, the deck's centre reweighed %.3g off and put back, the pose so as they "
                                + "ticked: %s", edge, edge - top.x - x, refused, answers[0], pushed, reweighed[0], poseKept[0]);
                        VoidReclaimer.LOGGER.info("HOLD parked rest refused push: {}", facts);
                        gone.tidy(space, deck);
                        for (BlockPos stone : stones) {
                            if (stone != null) {
                                space.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
                            }
                        }
                        helper.assertTrue(Math.abs(refused) <= 1.0E-6 && answers[0] >= 10, "the push was not refused, or it did not rest so: " + facts);
                        helper.assertTrue(poseKept[0], "the deck's pose moved after it was put back, before the holds ticked, which wakes the rest by itself, so this proves nothing: " + facts);
                        helper.assertTrue(pushed >= 0.2 && pushed <= 0.26, "the push did not go through once the gate was turned: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * {@code debug held}'s rest line (the idea row n1201d-held-readout-rest, {@code HoldReadout.rest}) says what the Shuttle that may
     * rest does: no sweep yet as it is taken, moving as it falls (its first sweep, with no speed yet, rests), at rest with the answers {@code Holds.restAnswers} counts and the safety
     * sweep that many short of {@code RestSweep.RECHECK}, a rest begun anew after that safety sweep and after a block set in its reach, each
     * saying why the last one ended, and moving again after a push, the speed it asks having ended its rest. Its twin never rests, and says so.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void debugHeldSaysWhetherAParkedShuttleRestsAndWhy(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, READOUT, 2, () -> {
            HeldDecks.Deck deck = trenches(space, READOUT);
            helper.runAfterDelay(5, () -> {
                Twins twins = Twins.park(helper, deck);
                String[] lines = new String[6];
                int[] counted = {0, 0};
                int[] last = {-1};
                java.util.List<String> wrong = new java.util.ArrayList<>();
                java.util.List<String> rests = new java.util.ArrayList<>();
                java.util.List<String> sections = new java.util.ArrayList<>();
                java.util.List<String> others = new java.util.ArrayList<>();
                net.minecraft.core.SectionPos set = net.minecraft.core.SectionPos.of(BlockPos.containing(deck.local(twins.restsX(), 0.5, 0.0)).offset(-4, 1, 5));
                String woke = "    ship's " + set.x() + " " + set.y() + " " + set.z() + ": kept ";
                twins.run(170, at -> {
                    if (at == 0) {
                        lines[0] = restLine(twins.rests);
                    }
                    if (at == 150) {
                        twins.both(place -> space.setBlock(place.offset(-4, 1, 5), Blocks.STONE.defaultBlockState(), 3));
                    }
                    if (at == 160) {
                        twins.each(hold -> hold.velocity = hold.velocity.add(-0.3, 0.0, 0.0));
                    }
                }, at -> false, at -> {
                    int answers = Holds.restAnswers(twins.rests);
                    String line = restLine(twins.rests);
                    if (answers < 0 && at < 30 && lines[1] == null) {
                        // Its first sweep, with no speed yet, rests; then it falls onto its nacelles.
                        lines[1] = line;
                    }
                    if (answers > 0 && at < 150) {
                        // Each answer in a row, said as counted, with the safety sweep that many short of RECHECK.
                        counted[0]++;
                        String said = String.format(Locale.ROOT, "  at rest: its sweep answered from its rest %d %s in a row, ", answers, answers == 1 ? "time" : "times");
                        String safety = answers >= RECHECK ? "its next sweep is a safety sweep" : "a safety sweep after " + (RECHECK - answers) + " more";
                        if (!line.startsWith(said) || !line.contains(safety)) {
                            wrong.add("tick " + at + " (" + answers + "): " + line);
                        }
                    }
                    if (answers == 0 && last[0] >= RECHECK && at < 150 && lines[2] == null) {
                        lines[2] = line;
                    }
                    last[0] = answers;
                    if (at == 60) {
                        lines[3] = restLine(twins.never);
                        // Its look for the ground and its push, each with a rest line of its own (n1201g-held-rest-probe-push).
                        others.addAll(com.voidreclaimer.space.hold.HoldReadout.lines(twins.rests).stream()
                                .filter(said -> said.startsWith("  its look for the ground: ") || said.startsWith("  its push out of the world's blocks: ")).toList());
                        rests.addAll(com.voidreclaimer.space.hold.HoldReadout.rests(space));
                    }
                    if (at == 150) {
                        lines[4] = line;
                        sections.addAll(com.voidreclaimer.space.hold.HoldReadout.lines(twins.rests).stream()
                                .filter(said -> said.startsWith("    ") || said.startsWith("  sections") || said.startsWith("  its last rest woken")).toList());
                    }
                    if (at == 160) {
                        lines[5] = line;
                    }
                }, () -> {
                    Twins.Gone gone = twins.release();
                    String facts = String.format(Locale.ROOT, "taken: %s | falling: %s | after its safety sweep: %s | its twin: %s | after the block: %s | "
                            + "after the push: %s | %d answering lines, wrong: %s", lines[0], lines[1], lines[2], lines[3], lines[4], lines[5], counted[0], wrong);
                    VoidReclaimer.LOGGER.info("HOLD parked rest readout: {}", facts);
                    VoidReclaimer.LOGGER.info("HOLD parked rest sections: {}", String.join(" | ", sections));
                    gone.tidy(space, deck);
                    helper.assertTrue("  not at rest, swept anew each move: no sweep yet since it was taken".equals(lines[0]),
                            "a body just taken did not say it has had no sweep yet: " + facts);
                    helper.assertTrue(lines[1] != null && lines[1].startsWith("  not at rest, swept anew each move: its last sweep moved it (moving)"),
                            "a body falling onto its deck did not say it is moving: " + facts);
                    helper.assertTrue(counted[0] >= RECHECK && wrong.isEmpty(), "the answers at rest were not said as counted: " + facts);
                    helper.assertTrue(lines[2] != null && lines[2].startsWith("  at rest: its last sweep, made anew, moved it nowhere")
                            && lines[2].endsWith("; its last rest ended 0 ticks ago: a safety sweep, after 100 answers in a row"),
                            "a rest begun anew after its safety sweep did not say so: " + facts);
                    helper.assertTrue(lines[3] != null && lines[3].equals("  not at rest, swept anew each move: a test's twin that never rests"),
                            "the twin that never rests did not say so: " + facts);
                    helper.assertTrue(lines[4] != null && lines[4].startsWith("  at rest: its last sweep, made anew, moved it nowhere")
                            && lines[4].endsWith("; its last rest ended 0 ticks ago: a block changed in a section of its ship's blocks it reaches, or such a section was loaded or unloaded"),
                            "a block set in its reach did not say it ended the rest: " + facts);
                    helper.assertTrue(lines[5] != null && lines[5].startsWith("  not at rest, swept anew each move: its last sweep moved it (moving)")
                            && lines[5].endsWith("; its last rest ended 0 ticks ago: the speed it asks changed (a knock, a push, another pull)"),
                            "a push did not say the speed it asks ended its rest: " + facts);
                    VoidReclaimer.LOGGER.info("HOLD parked rest probe and push: {}", String.join(" | ", others));
                    helper.assertTrue(others.size() == 2 && others.get(0).startsWith("  its look for the ground: ")
                            && others.get(1).startsWith("  its push out of the world's blocks: ")
                            && others.stream().allMatch(said -> said.matches(".*: (no rest kept \\(swept anew at each move its client sends\\)|at rest, the next answered from it|answered from its rest \\d+ times? in a row)")),
                            "debug held did not give the look for the ground and the push a rest line each: " + others);
                    // debug held rests (n1201g-held-rest-all): the one at rest and its twin, each with its rest line; other tests' bodies may be listed too.
                    String restsSaid = String.join(" | ", rests);
                    String name = twins.rests.getName().getString(), twin = twins.never.getName().getString();
                    helper.assertTrue(!rests.isEmpty() && rests.get(0).matches("\\d+ parked big bodies held in void_reclaimer:deep_space: \\d+ at rest, \\d+ not"),
                            "debug held rests did not start with its count: " + restsSaid);
                    helper.assertTrue(rests.stream().anyMatch(said -> said.startsWith(name + " at ") && said.contains(": at rest: ")),
                            "debug held rests did not say the Shuttle rests: " + restsSaid);
                    helper.assertTrue(rests.stream().anyMatch(said -> said.startsWith(twin + " at ") && said.endsWith(": not at rest, swept anew each move: a test's twin that never rests")),
                            "debug held rests did not say why its twin never rests: " + restsSaid);
                    // The rest's sections (n1201g-held-rest-sections): the section the block was set in is read and marked as the one that woke it.
                    String sectionsSaid = String.join(" | ", sections);
                    helper.assertTrue(!sections.isEmpty() && sections.get(0).startsWith("  sections its rest reads: "), "debug held listed no sections its rest reads: " + sectionsSaid);
                    helper.assertTrue(sections.stream().anyMatch(said -> said.startsWith(woke) && said.endsWith(" <- woke its last rest"))
                            && sections.stream().filter(said -> said.endsWith(" <- woke its last rest")).count() == 1,
                            "debug held did not mark the section the block was set in, " + woke.strip() + ", as the one that woke its rest: " + sectionsSaid);
                    // Its rest began on that tick: each section it reads is loaded, the one it read, with the count it kept (so each is placed right).
                    helper.assertTrue(sections.stream().filter(said -> said.startsWith("    ")).allMatch(said -> said.matches("    (ship's|world's) -?\\d+ -?\\d+ -?\\d+: kept (\\d+) sets, now \\2( <- woke its last rest)?")),
                            "debug held said a section its rest just read has changed or is not loaded: " + sectionsSaid);
                    helper.assertTrue(sections.stream().anyMatch(said -> said.startsWith("  its last rest woken by the ship's section " + set.x() + " " + set.y() + " " + set.z()
                            + ": kept ") && !said.matches(".*kept (\\d+) sets, \\1 when it woke")),
                            "debug held did not say the section's count changed as the block was set: " + sectionsSaid);
                    helper.succeed();
                });
            });
        });
    }

    /** {@code debug held}'s rest line for {@code player}, the one that starts as a rest line does. */
    /**
     * A parked Shuttle shell (a held mob, as the perf scene's and the hold rule's) at rest, knocked 0.3 blocks a tick across its deck,
     * slides, stops dead once its speed across is under {@code HeldWalk.STOP} as vanilla's mobs do, and rests again within a few ticks:
     * without the stop its speed only ever shrank by the ground's friction, and each tick's new speed ended its rest for a minute or more
     * (the idea row n1210p-idea-held-snap-drift).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aKnockedParkedShellStopsDeadAndRestsAgainSoon(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, SNAP, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, SNAP, HALF, CLEAR, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                BodyHost shell = BodyHost.spawn(space, deck.world(deck.local(0.0, 1.6, 0.0)), HostRole.SHELL, Bodies.preset(BuiltinBodies.SHUTTLE), null);
                Holds.holdParked(shell, deck.ship(), Direction.UP, HeldDecks.PULL);
                // [the tick it rested before the knock, the tick of the knock, the tick it rested again]
                int[] ticks = {-1, -1, -1};
                Vec3[] feet = new Vec3[2];
                Vec3[] speed = new Vec3[1];
                watchKnock(helper, space, deck, shell, 0, ticks, feet, speed);
            });
        });
    }

    /** Each tick: waits for the shell to rest a few answers, knocks it, then waits for it to rest again; ends the test after 60 ticks of that. */
    private static void watchKnock(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, BodyHost shell, int at, int[] ticks, Vec3[] feet,
            Vec3[] speed) {
        Hold hold = Holds.of(shell);
        int answers = Holds.restAnswers(shell);
        if (hold != null && ticks[0] < 0 && answers >= 5) {
            ticks[0] = at;
            ticks[1] = at;
            feet[0] = hold.feet;
            hold.velocity = hold.velocity.add(0.3, 0.0, 0.0);
        } else if (hold != null && ticks[1] >= 0 && ticks[2] < 0 && at > ticks[1] && answers > 0) {
            ticks[2] = at;
            feet[1] = hold.feet;
            speed[0] = hold.velocity;
        }
        boolean over = ticks[1] >= 0 ? at >= ticks[1] + 60 : at >= 200;
        if (!over) {
            helper.runAfterDelay(1, () -> watchKnock(helper, space, deck, shell, at + 1, ticks, feet, speed));
            return;
        }
        double slid = feet[0] == null || feet[1] == null ? Double.NaN : feet[1].subtract(feet[0]).x;
        String facts = String.format(Locale.ROOT, "held %s, rested at tick %d, knocked at %d, rested again at %d, slid %.4f, its speed then %s",
                hold != null, ticks[0], ticks[1], ticks[2], slid, speed[0]);
        VoidReclaimer.LOGGER.info("HOLD parked shell knock: {}", facts);
        shell.discard();
        deck.remove(space);
        helper.assertTrue(ticks[0] >= 0, "the parked shell never rested before the knock: " + facts);
        helper.assertTrue(ticks[2] >= 0 && ticks[2] - ticks[1] <= 30, "the knocked shell did not rest again within 30 ticks: " + facts);
        helper.assertTrue(slid >= 0.3 && slid <= 0.45, "the knock did not slide the shell about 0.36 blocks (0.3 by 0.546 a tick, friction before each move): " + facts);
        helper.assertTrue(speed[0] != null && Math.abs(speed[0].x) + Math.abs(speed[0].z) == 0.0, "the shell rested with speed left across: " + facts);
        helper.succeed();
    }

    /**
     * Three parked Shuttle shells (held mobs, as the perf scene's) set on one deck on one tick come to rest together, and each rest's
     * safety sweep falls on a tick of its own: a rest not begun after a safety sweep ends on a game tick of the body's slot (its id
     * modulo {@code RECHECK}), and the rest after its safety sweep gives {@code RECHECK}, so they stay apart (the idea row
     * n1210p-idea-held-stagger-safety). Before, all three were swept anew on one tick once in {@code RECHECK}.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void parkedShellsThatCameToRestTogetherAreSweptAnewOnTicksOfTheirOwn(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, STAGGER, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, STAGGER, HALF, CLEAR, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                java.util.List<com.voidreclaimer.link.BodyHost> shells = new java.util.ArrayList<>();
                for (double x : new double[] {-16.0, 0.0, 16.0}) {
                    var shell = com.voidreclaimer.link.BodyHost.spawn(space, deck.world(deck.local(x, 1.6, 0.0)), com.voidreclaimer.link.HostRole.SHELL,
                            Bodies.preset(BuiltinBodies.SHUTTLE), null);
                    Holds.holdParked(shell, deck.ship(), Direction.UP, HeldDecks.PULL);
                    shells.add(shell);
                }
                // Per shell: the ticks its safety sweeps fell on, and the limit of each rest that ended so
                java.util.List<java.util.List<Integer>> sweptAt = new java.util.ArrayList<>();
                java.util.List<java.util.List<Integer>> limits = new java.util.ArrayList<>();
                int[] last = new int[shells.size()];
                int[] lastLimit = new int[shells.size()];
                for (int i = 0; i < shells.size(); i++) {
                    sweptAt.add(new java.util.ArrayList<>());
                    limits.add(new java.util.ArrayList<>());
                    last[i] = -1;
                }
                watchStagger(helper, space, deck, shells, 0, last, lastLimit, sweptAt, limits);
            });
        });
    }

    /** Each tick for 330 ticks: notes each shell whose rest gave all its answers and began anew; then checks the ticks apart. */
    private static void watchStagger(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, java.util.List<com.voidreclaimer.link.BodyHost> shells,
            int at, int[] last, int[] lastLimit, java.util.List<java.util.List<Integer>> sweptAt, java.util.List<java.util.List<Integer>> limits) {
        for (int i = 0; i < shells.size(); i++) {
            int answers = Holds.restAnswers(shells.get(i));
            if (answers == 0 && last[i] > 0 && last[i] >= lastLimit[i]) {
                sweptAt.get(i).add((int) space.getGameTime());
                limits.get(i).add(lastLimit[i]);
            }
            last[i] = answers;
            lastLimit[i] = Holds.restLimit(shells.get(i));
        }
        if (at < 330) {
            helper.runAfterDelay(1, () -> watchStagger(helper, space, deck, shells, at + 1, last, lastLimit, sweptAt, limits));
            return;
        }
        StringBuilder facts = new StringBuilder();
        java.util.List<String> wrong = new java.util.ArrayList<>();
        java.util.Set<Integer> ticks = new java.util.HashSet<>();
        boolean shared = false;
        for (int i = 0; i < shells.size(); i++) {
            int id = shells.get(i).getId();
            int slot = Math.floorMod(id, RECHECK);
            facts.append(String.format(Locale.ROOT, "shell %d (id %d, slot %d): swept anew at game ticks %s after %s; ", i, id, slot, sweptAt.get(i), limits.get(i)));
            java.util.List<Integer> own = limits.get(i);
            if (own.size() < 2 || Math.floorMod(sweptAt.get(i).get(0), RECHECK) != slot || own.subList(1, own.size()).stream().anyMatch(limit -> limit != RECHECK)) {
                wrong.add("shell " + i);
            }
            for (int tick : sweptAt.get(i)) {
                shared |= !ticks.add(tick);
            }
        }
        VoidReclaimer.LOGGER.info("HOLD parked shells stagger: {}", facts);
        shells.forEach(net.minecraft.world.entity.Entity::discard);
        deck.remove(space);
        helper.assertTrue(wrong.isEmpty(), "a shell's first safety sweep did not fall on its slot (its id modulo RECHECK) or its rests after did not run RECHECK each (" + wrong + "): " + facts);
        helper.assertTrue(!shared, "two shells were swept anew for safety on one tick: " + facts);
        helper.succeed();
    }

    private static String restLine(ServerPlayer player) {
        return com.voidreclaimer.space.hold.HoldReadout.lines(player).stream().filter(line -> line.startsWith("  at rest") || line.startsWith("  not at rest"))
                .findFirst().orElse(null);
    }

    /**
     * A deck {@link #HALF} blocks each way from {@code pos}, with a trench three blocks wide under each Shuttle's hull between raised
     * sides three blocks wide that its nacelles rest on, the deck's floor a block under them.
     */
    private static HeldDecks.Deck trenches(ServerLevel space, BlockPos pos) {
        return HeldDecks.build(space, pos, HALF, CLEAR, new Quaterniond(), (level, top) -> {
            for (int middle : new int[] {-APART, APART}) {
                for (int side = 3; side <= 5; side++) {
                    for (int z = -HALF; z <= HALF; z++) {
                        level.setBlock(top.offset(middle - side, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                        level.setBlock(top.offset(middle + side, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
            }
        });
    }

    private static void teleport(HeldDecks.Deck deck, Vector3d position, Quaterniond turn) {
        RigidBodyHandle.of(deck.ship()).teleport(position, turn);
    }

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /**
     * The two Shuttles: {@code rests}, which may rest, {@code restsX} along the deck from its middle; {@code never}, its twin, at
     * {@code neverX}. Each one's feet are read from that place on the deck's top.
     */
    private record Twins(GameTestHelper helper, HeldDecks.Deck deck, ServerPlayer rests, ServerPlayer never, double restsX, double neverX) {
        /** Both parked, a little over their trenches ({@link #APART} each side of the middle), pointing along the deck; they fall onto their nacelles. */
        static Twins park(GameTestHelper helper, HeldDecks.Deck deck) {
            return park(helper, deck, -APART, APART, 1.6);
        }

        /** Both parked {@code above} the deck's top at {@code restsX} and {@code neverX} along it, pointing along the deck. */
        static Twins park(GameTestHelper helper, HeldDecks.Deck deck, double restsX, double neverX, double above) {
            ServerPlayer rests = parked(helper, deck, restsX, above);
            ServerPlayer never = parked(helper, deck, neverX, above);
            Holds.of(never).neverRests = true;
            // Its rests counted over fixed ticks: every one RECHECK answers, whatever id it was given (the stagger has its own test).
            Holds.of(rests).restsInStep = true;
            return new Twins(helper, deck, rests, never, restsX, neverX);
        }

        private static ServerPlayer parked(GameTestHelper helper, HeldDecks.Deck deck, double x, double above) {
            Vec3 at = deck.world(deck.local(x, above, 0.0));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
            Bodies.store(player, Bodies.preset(BuiltinBodies.SHUTTLE, true));
            player.setYRot(0f);
            player.setYHeadRot(0f);
            player.setXRot(0f);
            Holds.holdParked(player, deck.ship(), Direction.UP, HeldDecks.PULL);
            return player;
        }

        /** Where {@code player}'s feet are in the frame, from its own place on the deck's top. */
        Vec3 feet(ServerPlayer player) {
            return Holds.of(player).feet.subtract(deck.local(player == rests ? restsX : neverX, 0.0, 0.0));
        }

        void each(java.util.function.Consumer<Hold> change) {
            change.accept(Holds.of(rests));
            change.accept(Holds.of(never));
        }

        void players(java.util.function.Consumer<ServerPlayer> change) {
            change.accept(rests);
            change.accept(never);
        }

        /** Runs {@code change} for each Shuttle's trench: the block at the middle of its trench, between its raised sides, in the ship's plot. */
        void both(java.util.function.Consumer<BlockPos> change) {
            for (double x : new double[] {restsX, neverX}) {
                change.accept(BlockPos.containing(deck.local(x, 0.5, 0.0)));
            }
        }

        /**
         * Ticks both for {@code ticks} ticks: {@code before} each tick, then each walked in its frame ({@code Holds.travel}), or, while
         * {@code claims} says so, only a claim of no move taken from it as a real player's server takes one ({@code Holds.acceptMove});
         * then fails at once where their holds differ, and runs {@code after}. Then {@code done}.
         */
        void run(int ticks, IntConsumer before, java.util.function.IntPredicate claims, IntConsumer after, Runnable done) {
            step(helper, 0, ticks, before, claims, after, done);
        }

        private void step(GameTestHelper helper, int at, int ticks, IntConsumer before, java.util.function.IntPredicate claims, IntConsumer after,
                Runnable done) {
            if (at >= ticks) {
                done.run();
                return;
            }
            before.accept(at);
            for (ServerPlayer player : new ServerPlayer[] {rests, never}) {
                if (claims.test(at)) {
                    Hold hold = Holds.of(player);
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, hold.feet, Vec3.ZERO));
                } else {
                    Holds.travel(player);
                }
            }
            String parted = parted();
            if (parted != null) {
                Gone gone = release();
                gone.tidy(helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE), deck);
                helper.fail(String.format(Locale.ROOT, "tick %d: the Shuttle at rest and its twin parted: %s", at, parted));
                return;
            }
            after.accept(at);
            helper.runAfterDelay(1, () -> step(helper, at + 1, ticks, before, claims, after, done));
        }

        /** How the two holds differ, or null where they agree: the feet each from its own trench, the speed, standing and what was met. */
        @javax.annotation.Nullable
        String parted() {
            Hold a = Holds.of(rests);
            Hold b = Holds.of(never);
            if (a == null || b == null) {
                return "held " + (a != null) + " and " + (b != null);
            }
            Vec3 feetA = feet(rests);
            Vec3 feetB = feet(never);
            if (feetA.distanceTo(feetB) > 1.0E-6 || a.velocity.distanceTo(b.velocity) > 1.0E-9 || a.grounded != b.grounded
                    || !java.util.Objects.equals(a.ground(), b.ground()) || rests.horizontalCollision != never.horizontalCollision
                    || rests.verticalCollision != never.verticalCollision || rests.verticalCollisionBelow != never.verticalCollisionBelow) {
                return String.format(Locale.ROOT, "feet %s and %s, speed %s and %s, standing %s and %s on %s and %s, across %s and %s, along %s and %s (answers %d)",
                        feetA, feetB, a.velocity, b.velocity, a.grounded, b.grounded, a.ground(), b.ground(), rests.horizontalCollision,
                        never.horizontalCollision, rests.verticalCollision, never.verticalCollision, Holds.restAnswers(rests));
            }
            return null;
        }

        /** Lets both go and says how far apart they were lifted to, each from its own trench in the frame. */
        Gone release() {
            Holds.release(rests);
            Holds.release(never);
            var pose = deck.ship().logicalPose();
            Vec3 a = pose.transformPositionInverse(rests.position()).subtract(deck.local(restsX, 0.0, 0.0));
            Vec3 b = pose.transformPositionInverse(never.position()).subtract(deck.local(neverX, 0.0, 0.0));
            return new Gone(this, a.distanceTo(b));
        }

        record Gone(Twins twins, double apart) {
            void tidy(ServerLevel space, HeldDecks.Deck deck) {
                TestPlayers.remove(twins.rests);
                TestPlayers.remove(twins.never);
                deck.remove(space);
            }
        }
    }
}
