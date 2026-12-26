package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.DockFillGameTests.CLAMP;

import com.voidreclaimer.compat.cc.DockingClampPeripheral;
import com.voidreclaimer.display.ReadoutKinds;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.ships.DockFillGameTests.Rig;
import com.voidreclaimer.hull.BunkBlock;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.hull.SharedCharge;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.PropulsionThrusters;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockCharge.State;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import com.voidreclaimer.station.HangarCradleBlockEntity;
import com.voidreclaimer.station.HangarRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Forge Energy given to a Docking Clamp, a Docking Collar or a Hangar Cradle charges the vessel it holds ({@code station/DockCharge}): only that
 * vessel, what is taken is what its blocks gain, and none comes back out.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class DockChargeGameTests {
    /** What a Hull Battery holds, and takes from one source at a time, and what a gyroscope holds, by the config's defaults. */
    private static final int BATTERY = 100_000, RATE = 1_000, GYRO = 8_000;
    private static final int SUPPLY = 50_000;

    /** A conduit on the clamp and the station's battery on that; and a place that touches the clamp and is the station's own. */
    private static final BlockPos CABLE = CLAMP.above(), SOURCE = CLAMP.above(2), BESIDE = CLAMP.west();

    private DockChargeGameTests() {}

    /**
     * A battery gives its power down a conduit to the clamp. With nothing docked none leaves the station; docked, a battery six blocks behind the
     * bow is charged and the station's own gyroscope beside the clamp is not; let go, it stops, and every FE is in one of them.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aCableAtTheClampChargesABatteryDeepAboardAndNothingOfTheStations(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_971_000, 200, 3_000), deep = new BlockPos(0, 0, 9);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = DockFillGameTests.station(1);
            station.put(CABLE, conduit());
            station.put(SOURCE, battery());
            station.put(BESIDE, gyroscope());
            Rig rig = new Rig(helper, pos, station, DockFillGameTests.row(0, 3, 8, Map.of(deep, battery())));
            int[] left = new int[1];
            helper.startSequence().thenExecuteAfter(5, () -> shared(rig, SOURCE).changeStored(SUPPLY)).thenWaitUntil(() -> {
                PlotTicks.assertTicks(helper, rig.space, "the station's battery", rig.at(SOURCE), rig.at(CABLE));
                helper.assertTrue(shared(rig, CABLE).storedEnergy() > 0, "the conduit has no power");
            }).thenExecuteAfter(40, () -> {
                same(helper, SUPPLY, supply(rig), "FE in the station's battery and conduit with nothing docked");
                rig.dock(CLAMP);
            }).thenWaitUntil(() -> helper.assertTrue(stored(rig, deep) >= 5_000, "only " + stored(rig, deep) + " FE reached the vessel's battery")).thenExecute(() -> {
                left[0] = stored(rig, deep);
                same(helper, SUPPLY, left[0] + supply(rig), "FE in the two batteries and the conduit");
                same(helper, 0, stored(rig, BESIDE), "FE in the station's own gyroscope beside the clamp");
                rig.release(CLAMP);
            }).thenExecuteAfter(40, () -> {
                same(helper, left[0], rig.aboard(0, HullBatteryBlockEntity.class).storedEnergy(), "FE aboard two seconds after it left");
                same(helper, SUPPLY - left[0], supply(rig), "FE the station kept");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * To the unit: what an offer would do is what it does, and what the clamp says it took is what the vessel's blocks gained, by two faces in one
     * tick too. The batteries come before a gyroscope that is nearer. Nothing is taken undocked, in the tick it docks or as it leaves, nor comes
     * out for an empty battery of the station's.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void whatTheClampTakesIsWhatTheVesselGainsAndNoneComesOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_972_000, 200, 3_000), gyro = new BlockPos(1, 0, 3), near = new BlockPos(-1, 0, 5), far = new BlockPos(1, 0, 7);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = DockFillGameTests.station(1);
            station.put(BESIDE, battery());
            Rig rig = new Rig(helper, pos, station, DockFillGameTests.row(0, 3, 8, Map.of(gyro, gyroscope(), near, battery(), far, battery())));
            BlockPos[] aboard = {near, far, gyro};
            helper.startSequence().thenExecuteAfter(5, () -> {
                takes(helper, rig, Direction.UP, 500, 0, "with nothing docked");
                rig.dock(CLAMP);
                takes(helper, rig, Direction.UP, 500, 0, "in the tick it docked", aboard);
            }).thenWaitUntil(() -> assertCharges(helper, rig)).thenExecute(() -> {
                takes(helper, rig, Direction.UP, RATE + 500, RATE + 500, "with all empty", aboard);
                holds(helper, rig, RATE, 500, 0, aboard);
                takes(helper, rig, Direction.UP, 2 * RATE + 300, 2 * RATE + 300, "more than the batteries take from one source", aboard);
                holds(helper, rig, 2 * RATE, RATE + 500, 300, aboard);
                IEnergyStorage port = port(rig, Direction.UP);
                helper.assertTrue(!port.canExtract() && port.extractEnergy(RATE, true) == 0 && port.extractEnergy(RATE, false) == 0, "power came out of the clamp");
                holds(helper, rig, 2 * RATE, RATE + 500, 300, aboard);
                // Two sources in one tick, with less room than either brings.
                shared(rig, near).changeStored(BATTERY - 700 - stored(rig, near));
                shared(rig, far).changeStored(BATTERY - stored(rig, far));
                takes(helper, rig, Direction.UP, RATE, RATE, "by its top, with room for 700 in a battery", aboard);
                holds(helper, rig, BATTERY, BATTERY, 600, aboard);
                takes(helper, rig, Direction.EAST, GYRO, GYRO - 600, "by its side in the same tick", aboard);
                takes(helper, rig, Direction.UP, 1, 0, "when full", aboard);
            }).thenExecuteAfter(40, () -> {
                same(helper, 0, stored(rig, BESIDE), "FE in the station's empty battery beside a clamp that holds a full vessel");
                holds(helper, rig, BATTERY, BATTERY, GYRO, aboard);
                shared(rig, near).changeStored(-5_000);
                IEnergyStorage port = port(rig, Direction.UP);
                rig.release(CLAMP);
                same(helper, 0, port.receiveEnergy(RATE, true) + port.receiveEnergy(RATE, false), "FE taken in the tick it was let go");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * A battery of 2 by 2 by 2 blocks aboard comes apart as its vessel docks and joins a moment later: with power pushed at the clamp at every tick
     * it ends with what it had and what was taken. It counts as the one battery it is, so an offer is not told of its room eight times.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBatteryOfSeveralBlocksIsOneAndLosesNoneAsItDocks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_973_000, 200, 3_000), corner = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Block accumulator = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createaddition:modular_accumulator"));
            Rig rig = new Rig(helper, pos, DockFillGameTests.station(1));
            int[] total = new int[1];
            GameTestSequence steps = rig.vessels(helper.startSequence(), DockFillGameTests.row(0, 3, 4, DockFillGameTests.cube(corner, accumulator.defaultBlockState())))
                    .thenExecute(() -> {
                        List<IEnergyStorage> whole = stores(rig.space, rig.blocks(0, accumulator));
                        same(helper, 1, whole.size(), "batteries of 2 by 2 by 2 blocks before it docks");
                        total[0] = whole.getFirst().receiveEnergy(4_000, false);
                        helper.assertTrue(total[0] > 0, "the accumulator took no power");
                        rig.dock(CLAMP);
                    });
            DockFillGameTests.pushUntilWhole(steps, () -> total[0] += port(rig, Direction.UP).receiveEnergy(10, false),
                    () -> same(helper, 1, stores(rig.space, rig.at(corner, 2)).size(), "batteries of the eight blocks, once docked"));
            steps.thenExecute(() -> {
                IEnergyStorage whole = stores(rig.space, rig.at(corner, 2)).getFirst();
                same(helper, total[0], whole.getEnergyStored(), "FE in it, of what it had and what the clamp took");
                IEnergyStorage port = port(rig, Direction.UP);
                int once = whole.receiveEnergy(Integer.MAX_VALUE, true);
                same(helper, once, port.receiveEnergy(Integer.MAX_VALUE, true), "FE the clamp says it takes");
                same(helper, once, port.receiveEnergy(Integer.MAX_VALUE, false), "FE the clamp took");
                same(helper, total[0] + once, whole.getEnergyStored(), "FE in it after that");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * A Bunk's two halves are one store, and so are the eight blocks of Create Propulsion's joined ion thruster, though each hands out an object of its
     * own: up to the last FE the clamp says it takes what it then takes, and that is what the one store gains. Counted once a block, it would
     * say many times that, and a cable that asks first throws the rest away.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBunkAndAJoinedThrusterAreEachChargedAsOne(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_979_000, 200, 3_000), corner = new BlockPos(4, 0, 5), foot = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Block thruster = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createpropulsion:ion_thruster"));
            BlockState bunk = ModBlocks.BUNK.get().defaultBlockState();
            BlockPos head = foot.relative(BunkBlock.headSide(bunk)), second = CLAMP.east(4);
            Rig rig = new Rig(helper, pos, DockFillGameTests.station(2));
            GameTestSequence steps = rig.vessels(helper.startSequence(),
                    DockFillGameTests.row(0, 3, 4, Map.of(head, bunk.setValue(BunkBlock.HEAD, true), foot, bunk.setValue(BunkBlock.HEAD, false))),
                    DockFillGameTests.row(4, 3, 4, DockFillGameTests.cube(corner, thruster.defaultBlockState())));
            steps.thenExecute(() -> {
                rig.dock(CLAMP);
                rig.dock(second);
            }).thenWaitUntil(() -> {
                same(helper, 1, controllers(rig, corner).size(), "thrusters of the eight blocks, once docked");
                for (BlockPos clamp : List.of(CLAMP, second)) {
                    helper.assertTrue(port(rig.space, rig.at(clamp), Direction.UP).receiveEnergy(1, true) == 1, "the clamp at " + clamp + " takes no power yet");
                }
            }).thenExecute(() -> {
                chargesAsOne(helper, rig, CLAMP, rig.at(head), "a Bunk");
                chargesAsOne(helper, rig, second, controllers(rig, corner).getFirst(), "a joined ion thruster");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** Which of the eight blocks at {@code corner} is a thruster of its own, or the one that has the store of them all. */
    private static List<BlockPos> controllers(Rig rig, BlockPos corner) {
        return rig.at(corner, 2).stream().filter(at -> !PropulsionThrusters.isPart(rig.space.getBlockEntity(at))).toList();
    }

    /** Fills the vessel at {@code clamp}, whose one store is at {@code store}, from the clamp until it takes no more. */
    private static void chargesAsOne(GameTestHelper helper, Rig rig, BlockPos clamp, BlockPos store, String what) {
        IEnergyStorage port = port(rig.space, rig.at(clamp), Direction.UP), whole = rig.space.getCapability(Capabilities.EnergyStorage.BLOCK, store, null);
        int capacity = whole.getMaxEnergyStored();
        same(helper, capacity, (int) rig.clamp(clamp).filling().power().capacity(), "FE the clamp says " + what + " has room for");
        for (int push = 0; push < 1_000 && whole.getEnergyStored() < capacity; push++) {
            int before = whole.getEnergyStored(), says = port.receiveEnergy(Integer.MAX_VALUE, true), took = port.receiveEnergy(Integer.MAX_VALUE, false);
            helper.assertTrue(took > 0 && says == took && whole.getEnergyStored() == before + took,
                    what + " with " + before + " of " + capacity + " FE: the clamp said " + says + ", took " + took + ", and it has " + whole.getEnergyStored());
        }
        same(helper, capacity, whole.getEnergyStored(), "FE in " + what + " in the end");
    }

    /** A Docking Collar charges the vessel it holds, by a conduit under its brass box. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aCableAtACollarChargesTheVessel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_974_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.NORTH, Direction.UP);
            BlockPos chest = Ships.entitiesOf(rig.space, rig.ship(rig.shuttle)).stream().filter(ChestBlockEntity.class::isInstance).findFirst().orElseThrow().getBlockPos();
            rig.space.setBlockAndUpdate(chest.above(), battery());
            BlockPos box = rig.collar(rig.station).getBlockPos();
            supply(helper, rig.space, box);
            helper.startSequence().thenExecuteAfter(5, () -> {
                Status asked = rig.collar(rig.shuttle).dock();
                helper.assertTrue(asked == Status.DOCKED && rig.docked(true).getBlockPos().equals(box), "not docked to the station's collar: " + asked);
            }).thenWaitUntil(() -> assertCrossed(helper, rig.space, rig.station, box)).thenExecute(() -> {
                IEnergyStorage port = port(rig.space, box, Direction.UP);
                rig.docked(true).release();
                same(helper, 0, port.receiveEnergy(RATE, false), "FE taken once let go");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** A hangar pad charges the ship parked on it by a conduit under one of its cradles, whichever; a ship let go gets none though it is still over the pad. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aCableAtOneCradleChargesTheParkedShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_975_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            HangarRig rig = new HangarRig(helper, pos);
            BlockPos chest = Ships.entitiesOf(rig.space, rig.ship(rig.shuttle)).stream().filter(ChestBlockEntity.class::isInstance).findFirst().orElseThrow().getBlockPos();
            rig.space.setBlockAndUpdate(chest.west(), battery());
            BlockPos last = rig.cradles().getLast().getBlockPos();
            supply(helper, rig.space, last);
            helper.startSequence().thenExecuteAfter(10, () -> {
                same(helper, 0, port(rig.space, last, Direction.DOWN).receiveEnergy(RATE, false), "FE taken with nothing parked");
                rig.put(1, 0, 0, 0, 0);
            }).thenWaitUntil(() -> rig.assertStatus(HangarRules.Status.PARKED)).thenWaitUntil(() -> assertCrossed(helper, rig.space, rig.carrier, last)).thenExecute(() -> {
                HangarCradleBlockEntity cradle = rig.cradles().getFirst();
                helper.assertTrue(cradle.filling().power().state() == State.CHARGING, "the pad reads " + cradle.filling());
                IEnergyStorage port = port(rig.space, last, Direction.UP);
                cradle.setFills(false);
                same(helper, 0, port.receiveEnergy(RATE, false), "FE taken when stopped at another cradle");
                cradle.setFills(true);
                same(helper, RATE, port.receiveEnergy(RATE, true), "FE it would take when allowed again");
                cradle.release();
                same(helper, 0, port.receiveEnergy(RATE, false), "FE taken as it leaves");
                for (String name : List.of(rig.shuttle, rig.carrier)) {
                    if (rig.flies(name)) {
                        StationRigs.remove(rig.space.getServer(), rig.space, pos, name);
                    }
                }
            }).thenSucceed();
        });
    }

    /** What the goggles and a computer read of power, and that the one stop holds for it too. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void theClampSaysHowTheVesselIsChargedAndAStopHoldsForPowerToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_976_000, 200, 3_000), at = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, DockFillGameTests.station(1), DockFillGameTests.row(0, 3, 4, Map.of(at, battery())));
            int[] ticks = new int[1];
            helper.startSequence().thenExecuteAfter(5, () -> {
                rig.dock(CLAMP);
                reads(helper, rig, State.IDLE, 0);
            }).thenWaitUntil(() -> helper.assertTrue(ticks[0] == 40 || port(rig, Direction.UP).receiveEnergy(10, false) == 10 && ++ticks[0] == 40, ticks[0] + " pushes of 40")).thenExecute(() -> {
                reads(helper, rig, State.CHARGING, 400);
                long rate = rig.clamp(CLAMP).filling().power().rate();
                helper.assertTrue(rate > 150 && rate <= 200, "10 FE a tick read as " + rate + " FE a second");
                Object lua = new DockingClampPeripheral().getFilling(rig.clamp(CLAMP)).get("power");
                helper.assertTrue(Map.of("state", "charging", "rate", rate, "amount", 400L, "capacity", (long) BATTERY).equals(lua), "a computer reads " + lua);
            }).thenExecuteAfter(20, () -> {
                // The goggles are worked out once a second.
                List<String> says = DockFillGameTests.says(rig.clamp(CLAMP));
                helper.assertTrue(says.containsAll(List.of("dock_charge.charging", "dock_charge.aboard")), "its goggles say " + says);
                shared(rig, at).changeStored(BATTERY - 400);
            }).thenExecuteAfter(40, () -> {
                reads(helper, rig, State.FULL, BATTERY);
                // The clamp keeps no power, so a hologram that reads what a block stores finds none in it, as in stone, and what is in a battery.
                List<String> clamps = stores(rig, CLAMP), stones = stores(rig, CLAMP.south());
                helper.assertTrue(clamps.equals(stones) && !clamps.equals(stores(rig, at)), "a hologram reads of the clamp " + clamps + ", of a stone " + stones + " and of the battery " + stores(rig, at));
                shared(rig, at).changeStored(-RATE);
                DockingClampBlockEntity clamp = rig.clamp(CLAMP);
                clamp.setFills(false);
                takes(helper, rig, Direction.UP, 500, 0, "when stopped", at);
                reads(helper, rig, State.STOPPED, BATTERY - RATE);
                List<String> says = DockFillGameTests.says(clamp);
                helper.assertTrue(says.contains("dock_fill.stopped") && says.contains("dock_charge.aboard"), "stopped, its goggles say " + says);
                clamp.setFills(true);
                takes(helper, rig, Direction.UP, 500, 500, "when allowed again", at);
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * The hulls touch: the station's conduit is at the clamp and at a battery of the vessel, and another battery of the vessel is at the clamp's
     * face. Whatever goes round, no FE is made or lost in any tick, the vessel's own battery hands none to the clamp, and the vessel ends with more.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void withTheHullsTouchingNoPowerIsMadeAndTheVesselsOwnIsNotTaken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_977_000, 200, 3_000), source = new BlockPos(1, 0, 1), wire = new BlockPos(1, 0, 2), bow = new BlockPos(0, 0, 3), beside = new BlockPos(1, 0, 3), deep = new BlockPos(0, 0, 6);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = DockFillGameTests.station(1);
            station.put(source, battery());
            station.put(wire, conduit());
            Rig rig = new Rig(helper, pos, station, DockFillGameTests.row(0, 4, 5, Map.of(bow, battery(), beside, battery(), deep, battery())));
            BlockPos[] all = {source, wire, bow, beside, deep};
            int start = 20_000;
            GameTestSequence steps = helper.startSequence().thenExecuteAfter(5, () -> {
                rig.dock(CLAMP);
                Stream.of(source, bow, beside).forEach(at -> shared(rig, at).changeStored(start));
            }).thenWaitUntil(() -> {
                PlotTicks.assertTicks(helper, rig.space, "the batteries", Stream.of(all).map(rig::at).toArray(BlockPos[]::new));
                assertCharges(helper, rig);
            }).thenExecute(() -> {
                int before = sum(rig, all);
                same(helper, 0, port(rig, Direction.SOUTH).receiveEnergy(RATE, true), "FE it would take from the vessel's own battery at its face");
                same(helper, before, sum(rig, all), "FE in all after only asking");
            });
            for (int tick = 0; tick < 100; tick++) {
                steps.thenExecuteAfter(1, () -> same(helper, 3 * start, sum(rig, all), "FE in the station and the vessel"));
            }
            steps.thenExecute(() -> {
                int aboard = sum(rig, bow, beside, deep);
                helper.assertTrue(aboard > 2 * start, "the vessel has " + aboard + " FE, no more than the " + 2 * start + " it came with");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** A block a datapack names in {@code #void_reclaimer:dock_charges} is charged too: the test pack names the Repair Bay. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBlockADatapackNamesIsChargedToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_978_000, 200, 3_000), named = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, DockFillGameTests.station(1), DockFillGameTests.row(0, 3, 4, Map.of(named, ModBlocks.REPAIR_BAY.get().defaultBlockState())));
            helper.startSequence().thenExecuteAfter(5, () -> rig.dock(CLAMP)).thenWaitUntil(() -> assertCharges(helper, rig)).thenExecute(() -> {
                takes(helper, rig, Direction.UP, 50, 50, "with only a Repair Bay aboard", named);
                rig.remove();
            }).thenSucceed();
        });
    }

    /** Under the holder at {@code at}, a conduit and a battery with {@link #SUPPLY}. */
    private static void supply(GameTestHelper helper, ServerLevel level, BlockPos at) {
        level.setBlockAndUpdate(at.below(), conduit());
        level.setBlockAndUpdate(at.below(2), battery());
        shared(level, at.below(2)).changeStored(SUPPLY);
    }

    /** For a {@code thenWaitUntil}: fails until 5,000 FE of {@link #supply} are in the batteries of the ship that has the holder, less the supply's own, with none made or lost. */
    private static void assertCrossed(GameTestHelper helper, ServerLevel level, String ship, BlockPos holder) {
        BlockPos source = holder.below(2);
        int left = shared(level, source).storedEnergy() + shared(level, holder.below()).storedEnergy();
        List<HullBatteryBlockEntity> aboard = Ships.entitiesOf(level, StationGameTests.shipNamed(level, ship)).stream().filter(HullBatteryBlockEntity.class::isInstance)
                .map(HullBatteryBlockEntity.class::cast).filter(battery -> !battery.getBlockPos().equals(source)).toList();
        helper.assertTrue(aboard.size() == 1, aboard.size() + " batteries aboard, not one");
        int crossed = aboard.getFirst().storedEnergy();
        helper.assertTrue(crossed >= 5_000, "only " + crossed + " FE reached the vessel's battery");
        same(helper, SUPPLY, crossed + left, "FE in the two batteries and the conduit");
    }

    private static BlockState battery() {
        return ModBlocks.HULL_BATTERY.get().defaultBlockState();
    }

    private static BlockState conduit() {
        return ModBlocks.WIRED_CONDUIT.get().defaultBlockState();
    }

    private static BlockState gyroscope() {
        return ModBlocks.GYROSCOPE.get().defaultBlockState();
    }

    private static IEnergyStorage port(ServerLevel level, BlockPos at, Direction side) {
        IEnergyStorage port = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
        if (port == null) {
            throw new IllegalStateException("no cable goes on " + level.getBlockState(at));
        }
        return port;
    }

    /** What a cable at the clamp's face {@code side} sees. */
    private static IEnergyStorage port(Rig rig, Direction side) {
        return port(rig.space, rig.at(CLAMP), side);
    }

    /** The batteries that {@code cells} are now, each once. */
    private static List<IEnergyStorage> stores(ServerLevel level, List<BlockPos> cells) {
        List<IEnergyStorage> found = new ArrayList<>();
        for (BlockPos at : cells) {
            IEnergyStorage store = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, null);
            if (store != null && found.stream().noneMatch(other -> other == store)) {
                found.add(store);
            }
        }
        return found;
    }

    /** For a {@code thenWaitUntil}: fails until the vessel's blocks have settled after it was docked, and one of them has room. */
    private static void assertCharges(GameTestHelper helper, Rig rig) {
        helper.assertTrue(port(rig, Direction.UP).receiveEnergy(1, true) == 1, "it takes no power yet");
    }

    /** Offered {@code offer} at the clamp's face {@code side}, first only asked and then done: {@code amount} each time, and the vessel's {@code aboard} gain that. */
    private static void takes(GameTestHelper helper, Rig rig, Direction side, int offer, int amount, String when, BlockPos... aboard) {
        int before = sum(rig, aboard);
        same(helper, amount, port(rig, side).receiveEnergy(offer, true), "FE it says it takes " + when);
        same(helper, before, sum(rig, aboard), "FE aboard after only asking, " + when);
        same(helper, amount, port(rig, side).receiveEnergy(offer, false), "FE it took " + when);
        same(helper, before + amount, sum(rig, aboard), "FE aboard after it, " + when);
    }

    private static void holds(GameTestHelper helper, Rig rig, int near, int far, int gyro, BlockPos... aboard) {
        String found = stored(rig, aboard[0]) + ", " + stored(rig, aboard[1]) + " and " + stored(rig, aboard[2]), want = near + ", " + far + " and " + gyro;
        helper.assertTrue(found.equals(want), "the near battery, the far one and the gyroscope hold " + found + " FE, not " + want);
    }

    private static void reads(GameTestHelper helper, Rig rig, State state, long stored) {
        var power = rig.clamp(CLAMP).filling().power();
        helper.assertTrue(power.state() == state && power.stored() == stored && power.capacity() == BATTERY, "it reads " + power + ", not " + state + " with " + stored + " of " + BATTERY);
    }

    /** What a hologram that shows what a block stores says of the one at {@code from}. */
    private static List<String> stores(Rig rig, BlockPos from) {
        return ReadoutKinds.lines(ReadoutKinds.DEVICE.get(), rig.space, rig.at(from), rig.at(from));
    }

    private static int sum(Rig rig, BlockPos... places) {
        return Stream.of(places).mapToInt(at -> stored(rig, at)).sum();
    }

    private static int supply(Rig rig) {
        return sum(rig, SOURCE, CABLE);
    }

    private static int stored(Rig rig, BlockPos from) {
        IEnergyStorage store = rig.space.getCapability(Capabilities.EnergyStorage.BLOCK, rig.at(from), null);
        return store == null ? 0 : store.getEnergyStored();
    }

    private static SharedCharge shared(Rig rig, BlockPos from) {
        return shared(rig.space, rig.at(from));
    }

    private static SharedCharge shared(ServerLevel level, BlockPos at) {
        if (level.getBlockEntity(at) instanceof SharedCharge found) {
            return found;
        }
        throw new IllegalStateException("no battery or wire at " + at.toShortString() + ": " + level.getBlockState(at));
    }

    private static void same(GameTestHelper helper, int expected, int found, String what) {
        DockFillGameTests.same(helper, expected, found, what);
    }
}
