package com.voidreclaimer.gametest.ships;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.blockwear.WearCensus;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.RepairBayPeripheral;
import com.voidreclaimer.debug.BaysReadout;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotInput;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.BayCopies;
import com.voidreclaimer.station.BayCopy;
import com.voidreclaimer.station.BayHolds;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import dan200.computercraft.api.lua.LuaException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The Repair Bay's computer side and its addon event (crash plan PR 10, bay-cc): {@code getWork} counts what is left and what was done,
 * {@code stop} lets the held vessel go and {@code start} takes hold of it again unless its pilot thrusts, {@code getStatus} gives the held
 * vessel's copy, a vessel repaired tells {@code vr_repair_done} to a listening computer and gets its copy, and a copy owing blocks at the
 * end has them marked and put back before the bay lets go. Every {@code RepairBayEvent} is written down ({@link TestEventListeners#BAY_EVENTS}).
 * The rig is {@link BayWorkGameTests}': a 7 a side box round a 3 x 3 iron deck, the chest west of the bay and the Dust Tank north of it.
 * The peripheral's main-thread functions are called straight, as the closing tests call the Helm's.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayCCGameTests {
    private BayCCGameTests() {}

    private static List<String> watch(UUID vessel) {
        List<String> heard = new CopyOnWriteArrayList<>();
        TestEventListeners.BAY_EVENTS.put(vessel, heard);
        return heard;
    }

    /** What a listener reads of the bay's status in each Done and LetGo of {@code vessel}; a stop() inside each LetGo too. */
    private static List<String> statuses(UUID vessel) {
        List<String> read = new CopyOnWriteArrayList<>();
        TestEventListeners.BAY_STATUSES.put(vessel, read);
        TestEventListeners.BAY_STOP_IN_LET_GO.add(vessel);
        return read;
    }

    private static void unwatch(UUID vessel) {
        TestEventListeners.BAY_EVENTS.remove(vessel);
        TestEventListeners.BAY_STATUSES.remove(vessel);
        TestEventListeners.BAY_STOP_IN_LET_GO.remove(vessel);
    }

    private static Object listen(ServerLevel space, BlockPos bay, CCPeripheralGameTests.TestComputer computer, String function) {
        try {
            return CCPeripheralGameTests.Lookup.of(space, bay).call(computer, function)[0];
        } catch (LuaException e) {
            throw new IllegalStateException(function + "() failed", e);
        }
    }

    /**
     * A held deck with three failing platings and the ghost of a fourth, nothing to hand: {@code getWork} says 1 ghost and 3 cracks left,
     * nothing done, 2 seconds' work (1 + 9 steps at 8 a second), the bay's energy and what it lacks; given everything but energy for two
     * steps, it says two were done; repaired, it names no vessel and says the energy left.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void getWorkCountsWhatIsLeftAndWhatWasDone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_530_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = BayWorkGameTests.plating();
        RepairBayPeripheral lua = new RepairBayPeripheral();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                for (BlockPos crack : new BlockPos[] {top, top.north(), top.south()}) {
                    level.setBlock(crack, plating.defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
                }
                level.setBlock(top.east(), plating.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                Ghosts.breakLeaving(space, BayWorkGameTests.plot(deck, 1, 0), false, null);
                RepairBayBlockEntity bay = BayWorkGameTests.bay(space, pos);
                Object[] seen = new Object[5];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.SHORT, "with nothing to hand the bay is " + bay.status()))
                        .thenExecute(() -> {
                            seen[0] = lua.getWork(bay);
                            // A second call in the same second reads the same look of the vessel's blocks, not a walk of its own.
                            WearCensus.Look look = WearCensus.of(space, deck.ship(), Integer.MAX_VALUE);
                            lua.getWork(bay);
                            seen[4] = look == WearCensus.of(space, deck.ship(), Integer.MAX_VALUE);
                            seen[1] = lua.getStatus(bay).get("lack");
                            BayWorkGameTests.chest(space, pos).setItem(0, new ItemStack(plating, 1));
                            BayWorkGameTests.tank(space, pos).give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
                            bay.energy().receiveEnergy(400, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.energyShort() > 0 && bay.filled() + bay.mended() == 2,
                                "given 400 FE the bay is " + bay.status() + " after " + bay.filled() + " put back and " + bay.mended() + " mended"))
                        .thenExecute(() -> {
                            seen[2] = lua.getWork(bay);
                            bay.energy().receiveEnergy(1_800, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "given 1,800 FE more the bay is " + bay.status()
                                + ": " + BaysReadout.lines(space, Vec3.atCenterOf(pos))))
                        .thenExecute(() -> {
                            seen[3] = lua.getWork(bay);
                            BayWorkGameTests.tidy(space, pos, deck);
                            @SuppressWarnings("unchecked")
                            Map<String, Object> first = (Map<String, Object>) seen[0];
                            @SuppressWarnings("unchecked")
                            Map<String, Object> mid = (Map<String, Object>) seen[2];
                            @SuppressWarnings("unchecked")
                            Map<String, Object> end = (Map<String, Object>) seen[3];
                            helper.assertTrue(Integer.valueOf(1).equals(first.get("ghosts")) && Integer.valueOf(3).equals(first.get("cracks")),
                                    "at first getWork counts " + first.get("ghosts") + " ghosts and " + first.get("cracks") + " cracks, not 1 and 3: " + first);
                            helper.assertTrue(Integer.valueOf(2).equals(first.get("eta")), "10 steps at 8 a second take " + first.get("eta") + " s, not 2: " + first);
                            helper.assertTrue(Integer.valueOf(0).equals(first.get("putBack")) && Integer.valueOf(0).equals(first.get("mended"))
                                    && first.get("vessel") instanceof String, "at first getWork says " + first);
                            helper.assertTrue(Integer.valueOf(0).equals(first.get("fe")) && Integer.valueOf(16_000).equals(first.get("feMax"))
                                    && Integer.valueOf(200).equals(first.get("fePerBlock")) && Integer.valueOf(8).equals(first.get("blocksPerSecond")),
                                    "the bay's energy and pace read " + first);
                            helper.assertTrue(Boolean.TRUE.equals(seen[4]), "a second getWork in the same tick walked the vessel again");
                            helper.assertTrue(seen[1] != null && seen[1].equals(first.get("lack")), "getWork lacks " + first.get("lack") + ", getStatus " + seen[1]);
                            int midDone = (Integer) mid.get("putBack") + (Integer) mid.get("mended");
                            int midLeft = (Integer) mid.get("ghosts") + (Integer) mid.get("cracks");
                            helper.assertTrue(midDone == 2 && Map.of("energy", 200).equals(mid.get("lack")) && Integer.valueOf(0).equals(mid.get("fe")),
                                    "after two steps getWork says " + mid);
                            helper.assertTrue(midLeft >= 3 && midLeft <= 4, "after two steps getWork counts " + midLeft + " blocks left: " + mid);
                            helper.assertTrue(!end.containsKey("vessel") && !end.containsKey("ghosts") && Integer.valueOf(200).equals(end.get("fe")),
                                    "repaired and let go, getWork says " + end);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * The rig of {@link #getWorkCountsWhatIsLeftAndWhatWasDone}, a computer listening: with nothing to hand it is told
     * {@code vr_repair_short} with the lack {@code getWork} gives; given everything but energy, told again with {@code {energy = 200}};
     * fed 200 FE every 4 ticks it goes short after every block but is not told again; repaired, told {@code vr_repair_done}. The addon
     * event hears each short, the bay reading short as it is told.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBayGoingShortTellsItsComputerOncePerWant(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_545_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = BayWorkGameTests.plating();
        RepairBayPeripheral lua = new RepairBayPeripheral();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                for (BlockPos crack : new BlockPos[] {top, top.north(), top.south()}) {
                    level.setBlock(crack, plating.defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
                }
                level.setBlock(top.east(), plating.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                Ghosts.breakLeaving(space, BayWorkGameTests.plot(deck, 1, 0), false, null);
                UUID vessel = deck.ship().getUniqueId();
                List<String> shorts = new CopyOnWriteArrayList<>();
                TestEventListeners.BAY_SHORTS.put(vessel, shorts);
                RepairBayBlockEntity bay = BayWorkGameTests.bay(space, pos);
                CCPeripheralGameTests.TestComputer told = new CCPeripheralGameTests.TestComputer("left");
                listen(space, BayWorkGameTests.min(pos), told, "listen");
                Object[] seen = new Object[1];
                int[] ticks = {0};
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.SHORT && told.events.size() == 1,
                                "with nothing to hand the bay is " + bay.status() + ", its computer told " + told.events.size() + " events"))
                        .thenExecute(() -> {
                            seen[0] = lua.getWork(bay).get("lack");
                            BayWorkGameTests.chest(space, pos).setItem(0, new ItemStack(plating, 1));
                            BayWorkGameTests.tank(space, pos).give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.energyShort() > 0 && told.events.size() == 2,
                                "given everything but energy the bay is " + bay.status() + ", its computer told " + told.events.size() + " events"))
                        .thenExecuteFor(48, () -> {
                            if (ticks[0]++ % 4 == 0) {
                                bay.energy().receiveEnergy(200, false);
                            }
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "fed 200 FE every 4 ticks the bay is " + bay.status()
                                + ": " + BaysReadout.lines(space, Vec3.atCenterOf(pos))))
                        .thenExecute(() -> {
                            String name = deck.ship().getName() == null ? "" : deck.ship().getName();
                            List<String> toldEvents = told.events.stream().map(Arrays::toString).toList();
                            List<String> heard = List.copyOf(shorts);
                            TestEventListeners.BAY_SHORTS.remove(vessel);
                            listen(space, BayWorkGameTests.min(pos), told, "stopListening");
                            BayWorkGameTests.tidy(space, pos, deck);
                            helper.assertTrue(seen[0] instanceof Map<?, ?> lack && lack.size() == 1, "getWork gave no lack: " + seen[0]);
                            List<String> want = List.of(Arrays.toString(new Object[] {CCEventBridge.REPAIR_SHORT, "left", name, seen[0]}),
                                    Arrays.toString(new Object[] {CCEventBridge.REPAIR_SHORT, "left", name, Map.of("energy", 200)}),
                                    Arrays.toString(new Object[] {CCEventBridge.REPAIR_DONE, "left", name, 1, 9}));
                            helper.assertTrue(toldEvents.equals(want), "the listening computer was told " + toldEvents + ", not " + want);
                            Map<?, ?> lack = (Map<?, ?>) seen[0];
                            String first = lack.entrySet().iterator().next().getKey() + ":" + lack.values().iterator().next();
                            helper.assertTrue(heard.equals(List.of("short " + first + " short", "short energy:200 short")), "the addon event heard " + heard);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A clean deck with a seated pilot: held, its copy in {@code getStatus}; {@code stop} lets it go and it stays let go; {@code start} holds
     * it again; stopped again with the pilot thrusting, {@code start} answers {@code pilot_thrusting} and it stays let go. The addon event
     * hears each hold and each let-go, by a computer, by thrust, and lost when the deck is removed; a listener reads the bay let go in each,
     * and its stop() inside each finds nothing held (no second let-go).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void stopLetsGoAndStartTakesHoldAgainUnlessThePilotThrusts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_531_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        RepairBayPeripheral lua = new RepairBayPeripheral();
        PilotInput forward = PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(),
                    (level, top) -> level.setBlock(top, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), 3));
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
                UUID vessel = deck.ship().getUniqueId();
                List<String> heard = watch(vessel);
                List<String> statuses = statuses(vessel);
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, BayWorkGameTests.min(pos), BayWorkGameTests.max(pos), BayWorkGameTests.min(pos));
                List<String> said = new ArrayList<>();
                Object[] copy = new Object[1];
                // Read before the deck is removed: a vessel removed for good loses its copy.
                BayCopy[] kept = new BayCopy[1];
                Runnable tidy = () -> {
                    unwatch(vessel);
                    TestPlayers.remove(pilot);
                    if (!deck.ship().isRemoved()) {
                        deck.remove(space);
                    }
                    RepairBayGameTests.clear(space, BayWorkGameTests.min(pos), BayWorkGameTests.max(pos));
                };
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                        .thenExecute(() -> {
                            copy[0] = lua.getStatus(bay).get("copy");
                            said.add(lua.stop(bay));
                            said.add(String.valueOf(BayHolds.isHeld(space, vessel)));
                        })
                        .thenIdle(5)
                        .thenExecute(() -> {
                            said.add(lua.getStatus(bay).get("status").toString());
                            said.add(lua.start(bay));
                            said.add(String.valueOf(BayHolds.isHeld(space, vessel)));
                        })
                        .thenIdle(5)
                        .thenExecute(() -> {
                            said.add(lua.getStatus(bay).get("status").toString());
                            said.add(lua.stop(bay));
                            pilot.setData(ModAttachments.PILOT_INPUT, forward);
                            said.add(lua.start(bay));
                        })
                        .thenIdle(3)
                        .thenExecute(() -> {
                            said.add(lua.getStatus(bay).get("status").toString());
                            kept[0] = BayCopies.of(space, vessel).orElse(null);
                            pilot.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE);
                            said.add(lua.start(bay));
                            // The thrust's let-go: told after the bay let go, and a stop() inside it finds nothing held.
                            pilot.setData(ModAttachments.PILOT_INPUT, forward);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.LET_GO, "thrust held did not let the deck go: " + bay.status()))
                        .thenExecute(() -> {
                            pilot.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE);
                            said.add(lua.start(bay));
                            // Gone while held: the bay lets it go, lost.
                            deck.remove(space);
                        })
                        .thenIdle(3)
                        .thenExecute(() -> {
                            said.add(lua.stop(bay));
                            List<String> events = List.copyOf(heard);
                            List<String> read = List.copyOf(statuses);
                            tidy.run();
                            List<String> expected = List.of("let_go", "false", "let_go", "holding", "true", "holding", "let_go", "pilot_thrusting",
                                    "let_go", "holding", "holding", "formed");
                            helper.assertTrue(said.equals(expected), "the bay answered " + said + ", not " + expected);
                            helper.assertTrue(events.equals(List.of("taken", "let_go computer", "taken", "let_go computer", "taken", "let_go thrust",
                                    "taken", "let_go lost")), "the addon event heard " + events);
                            helper.assertTrue(read.equals(List.of("let_go let_go", "let_go let_go", "let_go let_go", "let_go formed")),
                                    "a listener read the bay's status as " + read);
                            // Taken again when start() held it again: the blocks and owed stay, the time is the new hold's.
                            helper.assertTrue(kept[0] != null && copy[0] instanceof Map<?, ?> given && Integer.valueOf(kept[0].size()).equals(given.get("blocks"))
                                    && Boolean.FALSE.equals(given.get("owed")) && given.get("savedAt") instanceof Long,
                                    "getStatus gives the copy as " + copy[0] + ", the bay keeps " + (kept[0] == null ? "none" : kept[0].size() + " blocks"));
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * {@code start()} with a second deck moved in: it answers crowded, and the first, let go by {@code stop()}, stays let go once the other
     * has gone (bay-cc-start-crowded-unmarks). The race the fix closes (a vessel in since the bay's last look) can't be staged: Sable moves
     * a teleported deck before the bay's next look, so the bay has seen it when the sequence runs; {@code start()} looks afresh anyway.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void startWithASecondVesselInKeepsTheFirstLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_535_008, 120, 8);
        BlockPos min = pos.offset(-3, -2, -3);
        BlockPos max = pos.offset(9, 4, 3);
        ServerLevel space = TestPlayers.deepSpace(helper);
        RepairBayPeripheral lua = new RepairBayPeripheral();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck first = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> { });
            RepairBayBlockEntity bay = RepairBayGameTests.build(space, min, max, min);
            // Out of the box at first, so the bay never sees it until it is moved in.
            HeldDecks.Deck[] second = {HeldDecks.build(space, pos.offset(24, 0, 0), 1, 0, new Quaterniond(), (level, top) -> { })};
            List<String> said = new ArrayList<>();
            Runnable tidy = () -> {
                for (HeldDecks.Deck deck : new HeldDecks.Deck[] {first, second[0]}) {
                    if (deck != null && !deck.ship().isRemoved()) {
                        deck.remove(space);
                    }
                }
                RepairBayGameTests.clear(space, min, max);
            };
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                    .thenIdle(3)
                    .thenExecute(() -> {
                        said.add(lua.stop(bay));
                        // Moved in, as a second vessel flying in while the first waits let go.
                        ServerSubLevel ship = second[0].ship();
                        RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()).add(-18, 0, 0), new Quaterniond());
                    })
                    .thenIdle(1)
                    .thenExecute(() -> {
                        said.add(lua.getStatus(bay).get("status").toString());
                        said.add(lua.start(bay));
                        said.add(String.valueOf(BayHolds.isHeld(space, first.ship().getUniqueId())));
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        said.add(lua.getStatus(bay).get("status").toString());
                        second[0].remove(space);
                    })
                    .thenIdle(5)
                    .thenExecute(() -> {
                        said.add(lua.getStatus(bay).get("status").toString());
                        said.add(String.valueOf(BayHolds.isHeld(space, first.ship().getUniqueId())));
                        tidy.run();
                        List<String> expected = List.of("let_go", "crowded", "crowded", "false", "crowded", "let_go", "false");
                        helper.assertTrue(said.equals(expected), "the bay answered " + said + ", not " + expected);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A deck that came in with a ghost and no copy: repaired, a listening computer is told {@code vr_repair_done} with its name, 1 put back
     * and 0 mended, one that stopped listening is not, the copy is taken now, and the addon event hears it taken, done and let go; started
     * again, the repaired deck is held and stays held (its work counted afresh, so not done at once); its frame opened, it is let go, lost.
     * A listener reads the bay done in Done and let go in each LetGo.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRepairedVesselTellsItsComputerAndGetsItsCopy(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_532_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = BayWorkGameTests.plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top.east(), plating.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                Ghosts.breakLeaving(space, BayWorkGameTests.plot(deck, 1, 0), false, null);
                UUID vessel = deck.ship().getUniqueId();
                BayCopies.forget(space, vessel);
                List<String> heard = watch(vessel);
                List<String> statuses = statuses(vessel);
                RepairBayBlockEntity bay = BayWorkGameTests.bay(space, pos);
                BlockPos at = BayWorkGameTests.min(pos);
                CCPeripheralGameTests.TestComputer told = new CCPeripheralGameTests.TestComputer("left");
                CCPeripheralGameTests.TestComputer gone = new CCPeripheralGameTests.TestComputer("right");
                Object[] seen = new Object[6];
                seen[0] = listen(space, at, told, "listen");
                listen(space, at, gone, "listen");
                seen[1] = listen(space, at, gone, "stopListening");
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.SHORT, "the bay is " + bay.status()))
                        .thenExecute(() -> {
                            seen[2] = bay.copied() == null ? null : bay.copied().kind();
                            BayWorkGameTests.chest(space, pos).setItem(0, new ItemStack(plating, 1));
                            bay.energy().receiveEnergy(1_000, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()))
                        .thenExecute(() -> {
                            // Read before start() holds it again, which takes the copy once more.
                            seen[4] = bay.copied() == null ? null : bay.copied().kind();
                            seen[5] = BayCopies.of(space, vessel).isPresent();
                            seen[3] = new RepairBayPeripheral().start(bay);
                        })
                        .thenIdle(30)
                        .thenExecute(() -> {
                            seen[3] = seen[3] + " then " + bay.status();
                            // The frame opened while it holds: let go, lost.
                            space.setBlock(BayWorkGameTests.max(pos), Blocks.AIR.defaultBlockState(), 3);
                        })
                        .thenIdle(3)
                        .thenExecute(() -> {
                            String restarted = seen[3].toString();
                            List<String> events = List.copyOf(heard);
                            Object after = seen[4];
                            boolean kept = Boolean.TRUE.equals(seen[5]);
                            String name = deck.ship().getName() == null ? "" : deck.ship().getName();
                            List<String> toldEvents = told.events.stream().map(Arrays::toString).toList();
                            int goneTold = gone.events.size();
                            List<String> read = List.copyOf(statuses);
                            unwatch(vessel);
                            BayCopies.forget(space, vessel);
                            BayWorkGameTests.tidy(space, pos, deck);
                            helper.assertTrue(Boolean.TRUE.equals(seen[0]) && Boolean.TRUE.equals(seen[1]), "listen and stopListening answered " + seen[0] + ", " + seen[1]);
                            String shortOf = Arrays.toString(new Object[] {CCEventBridge.REPAIR_SHORT, "left", name,
                                    Map.of("item", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(plating.asItem()).toString())});
                            helper.assertTrue(toldEvents.equals(List.of(shortOf, Arrays.toString(new Object[] {CCEventBridge.REPAIR_DONE, "left", name, 1, 0}))),
                                    "the listening computer was told " + toldEvents);
                            helper.assertTrue(goneTold == 0, "a computer that stopped listening was told " + gone.events.size() + " events");
                            helper.assertTrue(seen[2] == BayCopies.Kind.NO_COPY && after == BayCopies.Kind.SAVED && kept,
                                    "the copy at the hold was " + seen[2] + ", once repaired " + after + ", kept " + kept);
                            helper.assertTrue(restarted.equals("holding then HOLDING"), "started again once repaired, the bay is " + restarted);
                            helper.assertTrue(events.equals(List.of("taken", "done 1 0", "let_go done", "taken", "let_go lost")), "the addon event heard " + events);
                            helper.assertTrue(read.equals(List.of("done done", "let_go done", "let_go open")), "a listener read the bay's status as " + read);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A clean deck held, its copy taken, then made to owe blocks: one plating broken to a ghost and another taken away outright. Once the
     * ghost is put back the copy marks the one owed, the bay stays and puts it back too, and only then is done (2 put back) and lets go
     * with the copy owing nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aCopyOwingBlocksAtTheEndHasThemPutBackBeforeTheBayLetsGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_533_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = BayWorkGameTests.plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top.east(), plating.defaultBlockState(), 3);
                level.setBlock(top.west(), plating.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                UUID vessel = deck.ship().getUniqueId();
                BayCopies.forget(space, vessel);
                List<String> heard = watch(vessel);
                BlockPos ghost = BayWorkGameTests.plot(deck, 1, 0);
                BlockPos owed = BayWorkGameTests.plot(deck, -1, 0);
                RepairBayBlockEntity bay = BayWorkGameTests.bay(space, pos);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING && BayCopies.of(space, vessel).isPresent(),
                                "the bay is " + bay.status() + ", copy " + BayCopies.of(space, vessel).isPresent()))
                        .thenExecute(() -> {
                            BayCopies.put(space, vessel, BayCopies.of(space, vessel).orElseThrow().owing(true));
                            space.setBlock(owed, Blocks.AIR.defaultBlockState(), 3);
                            Ghosts.breakLeaving(space, ghost, false, null);
                            BayWorkGameTests.chest(space, pos).setItem(0, new ItemStack(plating, 2));
                            bay.energy().receiveEnergy(1_000, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()
                                + ": " + BaysReadout.lines(space, Vec3.atCenterOf(pos))))
                        .thenExecute(() -> {
                            List<String> events = List.copyOf(heard);
                            boolean bothBack = space.getBlockState(ghost).is(plating) && space.getBlockState(owed).is(plating);
                            Boolean owes = BayCopies.of(space, vessel).map(BayCopy::owed).orElse(null);
                            unwatch(vessel);
                            BayCopies.forget(space, vessel);
                            BayWorkGameTests.tidy(space, pos, deck);
                            helper.assertTrue(bothBack, "the ghost and the owed plating are not both back");
                            helper.assertTrue(Boolean.FALSE.equals(owes), "the copy owes " + owes);
                            helper.assertTrue(events.equals(List.of("taken", "done 2 0", "let_go done")), "the addon event heard " + events);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * The done look marks blocks the copy owes at most once a hold: a deck whose copy keeps owing a plating whose mark is dropped each time
     * (as the next look drops a mark it finds cut off) is marked once, then done and let go, not held for ever (review, 2026-12-19).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theDoneLookMarksOwedBlocksOnceAHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_534_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = BayWorkGameTests.plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top.east(), plating.defaultBlockState(), 3);
                level.setBlock(top.west(), plating.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                UUID vessel = deck.ship().getUniqueId();
                BayCopies.forget(space, vessel);
                List<String> heard = watch(vessel);
                BlockPos ghost = BayWorkGameTests.plot(deck, 1, 0);
                BlockPos owed = BayWorkGameTests.plot(deck, -1, 0);
                RepairBayBlockEntity bay = BayWorkGameTests.bay(space, pos);
                int[] dropped = new int[1];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING && BayCopies.of(space, vessel).isPresent(),
                                "the bay is " + bay.status() + ", copy " + BayCopies.of(space, vessel).isPresent()))
                        .thenExecute(() -> {
                            BayCopies.put(space, vessel, BayCopies.of(space, vessel).orElseThrow().owing(true));
                            space.setBlock(owed, Blocks.AIR.defaultBlockState(), 3);
                            Ghosts.breakLeaving(space, ghost, false, null);
                            BayWorkGameTests.chest(space, pos).setItem(0, new ItemStack(plating, 2));
                            bay.energy().receiveEnergy(1_000, false);
                        })
                        .thenWaitUntil(() -> {
                            if (bay.status() == Status.DONE) {
                                return;
                            }
                            // Once the first ghost is back, every mark of the owed plating is dropped and the copy owes it again.
                            if (bay.filled() > 0 && Ghosts.of(space, vessel).containsKey(owed)) {
                                Ghosts.forget(space, vessel);
                                dropped[0]++;
                            }
                            BayCopies.of(space, vessel).filter(copy -> !copy.owed()).ifPresent(copy -> BayCopies.put(space, vessel, copy.owing(true)));
                            helper.fail("the bay is " + bay.status() + " after " + dropped[0] + " marks dropped");
                        })
                        .thenExecute(() -> {
                            List<String> events = List.copyOf(heard);
                            int marks = dropped[0];
                            unwatch(vessel);
                            BayCopies.forget(space, vessel);
                            BayWorkGameTests.tidy(space, pos, deck);
                            helper.assertTrue(marks == 1, "the bay stayed for " + marks + " dropped marks of the owed plating, not 1");
                            helper.assertTrue(events.equals(List.of("taken", "done 1 0", "let_go done")), "the addon event heard " + events);
                        })
                        .thenSucceed();
            });
        });
    }
}
