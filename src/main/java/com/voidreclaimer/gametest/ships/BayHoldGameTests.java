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
import java.util.UUID;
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
     * A deck with no Helm cannot be thrust out, so the bay's screen and its use line say to press Let go (bay-no-helm-line; bay-let-go); a frame
     * block broken lets it go too; once a Helm stands on a held deck they say to thrust again.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aBaySaysHowToFreeAVesselWithNoHelmAndThatFreesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_600_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min(pos), max(pos), min(pos));
                String[] seen = new String[2];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                        .thenIdle(5)
                        .thenExecute(() -> {
                            seen[0] = howOut(bay);
                            space.setBlock(BlockPos.containing(deck.top()), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), 3);
                        })
                        .thenIdle(BayHolds.HELM_LOOK + 5)
                        .thenExecute(() -> {
                            seen[1] = howOut(bay);
                            space.removeBlock(max(pos), false);
                        })
                        .thenIdle(5)
                        .thenExecute(() -> {
                            Status after = bay.status();
                            boolean stepHolds = BayHolds.isHeld(space, deck.ship().getUniqueId());
                            deck.remove(space);
                            RepairBayGameTests.clear(space, min(pos), max(pos));
                            helper.assertTrue("let go, true".equals(seen[0]), "with no Helm aboard the bay says: " + seen[0]);
                            helper.assertTrue("thrust, false".equals(seen[1]), "with a Helm aboard the bay says: " + seen[1]);
                            helper.assertTrue(after == Status.OPEN && !stepHolds, "a frame block broken, the bay reads " + after + ", step holds " + stepHolds);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * The Let go button of the bay's screen (bay-let-go), pressed as a client sends it: from out of reach, by a spectator, or for a screen
     * that is not the one open, it does nothing; pressed at the bay it lets a held deck with no Helm go exactly as a computer's
     * {@code stop()}, and it is not held again while inside. Pressed with nothing held it does nothing, and {@code start()} takes it again.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theScreensLetGoButtonFreesTheVesselForAPlayerAtTheBay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_624_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min(pos), max(pos), min(pos));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, min(pos).getX() - 1.5, min(pos).getY(), min(pos).getZ() - 1.5);
                java.util.List<String> seen = new java.util.ArrayList<>();
                java.util.function.Consumer<String> look = what -> seen.add(what + ": " + bay.status().name().toLowerCase(Locale.ROOT)
                        + (BayHolds.isHeld(space, deck.ship().getUniqueId()) ? ", held" : ", free"));
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                        .thenExecute(() -> {
                            player.openMenu(bay);
                            int open = player.containerMenu.containerId;
                            Vec3 at = player.position();
                            player.teleportTo(space, at.x - 40, at.y, at.z, 0f, 0f);
                            press(player, open);
                            look.accept("far off");
                            // The packet asks for the reach first, so the menu's own check is seen only past it.
                            player.containerMenu.clickMenuButton(player, com.voidreclaimer.station.RepairBayMenu.LET_GO);
                            look.accept("far off, past the packet");
                            player.teleportTo(space, at.x, at.y, at.z, 0f, 0f);
                            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                            press(player, open);
                            look.accept("a spectator");
                            // The menu asks for itself too, whoever calls it.
                            player.containerMenu.clickMenuButton(player, com.voidreclaimer.station.RepairBayMenu.LET_GO);
                            look.accept("a spectator, past the packet");
                            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                            press(player, open + 1);
                            look.accept("another screen");
                            press(player, open);
                            look.accept("at the bay");
                        })
                        .thenIdle(10)
                        .thenExecute(() -> {
                            look.accept("later");
                            press(player, player.containerMenu.containerId);
                            look.accept("pressed again");
                            bay.start();
                            look.accept("started");
                            player.closeContainer();
                            TestPlayers.remove(player);
                            deck.remove(space);
                            RepairBayGameTests.clear(space, min(pos), max(pos));
                            List<String> expected = List.of("far off: holding, held", "far off, past the packet: holding, held", "a spectator: holding, held",
                                    "a spectator, past the packet: holding, held",
                                    "another screen: holding, held", "at the bay: let_go, free", "later: let_go, free", "pressed again: let_go, free",
                                    "started: holding, held");
                            helper.assertTrue(seen.equals(expected), "the Let go button: " + seen + ", not " + expected);
                        })
                        .thenSucceed();
            });
        });
    }

    /** The screen's Let go button pressed as a client sends it, for the screen numbered {@code screen}. */
    private static void press(ServerPlayer player, int screen) {
        player.connection.handleContainerButtonClick(new net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket(screen,
                com.voidreclaimer.station.RepairBayMenu.LET_GO));
    }

    /** The end of {@code bay}'s use line's key with what it names, and whether its screen is told the vessel inside is too fast. */
    private static String fastWords(RepairBayBlockEntity bay) {
        var line = (net.minecraft.network.chat.contents.TranslatableContents) bay.statusLine().getContents();
        return line.getKey().substring(line.getKey().lastIndexOf('.') + 1) + " " + java.util.Arrays.toString(line.getArgs())
                + ", screen " + com.voidreclaimer.station.RepairBayMenu.sent(bay).tooFast();
    }

    /** The way out {@code bay}'s use line names, and whether its screen is told the vessel has no Helm. */
    private static String howOut(RepairBayBlockEntity bay) {
        String key = ((net.minecraft.network.chat.contents.TranslatableContents) bay.statusLine().getContents()).getKey();
        return (key.endsWith("_no_helm") ? "let go" : "thrust") + ", " + com.voidreclaimer.station.RepairBayMenu.sent(bay).helmless();
    }

    /**
     * A deck moving at 10 blocks a second through a long bay is not taken (above {@code repairBay.captureSpeed}, 7): it keeps its speed, the
     * bay reads formed and {@code debug bay} names it too fast; slowed to 3 inside, it is taken and held still (bay-capture-speed).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDeckTooFastIsNotTakenUntilItSlows(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_546_008, 120, 8);
        BlockPos min = min(pos);
        BlockPos max = pos.offset(44, 4, 3);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos.offset(20, 0, 0), 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ShipSpeed.set(deck.ship(), new Vec3(10, 0, 0));
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min, max, min);
                Object[] seen = new Object[4];
                String[] said = new String[2];
                helper.startSequence()
                        .thenIdle(15)
                        .thenExecute(() -> {
                            seen[0] = bay.status() + ", held " + bay.held() + ", speed " + String.format(Locale.ROOT, "%.2f", deck.speed().length());
                            seen[1] = BaysReadout.lines(space, Vec3.atCenterOf(pos));
                            said[0] = fastWords(bay);
                            ShipSpeed.set(deck.ship(), new Vec3(3, 0, 0));
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "slowed to 3 the deck is not taken: " + bay.status()))
                        .thenExecute(() -> {
                            said[1] = fastWords(bay);
                            // Let go, then sent off at 10: a computer's start() leaves it let go (too_fast), not neither held nor let go.
                            bay.stop();
                            ShipSpeed.set(deck.ship(), new Vec3(10, 0, 0));
                        })
                        .thenIdle(3)
                        .thenExecute(() -> {
                            boolean tooFast = bay.tooFastToStart();
                            bay.start();
                            seen[2] = tooFast + " " + bay.held() + " " + bay.status();
                            ShipSpeed.set(deck.ship(), new Vec3(3, 0, 0));
                        })
                        .thenIdle(3)
                        .thenExecute(() -> {
                            boolean tooFast = bay.tooFastToStart();
                            bay.start();
                            seen[3] = tooFast + " " + bay.status();
                        })
                        .thenIdle(10)
                        .thenExecute(() -> {
                            helper.assertTrue("true null LET_GO".equals(seen[2]), "start() at 10 blocks a second (too fast, held, status): " + seen[2]);
                            helper.assertTrue("false HOLDING".equals(seen[3]), "start() at 3 blocks a second (too fast, status): " + seen[3]);
                            double speed = deck.speed().length();
                            boolean ours = deck.ship().getUniqueId().equals(bay.held());
                            deck.remove(space);
                            RepairBayGameTests.clear(space, min, max);
                            helper.assertTrue(seen[0].equals("FORMED, held null, speed 10.00"), "at 10 blocks a second the bay and deck read " + seen[0]);
                            helper.assertTrue("too_fast [7], screen true".equals(said[0]), "with the deck at 10 blocks a second the bay says: " + said[0]);
                            helper.assertTrue(said[1].endsWith("screen false") && !said[1].startsWith("too_fast"), "with the deck held the bay says: " + said[1]);
                            @SuppressWarnings("unchecked")
                            List<String> lines = (List<String>) seen[1];
                            helper.assertTrue(lines.stream().anyMatch(line -> line.contains("Too fast to take (above 7.0 blocks a second)") && line.contains("at 10.0 blocks a second")),
                                    "debug bay does not name the deck too fast: " + lines);
                            helper.assertTrue(ours && speed < 0.01, "slowed, the deck is held " + ours + " at speed " + speed);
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

    /**
     * Part of the frame not loaded (bay-unloaded-hold): a bay whose box runs east into a chunk beyond the test's area, loaded by a forced
     * ticket while the deck is taken, then let unload, reads {@code UNLOADED}. It stays formed and keeps holding its deck through its looks;
     * and a deck a computer's {@code stop()} let go stays let go through such a spell, not held again once the far chunk is back.
     */
    @GameTest(template = "empty", timeoutTicks = 1500)
    public static void aBayWithPartOfItsFrameUnloadedKeepsItsHoldAndItsLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_515_008, 120, 8);
        BlockPos min = min(pos);
        // Five chunks east of the deck's: past the entity-ticking area's loaded ring (three chunks), so only its own ticket loads it.
        int farChunk = (pos.getX() >> 4) + 5;
        BlockPos max = new BlockPos((farChunk << 4) + 2, max(pos).getY(), max(pos).getZ());
        int chunkZ = pos.getZ() >> 4;
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            space.setChunkForced(farChunk, chunkZ, true);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min, max, min);
                UUID id = deck.ship().getUniqueId();
                Runnable cleanUp = () -> {
                    deck.remove(space);
                    space.setChunkForced(farChunk, chunkZ, true);
                    RepairBayGameTests.clear(space, min, max);
                    space.setChunkForced(farChunk, chunkZ, false);
                };
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                        .thenExecute(() -> space.setChunkForced(farChunk, chunkZ, false))
                        .thenWaitUntil(() -> helper.assertTrue(!loaded(space, max), "the far chunk is still loaded"))
                        .thenExecute(bay::recheck)
                        .thenIdle(45) // past the bay's look every 40 ticks while unloaded (RepairBayBlockEntity.UNLOADED_LOOK)
                        .thenExecute(() -> {
                            Status status = bay.status();
                            boolean ours = id.equals(bay.held());
                            boolean stepHolds = BayHolds.isHeld(space, id);
                            if (status != Status.UNLOADED || !bay.isFormed() || !ours || !stepHolds) {
                                String facts = status + " (formed " + bay.isFormed() + ", at " + bay.at() + "), names " + bay.held() + ", the step holds "
                                        + stepHolds;
                                cleanUp.run();
                                helper.fail("the bay with part of its frame unloaded let its deck go: " + facts);
                            }
                            space.setChunkForced(farChunk, chunkZ, true);
                            space.getChunk(farChunk - 1, chunkZ); // the box's two far chunks loaded here and now: the ticket alone loads them off-thread, later
                            space.getChunk(farChunk, chunkZ);
                            bay.recheck();
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING && id.equals(bay.held()),
                                "the far chunk back, the bay does not hold the deck: " + bay.status()))
                        .thenExecute(() -> {
                            helper.assertTrue(bay.stop(), "stop() let nothing go");
                            space.setChunkForced(farChunk, chunkZ, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(!loaded(space, max), "the far chunk is still loaded"))
                        .thenExecute(bay::recheck)
                        .thenIdle(45)
                        .thenExecute(() -> {
                            Status unloaded = bay.status();
                            space.setChunkForced(farChunk, chunkZ, true);
                            space.getChunk(farChunk - 1, chunkZ); // the box's two far chunks loaded here and now: the ticket alone loads them off-thread, later
                            space.getChunk(farChunk, chunkZ);
                            bay.recheck();
                            if (unloaded != Status.UNLOADED) {
                                cleanUp.run();
                                helper.fail("unloaded again the bay reads " + unloaded);
                            }
                        })
                        .thenIdle(5)
                        .thenExecute(() -> {
                            Status status = bay.status();
                            UUID held = bay.held();
                            boolean stepHolds = BayHolds.isHeld(space, id);
                            cleanUp.run();
                            helper.assertTrue(status == Status.LET_GO && held == null && !stepHolds,
                                    "the deck stop() let go is held again after a spell with part of the frame unloaded: " + status + ", names " + held
                                            + ", step holds " + stepHolds);
                        })
                        .thenSucceed();
            });
        });
    }

    /** The batch of the catch-up test below, which turns the orbit catch-up on and puts it back after. */
    private static final String CATCH_UP = "bay_catch_up";

    @net.minecraft.gametest.framework.AfterBatch(batch = CATCH_UP)
    public static void afterCatchUp(ServerLevel level) {
        com.voidreclaimer.Config.SHIP_CATCH_UP_ORBITS.set(com.voidreclaimer.Config.SHIP_CATCH_UP_ORBITS.getDefault());
    }

    /**
     * A vessel a bay keeps is not flown on by the orbit catch-up before the bay has judged it (bay-hold-joined-after-reload): a bay formed
     * as saved, with part of its frame not loaded, judges nothing, as one does right after a reload until it sees its whole frame, so a
     * deck inside its box is not held yet; woken as if back from time away, the deck stays where it woke as joined, not for want of a
     * black hole (the catch-up asks {@code BayHolds.heldOrKept}).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = CATCH_UP)
    public static void aDeckInABaysBoxWokenBeforeTheBayJudgesStaysWhereItWoke(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_549_008, 120, 8);
        BlockPos min = min(pos);
        // Five chunks east of the deck's, as in the unloaded-frame test above: only its own ticket loads it.
        int farChunk = (pos.getX() >> 4) + 5;
        BlockPos max = new BlockPos((farChunk << 4) + 2, max(pos).getY(), max(pos).getZ());
        int chunkZ = pos.getZ() >> 4;
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            space.setChunkForced(farChunk, chunkZ, true);
            RepairBayBlockEntity bay = RepairBayGameTests.build(space, min, max, min);
            HeldDecks.Deck[] deck = new HeldDecks.Deck[1];
            Runnable cleanUp = () -> {
                if (deck[0] != null) {
                    deck[0].remove(space);
                }
                space.setChunkForced(farChunk, chunkZ, true);
                RepairBayGameTests.clear(space, min, max);
                space.setChunkForced(farChunk, chunkZ, false);
                afterCatchUp(space);
            };
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(bay.isFormed(), "the bay did not form: " + bay.status()))
                    .thenExecute(() -> space.setChunkForced(farChunk, chunkZ, false))
                    .thenWaitUntil(() -> helper.assertTrue(!loaded(space, max), "the far chunk is still loaded"))
                    .thenExecute(bay::recheck)
                    .thenIdle(45) // past the bay's look every 40 ticks while unloaded (RepairBayBlockEntity.UNLOADED_LOOK)
                    .thenExecute(() -> {
                        if (bay.status() != Status.UNLOADED || !bay.isFormed()) {
                            cleanUp.run();
                            helper.fail("the bay with part of its frame unloaded reads " + bay.status() + ", formed " + bay.isFormed());
                        }
                        // Clearing nothing past the deck: the default clear reaches the frame's edges round it.
                        deck[0] = HeldDecks.build(space, pos, 1, 0, new Quaterniond(), (level, top) -> {});
                    })
                    .thenIdle(5)
                    .thenExecute(() -> {
                        UUID id = deck[0].ship().getUniqueId();
                        if (BayHolds.isHeld(space, id) || id.equals(bay.held())) {
                            cleanUp.run();
                            helper.fail("the bay holds the deck while part of its frame is unloaded: " + bay.status());
                        }
                        com.voidreclaimer.Config.SHIP_CATCH_UP_ORBITS.set(true);
                        com.voidreclaimer.ship.motion.ShipCatchUp.wokeAfter(space, deck[0].ship(), 200, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.ship.motion.ShipCatchUp.last(space, deck[0].ship().getUniqueId()).isPresent(),
                            "the deck's wake has no outcome yet"))
                    .thenExecute(() -> {
                        var outcome = com.voidreclaimer.ship.motion.ShipCatchUp.last(space, deck[0].ship().getUniqueId());
                        String facts = "would hold " + bay.wouldHold(space, deck[0].ship()) + ", bays " + com.voidreclaimer.station.RepairBays.view(space).size()
                                + ", status " + bay.status() + ", formed " + bay.isFormed() + ", removed " + bay.isRemoved() + ", same level " + (bay.getLevel() == space)
                                + ", bay chunk loaded " + loaded(space, min) + ", box " + bay.box() + ", hull " + com.voidreclaimer.station.BayRoom.hull(deck[0].ship(), null)
                                + ", entity there " + (space.getBlockEntity(min) == bay);
                        cleanUp.run();
                        helper.assertTrue(outcome.flatMap(com.voidreclaimer.ship.motion.ShipCatchUp.Outcome::stayed)
                                        .equals(java.util.Optional.of(com.voidreclaimer.ship.motion.ShipCatchUpRules.Reason.JOINED)),
                                "the deck's outcome is " + outcome + ", not a stay as joined; " + facts);
                    })
                    .thenSucceed();
        });
    }

    /** Whether the chunk at {@code pos} is loaded now; never loads it. */
    private static boolean loaded(ServerLevel space, BlockPos pos) {
        return space.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }
}
