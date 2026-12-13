package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.debug.BaseScene;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.ships.StationRigs;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.IrisHatchBlockEntity;
import com.voidreclaimer.hull.IrisHatches;
import com.voidreclaimer.hull.ShipLightBlock;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.GyroscopeBlockEntity;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpDrives;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code scene base} ({@link BaseScene}): the station is anchored and powered, and its clamp holds the vessel with its Helm, gyroscope,
 * thrust and a charged Jump Drive counted as the jump list counts it. Aeronautics suite: both are assembled through Sable.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class BaseSceneGameTests {
    private BaseSceneGameTests() {}

    /** A shut Iris Hatch across x, 2 wide and 3 tall so a Mech walks through, whose lowest north segment is {@code at}. */
    private static void assertIris(GameTestHelper helper, ServerLevel level, BlockPos at, String what) {
        helper.assertTrue(level.getBlockEntity(at) instanceof IrisHatchBlockEntity iris && iris.width() == 2 && iris.height() == 3
                        && level.getBlockState(at).getValue(IrisHatchBlock.AXIS) == net.minecraft.core.Direction.Axis.X,
                "no 2 x 3 iris for " + what + " at " + at + ": " + level.getBlockState(at)
                        + (level.getBlockEntity(at) instanceof IrisHatchBlockEntity iris ? " " + iris.width() + " x " + iris.height() : ""));
        helper.assertTrue(IrisHatches.door(level, at).size() == 6, what + " has " + IrisHatches.door(level, at).size() + " segments, not 6");
        for (BlockPos segment : IrisHatches.door(level, at)) {
            helper.assertFalse(level.getBlockState(segment).getValue(IrisHatchBlock.OPEN), what + " starts open at " + segment);
        }
    }

    /** A Gravity Generator at {@code at} facing up, on, its box field {@code field} (width, height, depth), with energy in it. */
    private static void assertGravity(GameTestHelper helper, ServerLevel level, BlockPos at, int[] field, String what) {
        helper.assertTrue(level.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator
                        && generator.facing() == net.minecraft.core.Direction.UP && generator.isOn() && generator.isBox()
                        && generator.width() == field[0] && generator.height() == field[1] && generator.depth() == field[2] && generator.storedEnergy() > 0,
                "no full Gravity Generator facing up with a " + field[0] + " x " + field[1] + " x " + field[2] + " box in " + what + " at " + at + ": " + level.getBlockState(at)
                        + (level.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity g
                        ? " box " + g.isBox() + " " + g.width() + " x " + g.height() + " x " + g.depth() + ", " + g.storedEnergy() + " FE" : ""));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theBaseSceneIsAnAnchoredPoweredStationHoldingItsVessel(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.BASE);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                space.setChunkForced((origin.getX() >> 4) + x, (origin.getZ() >> 4) + z, true);
            }
        }
        helper.runAfterDelay(5, () -> {
            BaseScene.Built built = BaseScene.build(space, origin, null);
            ServerSubLevel station = BaseScene.named(space, BaseScene.STATION_NAME);
            helper.assertTrue(station != null, "no " + BaseScene.STATION_NAME + " assembled: " + built.lines());
            helper.assertTrue(BaseScene.named(space, BaseScene.VESSEL_NAME) != null, "no " + BaseScene.VESSEL_NAME + " assembled: " + built.lines());
            PlotTicks.whenAboardTicks(helper, () -> station, BaseScene.DOCK_DELAY_TICKS + 20, () -> {
                StationAnchorBlockEntity anchor = null;
                HullBatteryBlockEntity battery = null;
                com.voidreclaimer.machine.SpinnerBlockEntity spinner = null;
                for (BlockPos block : Ships.blocksOf(space, station)) {
                    if (space.getBlockEntity(block) instanceof StationAnchorBlockEntity found) {
                        anchor = found;
                    } else if (battery == null && space.getBlockEntity(block) instanceof HullBatteryBlockEntity found) {
                        battery = found;
                    } else if (space.getBlockEntity(block) instanceof com.voidreclaimer.machine.SpinnerBlockEntity found) {
                        spinner = found;
                    }
                }
                helper.assertTrue(anchor != null && anchor.holds(), "the station's Anchor does not hold it");
                helper.assertTrue(anchor.storedEnergy() > 0, "the Anchor has no charge");
                var stored = battery == null ? null : space.getCapability(Capabilities.EnergyStorage.BLOCK, battery.getBlockPos(), null);
                helper.assertTrue(stored != null && stored.getEnergyStored() > 0, "the station's batteries hold no power");
                helper.assertTrue(spinner != null && spinner.getSpeed() != 0, "the Spinner does not turn: " + (spinner == null ? "none aboard" : spinner.getSpeed() + " RPM"));

                DockingClampBlockEntity clamp = BaseScene.clampOf(space, station);
                helper.assertTrue(clamp != null && clamp.isDocked() && BaseScene.VESSEL_NAME.equals(clamp.dockedName()),
                        "the clamp does not hold " + BaseScene.VESSEL_NAME + ": " + (clamp == null ? "no clamp" : clamp.status() + " " + clamp.dockedName()));
                if (com.voidreclaimer.compat.cc.CCCompat.isLoaded()) {
                    // The dockmaster beside the clamp works its redstone for patrol: without it patrol can let go but never dock again.
                    BlockPos dockmaster = clamp.getBlockPos().south();
                    helper.assertTrue(com.voidreclaimer.compat.cc.CCCompat.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(space.getBlockState(dockmaster).getBlock()).getNamespace())
                                    && com.voidreclaimer.compat.cc.CCCompat.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(space.getBlockState(dockmaster.above()).getBlock()).getNamespace()),
                            "no dockmaster computer and modem beside the clamp: " + space.getBlockState(dockmaster) + ", " + space.getBlockState(dockmaster.above()));
                }
                // The station's door: a shut 2 x 3 iris in the wall north of the clamp, which opens whole.
                BlockPos plot = clamp.getBlockPos().subtract(BaseScene.CLAMP);
                BlockPos door = plot.offset(BaseScene.STATION_DOOR);
                assertIris(helper, space, door, "the station's door");
                helper.assertTrue(IrisHatches.setOpen(space, door, true, null), "the station's door does not open");
                for (BlockPos segment : IrisHatches.door(space, door)) {
                    helper.assertTrue(space.getBlockState(segment).getValue(IrisHatchBlock.OPEN), "the station's door opened, but not at " + segment);
                }
                IrisHatches.setOpen(space, door, false, null);
                if (com.voidreclaimer.compat.cc.CCCompat.isLoaded()) {
                    // A button press reaches the door's computer and not the iris, whose signal would hold it open against the program.
                    BlockPos computer = plot.offset(BaseScene.DOOR_COMPUTER);
                    helper.assertTrue(com.voidreclaimer.compat.cc.CCCompat.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(space.getBlockState(computer).getBlock()).getNamespace()),
                            "no computer beside the station's door: " + space.getBlockState(computer));
                    for (BlockPos at : java.util.List.of(plot.offset(BaseScene.INSIDE_BUTTON), plot.offset(BaseScene.OUTSIDE_BUTTON))) {
                        BlockState button = space.getBlockState(at);
                        helper.assertTrue(button.getBlock() instanceof ButtonBlock, "no button by the station's door at " + at + ": " + button);
                        ((ButtonBlock) button.getBlock()).press(button, space, at, null);
                        helper.assertTrue(space.hasNeighborSignal(computer), "the button at " + at + " does not reach the door's computer");
                        for (BlockPos segment : IrisHatches.door(space, door)) {
                            helper.assertFalse(space.hasNeighborSignal(segment), "the button at " + at + " powers the iris at " + segment + " itself");
                        }
                        space.setBlock(at, button, Block.UPDATE_ALL);
                    }
                }
                // The vessel's hatch, docked: across one block of space from the station's door, so one can walk through both.
                assertIris(helper, space, plot.offset(BaseScene.SHIP_HATCH), "the vessel's hatch");
                assertIris(helper, space, plot.offset(BaseScene.HOLD_DOOR), "the hold's door");
                // Gravity in both (the owner's ask of 2026-12-13): a generator in each floor, facing up, its box field over the rooms, full.
                assertGravity(helper, space, plot.offset(BaseScene.STATION_GRAVITY), BaseScene.STATION_FIELD, "the station");
                assertGravity(helper, space, plot.offset(BaseScene.VESSEL_GRAVITY), BaseScene.VESSEL_FIELD, "the vessel");
                HelmBlockEntity helm = null;
                boolean seat = false;
                boolean sensor = false;
                boolean lit = false;
                boolean gyroscope = false;
                boolean fuelled = false;
                JumpDriveBlockEntity drive = null;
                int jets = 0;
                for (BlockPos block : clamp.dockedBlocks()) {
                    var entity = space.getBlockEntity(block);
                    if (entity instanceof HelmBlockEntity found) {
                        helm = found;
                    } else if (entity instanceof GyroscopeBlockEntity) {
                        gyroscope = true;
                    } else if (entity instanceof ChemicalThrusterBlockEntity engine && !engine.tank().getFluid().isEmpty()) {
                        fuelled = true;
                    } else if (entity instanceof com.voidreclaimer.ship.ElectricThrusterBlockEntity jet && jet.energy().getEnergyStored() > 0) {
                        jets++;
                    } else if (entity instanceof JumpDriveBlockEntity found) {
                        drive = found;
                    } else if (entity instanceof com.voidreclaimer.station.VesselSensorBlockEntity) {
                        sensor = true;
                    }
                    BlockState state = space.getBlockState(block);
                    seat |= state.getBlock() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
                    lit |= state.getBlock() instanceof ShipLightBlock && state.getValue(ShipLightBlock.LIT);
                }
                helper.assertTrue(helm != null, "no Helm aboard the docked vessel");
                // What patrol reads first (isDocked), to let the clamp go rather than fly the station.
                helper.assertTrue(helm.readout().docked(), "the docked vessel's Helm does not know it is docked: " + helm.readout().docked() + ", on ship " + helm.readout().onShip());
                helper.assertTrue(jets >= 14, "the vessel has " + jets + " charged RCS jets, not 14");
                helper.assertTrue(gyroscope, "no gyroscope aboard the vessel");
                helper.assertTrue(fuelled, "the vessel's engine has no fuel");
                helper.assertTrue(drive != null, "no Jump Drive aboard the vessel");
                helper.assertTrue(seat, "no passenger seat aboard the vessel to ride along in");
                helper.assertTrue(sensor, "no Vessel Sensor aboard the vessel for patrol to scan with");
                helper.assertTrue(lit, "no lit light aboard the vessel");
                JumpDrives.Pool pool = JumpDrives.pool(space, helm.getBlockPos());
                helper.assertTrue(pool.drives() >= 1, "the jump list counts no Jump Drive aboard: " + pool);
                helper.assertTrue(pool.stored() > 0, "the Jump Drive has no charge: " + pool);
                helper.assertTrue(pool.stored() >= pool.capacity(), "the Jump Drive does not start full: " + pool);
                if (com.voidreclaimer.compat.cc.CCCompat.isLoaded()) {
                    // Last, as the dockmaster lets the vessel go on either: the release buttons reach their computers.
                    BlockPos wall = plot.offset(BaseScene.DOCKMASTER).west();
                    BlockPos release = plot.offset(BaseScene.DOCK_RELEASE_BUTTON);
                    BlockPos shipComputer = plot.offset(BaseScene.SHIP_COMPUTER);
                    BlockPos cockpit = plot.offset(BaseScene.COCKPIT_RELEASE_BUTTON);
                    helper.assertTrue(space.getSignal(wall, net.minecraft.core.Direction.EAST) == 0 && !space.hasNeighborSignal(shipComputer),
                            "a release signal before any press: " + space.getSignal(wall, net.minecraft.core.Direction.EAST) + ", " + space.hasNeighborSignal(shipComputer));
                    for (BlockPos at : java.util.List.of(release, cockpit)) {
                        BlockState button = space.getBlockState(at);
                        helper.assertTrue(button.getBlock() instanceof ButtonBlock, "no release button at " + at + ": " + button);
                        ((ButtonBlock) button.getBlock()).press(button, space, at, null);
                    }
                    helper.assertTrue(space.getSignal(wall, net.minecraft.core.Direction.EAST) > 0, "the dock room's release button does not reach the dockmaster");
                    helper.assertTrue(space.hasNeighborSignal(shipComputer), "the cockpit's release button does not reach the vessel's computer");
                }
                StationRigs.remove(space.getServer(), space, origin, "\"" + BaseScene.STATION_NAME + "\"");
                helper.succeed();
            });
        });
    }
}
