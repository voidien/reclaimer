package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.control.HoloGameTests;
import com.voidreclaimer.gametest.earth.ClimateShieldGameTests;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Create's goggles on our blocks: the lines carry the state, and the client is sent what they need. (The Heater and Charging Pad are in HeaterGameTests, the Shield Pylon and Quantum Receiver in ClimateShieldGameTests.) */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class GogglesGameTests {
    private static String text(java.util.List<Component> lines) {
        return lines.stream().map(Component::getString).toList().toString();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheRelayAndTheBackupCore(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_000, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.RELAY.get().defaultBlockState(), 3);
            level.setBlock(pos.east(), ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            RelayBlockEntity relay = (RelayBlockEntity) level.getBlockEntity(pos);
            BackupCoreBlockEntity core = (BackupCoreBlockEntity) level.getBlockEntity(pos.east());
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(text(relay.goggleLines()).contains("Dark"), "an unpowered relay's goggle lines: " + text(relay.goggleLines()));
                        level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null).receiveEnergy(relay.energyCapacity(), false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(relay.isLit(), "the relay never lit"))
                    .thenExecute(() -> {
                        helper.assertTrue(text(relay.goggleLines()).contains("Online"), "a powered relay's goggle lines: " + text(relay.goggleLines()));
                        var tag = relay.getUpdateTag(level.registryAccess());
                        helper.assertTrue(tag.contains("energy"), "the client is not sent the relay's power");
                        helper.assertTrue(tag.getDouble("range") > 0 && tag.getDouble("range") == relay.range(), "the client is not sent the relay's reach: " + tag);
                        helper.assertTrue(tag.getInt("relays") == relay.relaysInLevel() && relay.relaysInLevel() > 0, "the client is not sent the relays in the dimension: " + tag);
                        helper.assertTrue(text(relay.goggleLines()).contains("Relays in this dimension: " + relay.relaysInLevel()), "the relay's goggle lines: " + text(relay.goggleLines()));
                        helper.assertTrue(text(core.goggleLines()).contains("Charges: " + core.charges() + " of 3"), "the core's goggle lines: " + text(core.goggleLines()));
                        core.setCharges(1);
                        String some = text(core.goggleLines());
                        helper.assertTrue(some.contains("Sunlight towards the next") && !some.contains("Full"), "a core with one charge says: " + some);
                        core.setCharges(com.voidreclaimer.core.CoreCharging.MAX_CHARGES);
                        String full = text(core.goggleLines());
                        helper.assertTrue(full.contains("Full: sunlight adds no more charges") && !full.contains("towards the next"), "a full core says: " + full);
                        java.util.List<Component> tooltip = new java.util.ArrayList<>();
                        helper.assertTrue(core.addToGoggleTooltip(tooltip, false) && !tooltip.isEmpty(), "the core's goggle tooltip is empty");
                    })
                    .thenExecute(() -> {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheProbeLauncher(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_040, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            ProbeLauncherBlockEntity launcher = (ProbeLauncherBlockEntity) level.getBlockEntity(pos);
            BlockPos aim = pos.east(50);
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        String lines = ClimateShieldGameTests.goggles(launcher::addMachineLines);
                        helper.assertTrue(lines.contains("Needs a payload") && lines.contains("Range: " + (long) launcher.range() + " blocks, with 0 coils"), "a bare launcher's goggles: " + lines);
                        helper.assertTrue(lines.contains("0 casings") && !lines.contains("Payload"), "a bare launcher's goggles name a payload or no casings: " + lines);
                        var tag = launcher.getUpdateTag(level.registryAccess());
                        helper.assertTrue(tag.getInt("status") == 1, "the client is not told why it can't fire: " + tag);
                        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.RELAY.get()));
                        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get()));
                        launcher.setTarget(aim);
                    })
                    .thenExecute(() -> {
                        String lines = ClimateShieldGameTests.goggles(launcher::addMachineLines);
                        helper.assertTrue(lines.contains("The shaft is too slow") && lines.contains("Aimed at " + aim.getX() + " " + aim.getY() + " " + aim.getZ()),
                                "an aimed launcher with no shaft: " + lines);
                        String payload = new ItemStack(ModItems.RELAY.get()).getHoverName().getString();
                        helper.assertTrue(lines.contains("Payload: " + payload) && lines.contains("1 casing") && !lines.contains("1 casings"),
                                "a loaded launcher's goggles do not name its payload and its one casing: " + lines);
                        helper.assertTrue(launcher.getUpdateTag(level.registryAccess()).getInt("status") == 5, "the client is told " + launcher.getUpdateTag(level.registryAccess()).getInt("status"));
                        launcher.setBlind(true);
                        helper.assertTrue(ClimateShieldGameTests.goggles(launcher::addMachineLines).contains("Fires blind"), "a blind launcher's goggles: " + ClimateShieldGameTests.goggles(launcher::addMachineLines));
                    })
                    .thenExecute(() -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3))
                    .thenSucceed();
        });
    }

    /** The ship machines, off a ship: what each lacks, and what only the server knows is sent. A ship flies them in the aero suite. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheShipMachines(GameTestHelper helper) {
        BlockPos rcs = new BlockPos(219_080, 300, 8);
        BlockPos gyro = rcs.east(2);
        BlockPos chemical = rcs.east(4);
        BlockPos bio = rcs.east(6);
        TestAreas.inLoadedArea(helper, rcs.east(3), 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(rcs, ModBlocks.RCS_THRUSTER.get().defaultBlockState(), 3);
            level.setBlock(gyro, ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
            level.setBlock(chemical, ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState(), 3);
            level.setBlock(bio, ModBlocks.BIO_ENGINE.get().defaultBlockState(), 3);
            var thruster = (com.voidreclaimer.ship.RcsThrusterBlockEntity) level.getBlockEntity(rcs);
            var wheel = (com.voidreclaimer.ship.GyroscopeBlockEntity) level.getBlockEntity(gyro);
            var jet = (com.voidreclaimer.ship.ChemicalThrusterBlockEntity) level.getBlockEntity(chemical);
            var engine = (com.voidreclaimer.ship.BioEngineBlockEntity) level.getBlockEntity(bio);
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(ClimateShieldGameTests.goggles(thruster::addMachineLines).contains("No power"), "an unpowered RCS Thruster: " + ClimateShieldGameTests.goggles(thruster::addMachineLines));
                        helper.assertTrue(ClimateShieldGameTests.goggles(wheel::addMachineLines).contains("No power"), "an unpowered Gyroscope: " + ClimateShieldGameTests.goggles(wheel::addMachineLines));
                        helper.assertTrue(ClimateShieldGameTests.goggles(jet::addMachineLines).contains("No fuel"), "an empty Chemical Thruster: " + ClimateShieldGameTests.goggles(jet::addMachineLines));
                        helper.assertTrue(ClimateShieldGameTests.goggles(engine::addMachineLines).contains("only fires on Earth"), "a Bio Engine in deep space: " + ClimateShieldGameTests.goggles(engine::addMachineLines));
                        level.getCapability(Capabilities.EnergyStorage.BLOCK, rcs, null).receiveEnergy(100_000, false);
                        level.getCapability(Capabilities.EnergyStorage.BLOCK, gyro, null).receiveEnergy(100_000, false);
                        jet.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.NEBULITE_PROPELLANT.source().get(), 500),
                                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                    })
                    .thenExecuteAfter(1, () -> {
                        helper.assertTrue(ClimateShieldGameTests.goggles(thruster::addMachineLines).contains("Idle"), "a powered RCS Thruster: " + ClimateShieldGameTests.goggles(thruster::addMachineLines));
                        helper.assertTrue(ClimateShieldGameTests.goggles(wheel::addMachineLines).contains("Idle: a Helm turns it"), "a powered Gyroscope: " + ClimateShieldGameTests.goggles(wheel::addMachineLines));
                        helper.assertTrue(ClimateShieldGameTests.goggles(jet::addMachineLines).contains("too slow"), "a fuelled Chemical Thruster with no shaft: " + ClimateShieldGameTests.goggles(jet::addMachineLines));
                        level.setBlock(rcs.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(thruster.force() > 0.0, "the RCS Thruster never fired"))
                    .thenExecute(() -> {
                        helper.assertTrue(ClimateShieldGameTests.goggles(thruster::addMachineLines).contains("Firing at 100% throttle"), "a firing RCS Thruster: " + ClimateShieldGameTests.goggles(thruster::addMachineLines));
                        helper.assertTrue(thruster.getUpdateTag(level.registryAccess()).getInt("firing") == 100, "the client is not told it fires: " + thruster.getUpdateTag(level.registryAccess()));
                        helper.assertTrue(jet.getUpdateTag(level.registryAccess()).getInt("firing") == -1, "the client is told an unturned Chemical Thruster fires");
                    })
                    .thenExecute(() -> {
                        for (BlockPos pos : java.util.List.of(rcs, rcs.above(), gyro, chemical, bio)) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** The Launch Controller and both railgun ends: what each lacks, and a client is sent what the goggles show and nothing of a crate. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheLaunchControllerAndRailgun(GameTestHelper helper) {
        BlockPos controller = new BlockPos(219_120, 300, 8);
        BlockPos railgun = controller.east(2);
        BlockPos catcher = controller.east(4);
        TestAreas.inLoadedArea(helper, railgun, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(controller, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState(), 3);
            level.setBlock(railgun, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
            level.setBlock(catcher, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
            var launch = (com.voidreclaimer.launch.LaunchControllerBlockEntity) level.getBlockEntity(controller);
            var gun = (com.voidreclaimer.railgun.CargoRailgunBlockEntity) level.getBlockEntity(railgun);
            var end = (com.voidreclaimer.railgun.RailgunCatcherBlockEntity) level.getBlockEntity(catcher);
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(ClimateShieldGameTests.goggles(launch::addMachineLines).contains("Not assembled"), "a bare controller: " + ClimateShieldGameTests.goggles(launch::addMachineLines));
                        helper.assertTrue(ClimateShieldGameTests.goggles(gun::addMachineLines).contains("Empty"), "an empty railgun: " + ClimateShieldGameTests.goggles(gun::addMachineLines));
                        helper.assertTrue(ClimateShieldGameTests.goggles(end::addMachineLines).contains("Not enough power to catch"), "an unpowered Catcher: " + ClimateShieldGameTests.goggles(end::addMachineLines));
                        launch.inventory().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
                        gun.crate().setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
                        level.getCapability(Capabilities.EnergyStorage.BLOCK, catcher, null).receiveEnergy(end.energyCapacity(), false);
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(ClimateShieldGameTests.goggles(launch::addMachineLines).contains("3 waiting, 0 launched"), "a loaded controller: " + ClimateShieldGameTests.goggles(launch::addMachineLines));
                        helper.assertTrue(launch.getUpdateTag(level.registryAccess()).getInt("waiting") == 3, "the client is not told the payloads waiting: " + launch.getUpdateTag(level.registryAccess()));
                        helper.assertTrue(ClimateShieldGameTests.goggles(gun::addMachineLines).contains("Not linked") && ClimateShieldGameTests.goggles(gun::addMachineLines).contains("Crate: 1 of 27"),
                                "a loaded, unlinked railgun: " + ClimateShieldGameTests.goggles(gun::addMachineLines));
                        var tag = gun.getUpdateTag(level.registryAccess());
                        helper.assertTrue("railgun.no_target".equals(tag.getString("state")) && tag.getInt("load") == 1, "the client is not told the railgun's state: " + tag);
                        helper.assertFalse(tag.contains("Items"), "a client is sent the crate: " + tag);
                        helper.assertTrue(ClimateShieldGameTests.goggles(end::addMachineLines).contains("Ready to catch"), "a powered Catcher: " + ClimateShieldGameTests.goggles(end::addMachineLines));
                    })
                    .thenExecute(() -> {
                        gun.crate().clearContent();
                        launch.inventory().setStackInSlot(0, ItemStack.EMPTY);
                        for (BlockPos pos : java.util.List.of(controller, railgun, catcher)) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** A Spire off ruined Earth says why it won't start, and a client is told what it holds of a pulse's cost, which it is never sent otherwise. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheSpire(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_160, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), 3);
            var spire = (com.voidreclaimer.terraform.SpireBlockEntity) level.getBlockEntity(pos);
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        String lines = ClimateShieldGameTests.goggles(spire::addMachineLines);
                        helper.assertTrue(lines.contains("only works on ruined Earth") && lines.contains("Catalysts: 0 of"), "a Spire in deep space: " + lines);
                        spire.catalyst().setStackInSlot(0, new ItemStack(com.voidreclaimer.registry.ModMaterials.ATMOSPHERIC_CATALYST_CORE.get()));
                        helper.assertTrue(spire.tryStart() == com.voidreclaimer.terraform.SpireBlockEntity.Start.WRONG_WORLD && !spire.charging(), "a Spire started in deep space");
                        var tag = spire.getUpdateTag(level.registryAccess());
                        helper.assertTrue(tag.getInt("catalysts") == 1 && tag.getString("goggles").endsWith("wrong_world"), "the client is not told the Spire's state: " + tag);
                        helper.assertFalse(tag.contains("catalyst"), "a client is sent the catalyst slot itself: " + tag);
                    })
                    .thenExecute(() -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3))
                    .thenSucceed();
        });
    }

    /** Off a vessel, a Helm and a Docking Clamp say why they can do nothing, and the client is told it. (Docked, in StationGameTests.) */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadAHelmAndAClampOffAVessel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_200, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
            level.setBlock(pos.east(2), ModBlocks.DOCKING_CLAMP.get().defaultBlockState(), 3);
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) level.getBlockEntity(pos);
            var clamp = (com.voidreclaimer.station.DockingClampBlockEntity) level.getBlockEntity(pos.east(2));
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        String helmSays = ClimateShieldGameTests.goggles(helm::addMachineLines);
                        helper.assertTrue(helmSays.contains("No pilot") && helmSays.contains("Not on a vessel") && helmSays.contains("Station Anchor") && helmSays.contains("Physics Assembler")
                                        && !helmSays.contains("Thrusters"),
                                "a Helm off a vessel: " + helmSays);
                        String clampSays = ClimateShieldGameTests.goggles(clamp::addMachineLines);
                        helper.assertTrue(clampSays.contains("Not on a station"), "a clamp off a station: " + clampSays);
                        var helmTag = helm.getUpdateTag(level.registryAccess());
                        helper.assertTrue(helmTag.getCompound("goggles").contains("on_ship") && !helmTag.getCompound("goggles").getBoolean("on_ship"),
                                "the client is not told the Helm is off a vessel: " + helmTag);
                        var clampTag = clamp.getUpdateTag(level.registryAccess());
                        helper.assertTrue(clampTag.contains("goggles") && !clampTag.contains("docked") && !clampTag.contains("docked_data"),
                                "the client is sent the wrong clamp data: " + clampTag);
                    })
                    .thenExecute(() -> {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos.east(2), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    /** Off a ship, a Station Core and a Station Anchor say they are not a station yet; the client is told that, and never the core's chest. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadAStationCoreAndAnchorInTheWorld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_240, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            level.setBlock(pos.east(2), ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            var core = (com.voidreclaimer.station.StationCoreBlockEntity) level.getBlockEntity(pos);
            var anchor = (com.voidreclaimer.station.StationAnchorBlockEntity) level.getBlockEntity(pos.east(2));
            core.setStationName("Goggle Rock");
            core.setItem(0, new ItemStack(net.minecraft.world.item.Items.STONE, 5));
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        String coreSays = ClimateShieldGameTests.goggles(core::addMachineLines);
                        helper.assertTrue(coreSays.contains("Station: Goggle Rock") && coreSays.contains("Not assembled")
                                && coreSays.contains("Replicator 2× within 8 blocks"), "a Station Core in the world: " + coreSays);
                        String anchorSays = ClimateShieldGameTests.goggles(anchor::addMachineLines);
                        helper.assertTrue(anchorSays.contains("Not assembled") && anchorSays.contains("up to 2000 blocks")
                                && anchorSays.contains("Replicator 1.5× within"), "a Station Anchor in the world: " + anchorSays);
                        var coreTag = core.getUpdateTag(level.registryAccess());
                        helper.assertTrue(coreTag.contains("goggles") && "Goggle Rock".equals(coreTag.getCompound("goggles").getString("name"))
                                && !coreTag.contains("Items") && !coreTag.contains("owner"), "the client is sent the wrong core data: " + coreTag);
                        var anchorTag = anchor.getUpdateTag(level.registryAccess());
                        helper.assertTrue(anchorTag.contains("goggles") && !anchorTag.getCompound("goggles").getBoolean("assembled"),
                                "the client is not told the anchor is not a station: " + anchorTag);
                    })
                    .thenExecute(() -> {
                        core.clearContent();
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos.east(2), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    /** A Holo Projector says what it shows: empty, a readout by name, a relay map; the client reads the same from the display it has. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadAHoloProjector(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_280, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var projector = HoloGameTests.place(level, pos);
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        String empty = ClimateShieldGameTests.goggles(projector::addMachineLines);
                        helper.assertTrue(empty.contains("Empty: a program or a Display Link writes to it") && empty.contains("Sneak-use: the next readout"),
                                "an empty projector: " + empty);
                        projector.setSource(VoidReclaimer.id("clock"));
                        String readout = ClimateShieldGameTests.goggles(projector::addMachineLines);
                        helper.assertTrue(readout.contains("Showing: Mission clock"), "a clock readout: " + readout);
                        projector.setNetworkMap();
                        String network = ClimateShieldGameTests.goggles(projector::addMachineLines);
                        helper.assertTrue(network.contains("Showing: the relay network"), "a relay map: " + network);
                        var tag = projector.getUpdateTag(level.registryAccess());
                        helper.assertTrue(tag.contains("display"), "the client is not sent the display the goggles read: " + tag);
                    })
                    .thenExecute(() -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3))
                    .thenSucceed();
        });
    }

    /**
     * The old Mass Driver's Kinetic Drive Base and Payload Chamber (t1121a-late-machine-goggles): both say they are inert (the Launch Complex
     * took their place), the base gives the count an old world kept and never a wind-up, and the chamber says what it holds and that only
     * breaking it takes that out. The client is sent what the chamber holds.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheOldMassDriversBaseAndChamber(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_320, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.KINETIC_DRIVE_BASE.get().defaultBlockState(), 3);
            level.setBlock(pos.east(2), ModBlocks.PAYLOAD_CHAMBER.get().defaultBlockState(), 3);
            var base = (com.voidreclaimer.machine.MassDriverBaseBlockEntity) level.getBlockEntity(pos);
            var chamber = (com.voidreclaimer.machine.PayloadChamberBlockEntity) level.getBlockEntity(pos.east(2));
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        String baseSays = ClimateShieldGameTests.goggles(base::addMachineLines);
                        helper.assertTrue(baseSays.contains("Inert: the Launch Complex replaced it"), "a Kinetic Drive Base: " + baseSays);
                        helper.assertFalse(baseSays.contains("fired") || baseSays.contains("Progress"), "a base that never fired: " + baseSays);
                        // A count an old world kept: read from its saved data, as a world load does.
                        var tag = base.saveWithFullMetadata(level.registryAccess());
                        tag.putInt("launches", 4);
                        base.loadWithComponents(tag, level.registryAccess());
                        String oldWorld = ClimateShieldGameTests.goggles(base::addMachineLines);
                        helper.assertTrue(oldWorld.contains("Payloads fired: 4"), "a base from an old world: " + oldWorld);
                        // Jade is given the base's lines as a readout (Create's own goggles call is not made here: the base's
                        // addToGoggleTooltip begins with Create's, which loads a client class on this server).
                        var baseJade = com.voidreclaimer.machine.MachineGoggles.forJade(base).stream().map(net.minecraft.network.chat.Component::getString).toList();
                        helper.assertTrue(baseJade.size() == 2 && baseJade.stream().anyMatch(line -> line.contains("Inert")), "the base's lines for Jade: " + baseJade);

                        String emptySays = ClimateShieldGameTests.goggles(chamber::addMachineLines);
                        helper.assertTrue(emptySays.contains("Inert: the Launch Complex replaced it"), "an empty chamber: " + emptySays);
                        helper.assertFalse(emptySays.contains("Nothing takes them out"), "an empty chamber said payloads are stuck: " + emptySays);
                        var payload = com.voidreclaimer.registry.ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get();
                        chamber.inventory().insertItem(1, new ItemStack(payload, 3), false);
                        String holding = ClimateShieldGameTests.goggles(chamber::addMachineLines);
                        helper.assertTrue(holding.contains("x3") && holding.contains(new ItemStack(payload).getHoverName().getString()), "a chamber holding three payloads: " + holding);
                        helper.assertTrue(holding.contains("Nothing takes them out now: break the block"), "a loaded chamber: " + holding);
                        // The client is sent what the chamber holds: a copy made from its update tag holds it too.
                        var copy = new com.voidreclaimer.machine.PayloadChamberBlockEntity(pos.east(2), chamber.getBlockState());
                        copy.loadWithComponents(chamber.getUpdateTag(level.registryAccess()), level.registryAccess());
                        helper.assertTrue(copy.inventory().getStackInSlot(1).getCount() == 3 && copy.inventory().getStackInSlot(1).is(payload),
                                "the client is not sent the payloads the chamber holds: " + copy.inventory().getStackInSlot(1));
                        helper.assertTrue(chamber.getUpdatePacket() != null, "the chamber sends no update packet");
                        // Jade draws the items itself, so it is given the two lines and not the items.
                        var jade = com.voidreclaimer.machine.MachineGoggles.forJade(chamber).stream().map(net.minecraft.network.chat.Component::getString).toList();
                        helper.assertTrue(jade.size() == 2 && jade.stream().noneMatch(line -> line.contains("x3")), "the chamber's lines for Jade: " + jade);
                    })
                    .thenExecute(() -> {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos.east(2), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }
}
