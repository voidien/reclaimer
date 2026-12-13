package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.debug.BaseScene;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.ships.StationRigs;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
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
                    BlockPos dockmaster = clamp.getBlockPos().north();
                    helper.assertTrue(com.voidreclaimer.compat.cc.CCCompat.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(space.getBlockState(dockmaster).getBlock()).getNamespace())
                                    && com.voidreclaimer.compat.cc.CCCompat.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(space.getBlockState(dockmaster.above()).getBlock()).getNamespace()),
                            "no dockmaster computer and modem beside the clamp: " + space.getBlockState(dockmaster) + ", " + space.getBlockState(dockmaster.above()));
                }
                HelmBlockEntity helm = null;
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
                    }
                }
                helper.assertTrue(helm != null, "no Helm aboard the docked vessel");
                // What patrol reads first (isDocked), to let the clamp go rather than fly the station.
                helper.assertTrue(helm.readout().docked(), "the docked vessel's Helm does not know it is docked: " + helm.readout().docked() + ", on ship " + helm.readout().onShip());
                helper.assertTrue(jets >= 14, "the vessel has " + jets + " charged RCS jets, not 14");
                helper.assertTrue(gyroscope, "no gyroscope aboard the vessel");
                helper.assertTrue(fuelled, "the vessel's engine has no fuel");
                helper.assertTrue(drive != null, "no Jump Drive aboard the vessel");
                JumpDrives.Pool pool = JumpDrives.pool(space, helm.getBlockPos());
                helper.assertTrue(pool.drives() >= 1, "the jump list counts no Jump Drive aboard: " + pool);
                helper.assertTrue(pool.stored() > 0, "the Jump Drive has no charge: " + pool);
                helper.assertTrue(pool.stored() >= pool.capacity(), "the Jump Drive does not start full: " + pool);
                StationRigs.remove(space.getServer(), space, origin, "\"" + BaseScene.STATION_NAME + "\"");
                helper.succeed();
            });
        });
    }
}
