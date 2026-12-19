package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.BaysReadout;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.IonThrusterBlock;
import com.voidreclaimer.ship.PilotInput;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.station.BayHolds;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A formed Repair Bay holding a vessel still (crash plan PR 7, bay-hold): the one vessel wholly inside its box is stopped every physics step,
 * a pilot's thrust held for the grace lets it go and it flies, a stray tap does not; a vessel half outside is not held, and two inside are a
 * crowd. Each box is 7 or 9 blocks a side, well inside one chunk of the test's forced area (setting a block at the edge of the loaded
 * chunks loads the next one).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayHoldGameTests {
    private BayHoldGameTests() {}

    /** A 7 a side box round a 3 x 3 deck at {@code pos}: two blocks below it, four above, three to each side. */
    private static BlockPos min(BlockPos pos) {
        return pos.offset(-3, -2, -3);
    }

    private static BlockPos max(BlockPos pos) {
        return pos.offset(3, 4, 3);
    }

    /** A deck drifting into nothing is held where the bay finds it: its speed taken away every step, and {@code debug bay} says so. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFormedBayHoldsADriftingDeckStill(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_510_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ShipSpeed.set(deck.ship(), new Vec3(0.5, 0, 0));
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min(pos), max(pos), min(pos));
                double[] heldAt = new double[1];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck inside it: " + bay.status()))
                        .thenExecute(() -> heldAt[0] = deck.world(deck.top()).x)
                        .thenIdle(40)
                        .thenExecute(() -> {
                            double moved = Math.abs(deck.world(deck.top()).x - heldAt[0]);
                            double speed = deck.speed().length();
                            boolean ours = deck.ship().getUniqueId().equals(bay.held());
                            boolean stepHolds = BayHolds.isHeld(space, deck.ship().getUniqueId());
                            boolean jumpRefused = Jumps.joined(space, deck.ship());
                            List<String> lines = BaysReadout.lines(space, Vec3.atCenterOf(pos));
                            deck.remove(space);
                            RepairBayGameTests.clear(space, min(pos), max(pos));
                            String facts = String.format(Locale.ROOT, "moved %.4f, speed %.4f b/s, held %s, step holds %s, jump refused %s, debug %s", moved, speed, ours,
                                    stepHolds, jumpRefused, lines);
                            helper.assertTrue(ours && stepHolds, "the bay names another vessel, or the step does not hold it: " + facts);
                            helper.assertTrue(jumpRefused, "a jump (or the portal) would take a vessel the bay holds: " + facts);
                            helper.assertTrue(speed < 0.01 && moved < 0.05, "the held deck drifts on: " + facts);
                            helper.assertTrue(lines.stream().anyMatch(line -> line.contains("held by the step: yes")), "debug bay does not say it holds: " + facts);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A pilot at the deck's Helm: a tap of a key shorter than the grace leaves the deck held; thrust held for it lets the deck go, it flies
     * out north under its own thruster, and once out the bay holds nothing (it was not taken again).
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aPilotThrustingLetsTheDeckGoAndItFliesOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_511_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        PilotInput forward = PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), 3);
                // In the deck's own layer, at its south edge, pushing north.
                BlockPos engine = top.below().south();
                level.setBlock(engine, ModBlocks.ION_THRUSTER.get().defaultBlockState().setValue(IonThrusterBlock.FACING, Direction.SOUTH), 3);
                ((ElectricThrusterBlockEntity) level.getBlockEntity(engine)).energy().receiveEnergy(8000, false);
            });
            helper.runAfterDelay(5, () -> {
                HelmBlockEntity helm = null;
                for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof HelmBlockEntity found) {
                        helm = found;
                    }
                }
                helper.assertTrue(helm != null, "no Helm aboard");
                Vec3 seat = deck.world(deck.top());
                ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
                helper.assertTrue(helm.seat(pilot), "the pilot could not sit at the Helm");
                pilot.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE);
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min(pos), max(pos), min(pos));
                double[] heldAt = new double[1];
                Runnable tidy = () -> {
                    TestPlayers.remove(pilot);
                    deck.remove(space);
                    RepairBayGameTests.clear(space, min(pos), max(pos));
                };
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                        .thenExecute(() -> {
                            heldAt[0] = deck.world(deck.top()).z;
                            pilot.setData(ModAttachments.PILOT_INPUT, forward);
                        })
                        .thenIdle(2)
                        .thenExecute(() -> pilot.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE))
                        .thenIdle(10)
                        .thenExecute(() -> {
                            if (bay.status() != Status.HOLDING) {
                                tidy.run();
                                helper.fail("a two-tick tap let the deck go: " + bay.status());
                            }
                            pilot.setData(ModAttachments.PILOT_INPUT, forward);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.LET_GO, "thrust held did not let the deck go: " + bay.status()))
                        .thenIdle(3)
                        .thenExecute(() -> {
                            if (bay.status() == Status.HOLDING) {
                                tidy.run();
                                helper.fail("the deck let go was taken again before it left the box");
                            }
                        })
                        .thenWaitUntil(() -> helper.assertTrue(heldAt[0] - deck.world(deck.top()).z > 4.5,
                                "the deck let go does not fly out north: " + (heldAt[0] - deck.world(deck.top()).z) + " blocks, " + bay.status()))
                        .thenExecute(() -> pilot.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE))
                        .thenIdle(2)
                        .thenExecute(() -> {
                            Status after = bay.status();
                            boolean stepHolds = BayHolds.isHeld(space, deck.ship().getUniqueId());
                            tidy.run();
                            helper.assertTrue(after == Status.FORMED && !stepHolds, "out of the box, the bay reads " + after + ", step holds " + stepHolds);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A small bay wholly inside a big one, a piloted deck inside both: one bay holds it and keeps it (the other skips a vessel another bay
     * holds, or the two took it from each other every tick and the thrust never counted up), and thrust held lets it go for both: neither
     * takes it again, and it flies out.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aDeckInNestedBaysIsHeldOnceAndLetGoByBoth(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_514_008, 120, 8);
        BlockPos bigMin = pos.offset(-5, -3, -5);
        BlockPos bigMax = pos.offset(5, 5, 5);
        ServerLevel space = TestPlayers.deepSpace(helper);
        PilotInput forward = PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), 3);
                BlockPos engine = top.below().south();
                level.setBlock(engine, ModBlocks.ION_THRUSTER.get().defaultBlockState().setValue(IonThrusterBlock.FACING, Direction.SOUTH), 3);
                ((ElectricThrusterBlockEntity) level.getBlockEntity(engine)).energy().receiveEnergy(8000, false);
            });
            helper.runAfterDelay(5, () -> {
                HelmBlockEntity helm = null;
                for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof HelmBlockEntity found) {
                        helm = found;
                    }
                }
                helper.assertTrue(helm != null, "no Helm aboard");
                Vec3 seat = deck.world(deck.top());
                ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
                helper.assertTrue(helm.seat(pilot), "the pilot could not sit at the Helm");
                pilot.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE);
                RepairBayBlockEntity big = RepairBayGameTests.build(space, bigMin, bigMax, bigMin);
                RepairBayBlockEntity small = RepairBayGameTests.build(space, min(pos), max(pos), min(pos));
                double[] heldAt = new double[1];
                Runnable tidy = () -> {
                    TestPlayers.remove(pilot);
                    deck.remove(space);
                    RepairBayGameTests.clear(space, bigMin, bigMax);
                };
                java.util.function.Supplier<String> facts = () -> "big " + big.status() + ", small " + small.status() + ", step holds "
                        + BayHolds.isHeld(space, deck.ship().getUniqueId());
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(big.isFormed() && small.isFormed()
                                && (big.status() == Status.HOLDING) != (small.status() == Status.HOLDING), "not one bay holding the deck: " + facts.get()))
                        .thenExecute(() -> {
                            heldAt[0] = deck.world(deck.top()).z;
                            pilot.setData(ModAttachments.PILOT_INPUT, forward);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(big.status() == Status.LET_GO && small.status() == Status.LET_GO,
                                "thrust held did not let the deck go in both bays: " + facts.get()))
                        .thenIdle(3)
                        .thenExecute(() -> {
                            if (big.status() == Status.HOLDING || small.status() == Status.HOLDING) {
                                String said = facts.get();
                                tidy.run();
                                helper.fail("the deck let go was taken again by a bay round it: " + said);
                            }
                        })
                        .thenWaitUntil(() -> helper.assertTrue(heldAt[0] - deck.world(deck.top()).z > 6.5,
                                "the deck let go does not fly out north: " + (heldAt[0] - deck.world(deck.top()).z) + " blocks, " + facts.get()))
                        .thenExecute(() -> pilot.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE))
                        .thenIdle(2)
                        .thenExecute(() -> {
                            String said = facts.get();
                            boolean anyHolds = big.held() != null || small.held() != null || BayHolds.isHeld(space, deck.ship().getUniqueId());
                            tidy.run();
                            helper.assertTrue(!anyHolds, "out of both boxes, a bay still holds the deck: " + said);
                        })
                        .thenSucceed();
            });
        });
    }

    /** A deck with half of it past the box's east face is not held: it drifts on. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDeckHalfOutsideIsNotHeld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_512_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos.east(3), 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ShipSpeed.set(deck.ship(), new Vec3(0, 0, 0.3));
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min(pos), max(pos), min(pos));
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.isFormed(), "the bay did not form: " + bay.status()))
                        .thenIdle(20)
                        .thenExecute(() -> {
                            Status status = bay.status();
                            double speed = deck.speed().length();
                            boolean stepHolds = BayHolds.isHeld(space, deck.ship().getUniqueId());
                            deck.remove(space);
                            RepairBayGameTests.clear(space, min(pos), max(pos));
                            helper.assertTrue(status == Status.FORMED && !stepHolds, "a deck half outside is held: " + status + ", step holds " + stepHolds);
                            helper.assertTrue(Math.abs(speed - 0.3) < 0.05, "the deck half outside lost its drift: " + speed);
                        })
                        .thenSucceed();
            });
        });
    }

    /** Two decks wholly inside are a crowd and neither is held; the other taken away, the one left is held. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void twoDecksInsideAreACrowd(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_513_008, 120, 8);
        BlockPos min = pos.offset(-4, -2, -4);
        BlockPos max = pos.offset(4, 4, 4);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck west = HeldDecks.build(space, pos.west(2), 1, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck east = HeldDecks.build(space, pos.east(2), 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min, max, min);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.isFormed(), "the bay did not form: " + bay.status()))
                        .thenIdle(3)
                        .thenExecute(() -> {
                            Status status = bay.status();
                            boolean held = bay.held() != null || BayHolds.isHeld(space, west.ship().getUniqueId()) || BayHolds.isHeld(space, east.ship().getUniqueId());
                            east.remove(space);
                            if (status != Status.CROWDED || held) {
                                west.remove(space);
                                RepairBayGameTests.clear(space, min, max);
                                helper.fail("two decks inside read " + status + ", one held " + held);
                            }
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING && west.ship().getUniqueId().equals(bay.held()),
                                "the deck left alone is not held: " + bay.status()))
                        .thenExecute(() -> {
                            west.remove(space);
                            RepairBayGameTests.clear(space, min, max);
                        })
                        .thenSucceed();
            });
        });
    }
}
