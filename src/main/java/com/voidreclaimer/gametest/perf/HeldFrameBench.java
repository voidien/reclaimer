package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The held-body spike's measurements (2026-11-05), against the plan's thresholds: rest on decks turned every way, steps and a walk, grip
 * on a wall and a ceiling, the cost of twenty bodies on a small deck and a big one, and leaving a spinning deck. Each logs {@code HOLD
 * <case>:} lines. Benchmarks run only when asked: {@code tools/gametest.sh main bench}, or a method's name.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldFrameBench {
    private HeldFrameBench() {}

    private static void every(GameTestHelper helper, int at, int ticks, IntConsumer each, Runnable done) {
        if (at >= ticks) {
            done.run();
            return;
        }
        each.accept(at);
        helper.runAfterDelay(1, () -> every(helper, at + 1, ticks, each, done));
    }

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static void log(String text, Object... args) {
        VoidReclaimer.LOGGER.info("HOLD " + String.format(Locale.ROOT, text, args));
    }

    private static void clear(ServerLevel level, HeldDecks.Deck deck, List<Entity> bodies) {
        bodies.forEach(body -> {
            Holds.release(body);
            body.discard();
        });
        deck.remove(level);
    }

    /** A deck at {@code turn}: two pigs and two armor stands dropped from 2.5 and 6 blocks; rest, jitter and the lowest point. */
    private static void rest(GameTestHelper helper, String name, BlockPos pos, Quaterniond turn) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, turn, (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                List<Entity> bodies = List.of(
                        HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(-2, 2.5, -2)),
                        HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2, 6.0, -2)),
                        HeldDecks.heldAt(space, deck, EntityType.ARMOR_STAND.create(space), deck.local(-2, 2.5, 2)),
                        HeldDecks.heldAt(space, deck, EntityType.ARMOR_STAND.create(space), deck.local(2, 6.0, 2)));
                double[] lowest = new double[bodies.size()];
                java.util.Arrays.fill(lowest, Double.MAX_VALUE);
                List<List<Double>> late = new ArrayList<>();
                bodies.forEach(body -> late.add(new ArrayList<>()));
                every(helper, 0, 100, t -> {
                    for (int i = 0; i < bodies.size(); i++) {
                        double above = deck.above(bodies.get(i));
                        lowest[i] = Math.min(lowest[i], above);
                        if (t >= 60) {
                            late.get(i).add(above);
                        }
                    }
                }, () -> {
                    String[] names = {"pig from 2.5", "pig from 6", "stand from 2.5", "stand from 6"};
                    for (int i = 0; i < bodies.size(); i++) {
                        List<Double> rests = late.get(i);
                        double mean = rests.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
                        double sd = Math.sqrt(rests.stream().mapToDouble(r -> (r - mean) * (r - mean)).average().orElse(Double.NaN));
                        Hold hold = Holds.of(bodies.get(i));
                        log("rest %s %s: rests %.4f off the deck, jitter %.5f, lowest %.4f, standing %s", name, names[i], mean, sd, lowest[i], hold != null && hold.grounded);
                    }
                    clear(space, deck, bodies);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_0")
    public static void heldRestAtZeroBench(GameTestHelper helper) {
        rest(helper, "0", new BlockPos(308_000, 230, 3_000), new Quaterniond());
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_15")
    public static void heldRestAtFifteenBench(GameTestHelper helper) {
        rest(helper, "15", new BlockPos(308_200, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(15)));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_30")
    public static void heldRestAtThirtyBench(GameTestHelper helper) {
        rest(helper, "30", new BlockPos(308_400, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(30)));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_45")
    public static void heldRestAtFortyFiveBench(GameTestHelper helper) {
        rest(helper, "45", new BlockPos(308_600, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(45)));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_60")
    public static void heldRestAtSixtyBench(GameTestHelper helper) {
        rest(helper, "60", new BlockPos(308_800, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(60)));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_75")
    public static void heldRestAtSeventyFiveBench(GameTestHelper helper) {
        rest(helper, "75", new BlockPos(309_000, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(75)));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_90")
    public static void heldRestAtNinetyBench(GameTestHelper helper) {
        rest(helper, "90", new BlockPos(309_200, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(90)));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_135")
    public static void heldRestAtOneThirtyFiveBench(GameTestHelper helper) {
        rest(helper, "135", new BlockPos(309_400, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(135)));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_180")
    public static void heldRestAtOneEightyBench(GameTestHelper helper) {
        rest(helper, "180", new BlockPos(309_600, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(180)));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_rest_compound")
    public static void heldRestOnACompoundTurnBench(GameTestHelper helper) {
        rest(helper, "30x+40z", new BlockPos(309_800, 230, 3_000), new Quaterniond().rotateX(Math.toRadians(30)).rotateZ(Math.toRadians(40)));
    }

    /** On a deck at {@code degrees}: a pig walks a clear lane, and another walks onto a slab and into a full block. */
    private static void steps(GameTestHelper helper, int degrees, BlockPos pos) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 6, new Quaterniond().rotateX(Math.toRadians(degrees)), (level, top) -> {
                level.setBlock(top.offset(-2, 0, -2), Blocks.STONE_SLAB.defaultBlockState(), 3);
                level.setBlock(top.offset(-2, 0, 2), Blocks.STONE.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                Entity clear = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2, 0.5, -5));
                Entity stepper = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(-2, 0.5, -5));
                helper.runAfterDelay(20, () -> {
                    Vec3 clearStart = Holds.of(clear).feet;
                    Vec3 stepStart = Holds.of(stepper).feet;
                    Holds.walk(clear, new Vec3(0, 0, 0.2));
                    Holds.walk(stepper, new Vec3(0, 0, 0.2));
                    double[] highest = {0};
                    every(helper, 0, 40, t -> highest[0] = Math.max(highest[0], deck.above(stepper)), () -> {
                        double walked = Holds.of(clear).feet.z - clearStart.z;
                        double stopped = Holds.of(stepper).feet.z - deck.top().z;
                        log("walk %d: walked %.3f of 8.000 on a clear lane, climbed %.4f onto the slab, stopped %.4f from the deck's middle (the block's face is at 1.5, the pig's half width 0.45), from %.2f",
                                degrees, walked, highest[0], stopped, stepStart.z - deck.top().z);
                        clear(space, deck, List.of(clear, stepper));
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_steps_45")
    public static void heldStepsAtFortyFiveBench(GameTestHelper helper) {
        steps(helper, 45, new BlockPos(310_000, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_steps_90")
    public static void heldStepsAtNinetyBench(GameTestHelper helper) {
        steps(helper, 90, new BlockPos(310_200, 230, 3_000));
    }

    /** A pig and a stand settled on a wall and a ceiling, then left alone for a hundred ticks: how far they creep. */
    private static void grip(GameTestHelper helper, int degrees, BlockPos pos) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(degrees)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                List<Entity> bodies = List.of(HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(-1.5, 0.5, 0)),
                        HeldDecks.heldAt(space, deck, EntityType.ARMOR_STAND.create(space), deck.local(1.5, 0.5, 0)));
                helper.runAfterDelay(20, () -> {
                    List<Vec3> from = bodies.stream().map(body -> Holds.of(body).feet).toList();
                    every(helper, 0, 100, t -> {}, () -> {
                        for (int i = 0; i < bodies.size(); i++) {
                            log("grip %d %s: crept %.5f in a hundred ticks", degrees, i == 0 ? "pig" : "stand", Holds.of(bodies.get(i)).feet.distanceTo(from.get(i)));
                        }
                        clear(space, deck, bodies);
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_grip_90")
    public static void heldGripOnAWallBench(GameTestHelper helper) {
        grip(helper, 90, new BlockPos(310_400, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_grip_180")
    public static void heldGripOnACeilingBench(GameTestHelper helper) {
        grip(helper, 180, new BlockPos(310_600, 230, 3_000));
    }

    /** Twenty pigs held on a deck {@code 2 * half + 1} across at 45°, walking about: what each held tick costs. */
    private static void cost(GameTestHelper helper, int half, BlockPos pos) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, half, new Quaterniond().rotateX(Math.toRadians(45)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                List<Entity> bodies = new ArrayList<>();
                for (int i = 0; i < 20; i++) {
                    double x = (i % 5) * 1.6 - 3.2;
                    double z = (i / 5) * 1.6 - 2.4;
                    bodies.add(HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(x, 1.0, z)));
                }
                helper.runAfterDelay(20, () -> {
                    for (int i = 0; i < bodies.size(); i++) {
                        double angle = i * 0.7;
                        Holds.walk(bodies.get(i), new Vec3(Math.cos(angle) * 0.05, 0, Math.sin(angle) * 0.05));
                    }
                    Holds.resetCost();
                    every(helper, 0, 100, t -> {}, () -> {
                        double[] cost = Holds.cost();
                        log("cost %d across: %.0f held ticks, %.2f us mean, %.2f us at the 99th percentile, %.2f us slowest, %.3f ms a tick for twenty",
                                2 * half + 1, cost[3], cost[0], cost[1], cost[2], cost[0] * 20 / 1000.0);
                        clear(space, deck, bodies);
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_cost_small")
    public static void heldCostOnASmallDeckBench(GameTestHelper helper) {
        cost(helper, 4, new BlockPos(310_800, 230, 3_000));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_cost_big")
    public static void heldCostOnABigDeckBench(GameTestHelper helper) {
        cost(helper, 12, new BlockPos(311_000, 230, 3_000));
    }

    /**
     * A pig walks off the edge of a deck that spins and drifts, and is let go once clear of it: it keeps the speed it had in the world, the
     * deck's motion included, with no jump.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_leave_edge")
    public static void heldWalkingOffASpinningDeckBench(GameTestHelper helper) {
        BlockPos pos = new BlockPos(311_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Entity pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(3, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    HeldDecks.setMoving(deck, 0.15, new Vec3(0.5, 0, 0));
                    Holds.walk(pig, new Vec3(0.15, 0, 0));
                    edge(helper, deck, pig, space, 0);
                });
            });
        });
    }

    /** Waits until the pig's box is clear of the deck's edge (its middle more than half a block and its half width past 4.5), then lets it go. */
    private static void edge(GameTestHelper helper, HeldDecks.Deck deck, Entity pig, ServerLevel space, int waited) {
        Hold hold = Holds.of(pig);
        if (hold == null || waited > 200) {
            log("leave edge: never got clear of the deck");
            pig.discard();
            deck.remove(space);
            helper.succeed();
            return;
        }
        if (hold.feet.x - deck.top().x < 4.5 + 0.5 + 0.1) {
            helper.runAfterDelay(1, () -> edge(helper, deck, pig, space, waited + 1));
            return;
        }
        Vec3 speed = hold.worldSpeed();
        Vec3 at = pig.position();
        Holds.release(pig);
        double jump = pig.position().distanceTo(at);
        helper.runAfterDelay(1, () -> {
            Vec3 went = pig.position().subtract(at);
            log("leave edge: speed on leaving %.4f, went %.4f the next tick, %.4f off it, jumped %.6f on letting go", speed.length(), went.length(), went.subtract(speed).length(), jump);
            pig.discard();
            deck.remove(space);
            helper.succeed();
        });
    }

    /** A pig on a deck that spins and drifts is let go: it keeps the speed it had in the world, the deck's motion included, with no jump. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "hold_leave")
    public static void heldLeavingASpinningDeckBench(GameTestHelper helper) {
        BlockPos pos = new BlockPos(311_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Entity pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(3, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    HeldDecks.setMoving(deck, 0.15, new Vec3(0.5, 0, 0));
                    helper.runAfterDelay(20, () -> {
                        Vec3 speed = Holds.of(pig).worldSpeed();
                        Vec3 at = pig.position();
                        Holds.release(pig);
                        double jump = pig.position().distanceTo(at);
                        helper.runAfterDelay(1, () -> {
                            Vec3 went = pig.position().subtract(at);
                            log("leave standing: speed on leaving %.4f, went %.4f the next tick, %.4f off it, jumped %.6f on letting go", speed.length(), went.length(), went.subtract(speed).length(), jump);
                            pig.discard();
                            deck.remove(space);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }
}
