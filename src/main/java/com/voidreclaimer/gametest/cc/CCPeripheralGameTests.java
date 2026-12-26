package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CCCompat;
import com.voidreclaimer.compat.cc.ChargingPadPeripheral;
import com.voidreclaimer.compat.cc.DysonPeripheral;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.compat.cc.HoloPeripheral;
import com.voidreclaimer.compat.cc.MachinePeripheral;
import com.voidreclaimer.compat.cc.SpawnTravelPeripherals;
import com.voidreclaimer.compat.cc.SpirePeripheral;
import com.voidreclaimer.compat.cc.ThrusterPeripheral;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.ChestRead;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.control.HoloGameTests;
import com.voidreclaimer.gametest.ships.ShipCrashGameTests;
import com.voidreclaimer.gametest.ships.ShipSpeedLimitGameTests;
import com.voidreclaimer.gametest.earth.SpireTowerGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.ObjectArguments;
import com.voidreclaimer.launch.LaunchComplex;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.launch.LaunchPad;
import com.voidreclaimer.machine.CloudSiphonBlockEntity;
import com.voidreclaimer.machine.ElectrolyzerBlockEntity;
import com.voidreclaimer.machine.MassDriver;
import com.voidreclaimer.machine.MassDriverBaseBlockEntity;
import com.voidreclaimer.machine.PayloadChamberBlockEntity;
import com.voidreclaimer.machine.QuantumReceiverBlockEntity;
import com.voidreclaimer.machine.SpinnerBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.IonThrusterBlockEntity;
import com.voidreclaimer.terraform.SpireBlockEntity;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC: Tweaked peripherals (optional integration; CC is on the dev and GameTest runtime). Each test checks two things: CC
 * itself finds our functions on the block (what a computer next to it would see), and the functions return the block's
 * real state.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCPeripheralGameTests {
    private CCPeripheralGameTests() {}

    /** What CC offers a computer for the block entity at {@code pos}: its peripheral type and method names. */
    public static final class Lookup {
        public final String type;
        public final Set<String> methods;
        /** CC's own peripheral object for the block, the one a computer calls; null when CC offers none. */
        private final dan200.computercraft.api.peripheral.IDynamicPeripheral peripheral;

        private Lookup(String type, Set<String> methods) {
            this(type, methods, null);
        }

        private Lookup(String type, Set<String> methods, dan200.computercraft.api.peripheral.IDynamicPeripheral peripheral) {
            this.type = type;
            this.methods = methods;
            this.peripheral = peripheral;
        }

        /**
         * Calls the Lua function {@code name} as {@code computer} would, through CC's peripheral object, so CC itself fills in the
         * function's computer. Only for functions that do not need the main thread: this test has no Lua machine to wait on one.
         */
        public Object[] call(dan200.computercraft.api.peripheral.IComputerAccess computer, String name, Object... arguments) throws LuaException {
            int index = Arrays.asList(peripheral.getMethodNames()).indexOf(name);
            if (index < 0) {
                throw new LuaException("no function " + name);
            }
            return peripheral.callMethod(computer, task -> {
                throw new LuaException(name + " asked for the main thread");
            }, index, new ObjectArguments(arguments)).getResult();
        }

        /**
         * Asks CC's own generic peripheral provider, the one computers use. It is internal (we compile against the API
         * only), so it is reached by reflection; this is test code and fails loudly if CC changes it.
         */
        public static Lookup of(ServerLevel level, BlockPos pos) {
            return of(level, pos, false, Direction.UP);
        }

        /**
         * The peripheral a computer really gets: CC's own provider, which adds its built-in inventory, energy and fluid functions for
         * the block's capabilities to ours. {@link #of(ServerLevel, BlockPos)} asks a provider of its own with none of those, so it
         * lists our functions alone.
         */
        public static Lookup whole(ServerLevel level, BlockPos pos) {
            return whole(level, pos, Direction.UP);
        }

        /** The same for a computer or modem on the block's {@code side}, which matters to a block that offers a capability on some sides only. */
        public static Lookup whole(ServerLevel level, BlockPos pos, Direction side) {
            return of(level, pos, true, side);
        }

        private static Lookup of(ServerLevel level, BlockPos pos, boolean whole, Direction side) {
            try {
                Object peripheral;
                if (whole) {
                    peripheral = Class.forName("dan200.computercraft.impl.Peripherals")
                            .getMethod("getGenericPeripheral", ServerLevel.class, BlockPos.class, Direction.class, BlockEntity.class)
                            .invoke(null, level, pos, side, level.getBlockEntity(pos));
                } else {
                    Class<?> provider = Class.forName("dan200.computercraft.shared.peripheral.generic.GenericPeripheralProvider");
                    Object instance = provider.getConstructor().newInstance();
                    peripheral = provider.getMethod("getPeripheral", ServerLevel.class, BlockPos.class, Direction.class, BlockEntity.class)
                            .invoke(instance, level, pos, side, level.getBlockEntity(pos));
                }
                if (peripheral == null) {
                    return new Lookup(null, Set.of());
                }
                var dynamic = (dan200.computercraft.api.peripheral.IDynamicPeripheral) peripheral;
                return new Lookup(dynamic.getType(), new TreeSet<>(Arrays.asList(dynamic.getMethodNames())), dynamic);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("CC: Tweaked's generic peripheral provider changed", e);
            }
        }
    }

    private static <T extends BlockEntity> T place(ServerLevel level, BlockPos pos, Block block, Class<T> type) {
        level.setBlock(pos, block.defaultBlockState(), 3);
        return type.cast(level.getBlockEntity(pos));
    }

    private static void requireMethods(GameTestHelper helper, Lookup lookup, String block, String... names) {
        helper.assertTrue(lookup.type != null, "CC offers no peripheral for the " + block);
        for (String name : names) {
            helper.assertTrue(lookup.methods.contains(name), "the " + block + " peripheral lacks " + name + ": " + lookup.methods);
        }
    }

    /** The message of the Lua error a call throws, or null when it throws none. */
    private static String refusal(LuaCall call) {
        try {
            call.run();
            return null;
        } catch (LuaException e) {
            return e.getMessage();
        }
    }

    private interface LuaCall {
        void run() throws LuaException;
    }

    /** The reverse of {@link #requireMethods}: the peripheral CC offers for the block must not list any of {@code names}. */
    private static void forbidMethods(GameTestHelper helper, Lookup lookup, String block, String... names) {
        for (String name : names) {
            helper.assertTrue(!lookup.methods.contains(name), "the " + block + " peripheral offers " + name + ", a function for the other end: " + lookup.methods);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void ccIsLoadedAndOurSourcesAreRegistered(GameTestHelper helper) {
        helper.assertTrue(CCCompat.isLoaded(), "CC: Tweaked is not on the GameTest runtime");
        helper.assertTrue(!CCCompat.Sources.all().isEmpty(), "no peripheral sources");
        helper.succeed();
    }

    /**
     * The {@code dock} program (i168) is in the ROM every computer mounts at {@code /rom}: CC: Tweaked builds it from
     * {@code data/computercraft/lua/rom} in every data pack, ours among them, so a player types {@code dock} and {@code help dock}.
     * CC's own {@code edit} is looked for too, to show the mount is the real ROM. {@code DockProgramTest} reads the program itself.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theDockProgramIsInEveryComputersRom(GameTestHelper helper) {
        var rom = dan200.computercraft.api.ComputerCraftAPI.createResourceMount(helper.getLevel().getServer(), "computercraft", "lua/rom");
        helper.assertTrue(rom != null, "CC gave no ROM mount");
        try {
            helper.assertTrue(rom.exists("programs/edit.lua"), "the mount is not CC's ROM: no programs/edit.lua");
            helper.assertTrue(rom.exists("programs/dock.lua") && rom.getSize("programs/dock.lua") > 0, "no dock program in the ROM");
            helper.assertTrue(rom.exists("help/dock.txt"), "no help page for dock in the ROM");
        } catch (java.io.IOException e) {
            helper.fail("reading the ROM: " + e);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theFactoryMachinesArePeripherals(GameTestHelper helper) {
        BlockPos base = new BlockPos(60_000, 80, 0);
        TestAreas.inLoadedArea(helper, base, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MachinePeripheral lua = new MachinePeripheral();

            BlockPos siphonPos = base;
            CloudSiphonBlockEntity siphon = place(level, siphonPos, ModBlocks.CLOUD_SIPHON.get(), CloudSiphonBlockEntity.class);
            int stored = siphon.energy().receiveEnergy(1234, false);
            siphon.inventory().setStackInSlot(2, new ItemStack(ModMaterials.HIGH_PURITY_GRAPHITE.get(), 5));
            requireMethods(helper, Lookup.of(level, siphonPos), "Cloud Siphon",
                    "getDensity", "getPower", "getSpeed", "getStatus", "getEnergy", "getEnergyCapacity", "getItems");
            helper.assertTrue(lua.getEnergy(siphon) == stored && stored == 1234, "getEnergy " + lua.getEnergy(siphon));
            helper.assertTrue(lua.getEnergyCapacity(siphon) == siphon.energy().getMaxEnergyStored(), "getEnergyCapacity");
            Map<Integer, Map<String, Object>> items = lua.getItems(siphon);
            helper.assertTrue(items.size() == 1 && items.get(3) != null && Integer.valueOf(5).equals(items.get(3).get("count"))
                    && ("void_reclaimer:" + "high_purity_graphite").equals(items.get(3).get("name")), "getItems " + items);
            helper.assertTrue(lua.getDensity(siphon) == siphon.density(), "getDensity");

            BlockPos electrolyzerPos = base.east(3);
            ElectrolyzerBlockEntity electrolyzer = place(level, electrolyzerPos, ModBlocks.ELECTROLYZER.get(), ElectrolyzerBlockEntity.class);
            electrolyzer.waterTank().fill(new FluidStack(Fluids.WATER, 700), IFluidHandler.FluidAction.EXECUTE);
            requireMethods(helper, Lookup.of(level, electrolyzerPos), "Electrolyzer", "getProgress", "getSpeed", "getTanks");
            List<Map<String, Object>> tanks = lua.getTanks(electrolyzer);
            helper.assertTrue(tanks.size() == 3 && "minecraft:water".equals(tanks.get(0).get("name"))
                    && Integer.valueOf(700).equals(tanks.get(0).get("amount")), "getTanks " + tanks);
            helper.assertTrue(lua.getProgress(electrolyzer) >= 0 && lua.getProgress(electrolyzer) <= 1, "getProgress out of range");

            BlockPos spinnerPos = base.west(3);
            SpinnerBlockEntity spinner = place(level, spinnerPos, ModBlocks.SPINNER.get(), SpinnerBlockEntity.class);
            spinner.inventory().setStackInSlot(0, new ItemStack(ModMaterials.HIGH_PURITY_GRAPHITE.get(), 3));
            requireMethods(helper, Lookup.of(level, spinnerPos), "Spinner", "getProgress", "getSpeed", "getItems");
            helper.assertTrue(Integer.valueOf(3).equals(lua.getItems(spinner).get(1).get("count")), "Spinner getItems " + lua.getItems(spinner));

            for (BlockPos pos : List.of(siphonPos, electrolyzerPos, spinnerPos)) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theDysonLaunchChainIsAPeripheral(GameTestHelper helper) {
        BlockPos base = new BlockPos(60_100, 80, 0);
        TestAreas.inLoadedArea(helper, base, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            DysonPeripheral lua = new DysonPeripheral();
            MassDriverBaseBlockEntity driver = place(level, base, ModBlocks.KINETIC_DRIVE_BASE.get(), MassDriverBaseBlockEntity.class);
            requireMethods(helper, Lookup.of(level, base), "Kinetic Drive Base",
                    "isAssembled", "getProgress", "getLaunches", "getSpeed", "hasPayload", "getSphere");
            helper.assertFalse(lua.isAssembled(driver), "a lone base reads as assembled");
            helper.assertFalse(lua.hasPayload(driver), "a lone base has a payload");

            PayloadChamberBlockEntity chamber = place(level, MassDriver.chamberPos(base), ModBlocks.PAYLOAD_CHAMBER.get(),
                    PayloadChamberBlockEntity.class);
            level.setBlock(MassDriver.nozzlePos(base), ModBlocks.MAGNETIC_BARREL_NOZZLE.get().defaultBlockState(), 3);
            chamber.inventory().setStackInSlot(0, new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get()));
            helper.assertTrue(lua.isAssembled(driver), "the full stack does not read as assembled");
            helper.assertTrue(lua.hasPayload(driver), "a loaded chamber does not read as loaded");
            requireMethods(helper, Lookup.of(level, MassDriver.chamberPos(base)), "Payload Chamber", "getItems");
            helper.assertTrue(lua.getItems(chamber).size() == 1, "chamber getItems " + lua.getItems(chamber));

            Map<String, Object> sphere = lua.getSphere(driver);
            DysonSphereData data = DysonSphereData.of(level);
            helper.assertTrue(Long.valueOf(data.satellites()).equals(sphere.get("satellites"))
                    && Long.valueOf(data.trusses()).equals(sphere.get("trusses"))
                    && Integer.valueOf(data.tier()).equals(sphere.get("tier")), "getSphere " + sphere);

            BlockPos receiverPos = base.east(4);
            QuantumReceiverBlockEntity receiver = place(level, receiverPos, ModBlocks.QUANTUM_RECEIVER.get(), QuantumReceiverBlockEntity.class);
            requireMethods(helper, Lookup.of(level, receiverPos), "Quantum Receiver", "getSpeed", "getStressCapacity", "getSphere");
            helper.assertTrue(lua.getSpeed(receiver) == receiver.getGeneratedSpeed(), "receiver getSpeed");
            helper.assertTrue(lua.getSphere(receiver).equals(sphere), "the receiver sees a different sphere");

            for (BlockPos pos : List.of(base, MassDriver.chamberPos(base), MassDriver.nozzlePos(base), receiverPos)) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /** The Repair Bay's computer reads whether it is formed, its box and why not (bay-blocks). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theRepairBayIsAPeripheral(GameTestHelper helper) {
        BlockPos min = new BlockPos(1_500_000, 80, 4);
        BlockPos max = min.offset(3, 2, 4);
        TestAreas.inLoadedArea(helper, min.offset(2, 1, 2), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.RepairBayPeripheral();
            var bay = com.voidreclaimer.gametest.ships.RepairBayGameTests.build(level, min, max, min);
            requireMethods(helper, Lookup.of(level, min), "Repair Bay", "getStatus", "getWork", "start", "stop", "listen", "stopListening");
            bay.recheck();
            java.util.Map<String, Object> formed = lua.getStatus(bay);
            helper.assertTrue(Boolean.TRUE.equals(formed.get("formed")) && "formed".equals(formed.get("status")), "getStatus " + formed);
            helper.assertTrue(java.util.Map.of("x", 4, "y", 3, "z", 5).equals(formed.get("size")), "size " + formed.get("size"));
            helper.assertTrue(java.util.Map.of("x", max.getX(), "y", max.getY(), "z", max.getZ()).equals(formed.get("max")), "max " + formed.get("max"));
            helper.assertTrue(Integer.valueOf(com.voidreclaimer.station.BayShape.MIN_SIDE).equals(formed.get("minSide")), "minSide " + formed.get("minSide"));
            BlockPos gap = max.below();
            level.setBlock(gap, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            bay.recheck();
            java.util.Map<String, Object> open = lua.getStatus(bay);
            helper.assertTrue(Boolean.FALSE.equals(open.get("formed")) && "open".equals(open.get("status")), "getStatus with a gap " + open);
            helper.assertTrue(java.util.Map.of("x", gap.getX(), "y", gap.getY(), "z", gap.getZ()).equals(open.get("at")), "at " + open.get("at"));
            helper.assertTrue(!open.containsKey("size"), "an open bay has a size: " + open);
            com.voidreclaimer.gametest.ships.RepairBayGameTests.clear(level, min, max);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSolarTrackerIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(325_104, 80, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            com.voidreclaimer.compat.cc.SolarTrackerPeripheral lua = new com.voidreclaimer.compat.cc.SolarTrackerPeripheral();
            var tracker = place(level, pos, ModBlocks.SOLAR_TRACKER.get(), com.voidreclaimer.machine.SolarTrackerBlockEntity.class);
            tracker.refresh();
            requireMethods(helper, Lookup.of(level, pos), "Solar Tracker", "getSpeed", "getStressCapacity", "getSunlight", "getOutputShare");
            helper.assertTrue(lua.getSunlight(tracker) == tracker.light() && tracker.light() > 0, "getSunlight " + lua.getSunlight(tracker));
            helper.assertTrue(lua.getSpeed(tracker) == tracker.getGeneratedSpeed() && lua.getSpeed(tracker) > 0, "getSpeed " + lua.getSpeed(tracker));
            helper.assertTrue(Math.abs(lua.getStressCapacity(tracker) - lua.getOutputShare(tracker) * com.voidreclaimer.Config.SOLAR_TRACKER_STRESS.get()) < 0.01,
                    "getStressCapacity " + lua.getStressCapacity(tracker) + " at share " + lua.getOutputShare(tracker));
            BlockPos mk2Pos = pos.east(3);
            var mk2 = place(level, mk2Pos, ModBlocks.SOLAR_TRACKER_MK2.get(), com.voidreclaimer.machine.SolarTrackerMk2BlockEntity.class);
            mk2.refresh();
            requireMethods(helper, Lookup.of(level, mk2Pos), "Solar Tracker Mk II", "getSpeed", "getStressCapacity", "getSunlight", "getOutputShare");
            helper.assertTrue(lua.getSpeed(mk2) == com.voidreclaimer.Config.SOLAR_TRACKER_MK2_RPM.get(), "Mk II getSpeed " + lua.getSpeed(mk2));
            level.setBlock(mk2Pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSolarPanelIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(330_008, 80, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            com.voidreclaimer.compat.cc.SolarPanelPeripheral lua = new com.voidreclaimer.compat.cc.SolarPanelPeripheral();
            var panel = place(level, pos, ModBlocks.SOLAR_PANEL.get(), com.voidreclaimer.machine.SolarPanelBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Solar Panel", "getGeneration", "getEnergy", "getEnergyCapacity", "getSunlight", "getFacing", "getOutputShare");
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(lua.getSunlight(panel) == panel.light() && panel.light() > 0, "getSunlight " + lua.getSunlight(panel));
                helper.assertTrue(lua.getGeneration(panel) == panel.generation() && lua.getGeneration(panel) > 0, "getGeneration " + lua.getGeneration(panel));
                helper.assertTrue(lua.getEnergy(panel) == panel.storedEnergy() && lua.getEnergy(panel) > 0, "getEnergy " + lua.getEnergy(panel));
                helper.assertTrue(lua.getEnergyCapacity(panel) == panel.energyCapacity(), "getEnergyCapacity");
                helper.assertTrue(lua.getFacing(panel) == 1.0, "a panel off a ship faces the sky by " + lua.getFacing(panel));
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** The Folded Solar Wing's computer folds and unfolds it, is told what is in its way, and reads it as it reads a panel. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSolarWingIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_884_000, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 10, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.SolarWingPeripheral();
            var wing = place(level, pos, ModBlocks.SOLAR_WING.get(), com.voidreclaimer.machine.SolarWingBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Folded Solar Wing", "isOpen", "getOpenness", "setOpen", "hasRoom", "getWings", "getGeneration", "getEnergy");
            BlockPos stone = pos.north(2);
            level.setBlock(stone, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            String said = "";
            try {
                lua.setOpen(wing, true);
            } catch (dan200.computercraft.api.lua.LuaException e) {
                said = e.getMessage();
            }
            helper.assertTrue(said.contains("Stone") && !lua.isOpen(wing) && !lua.hasRoom(wing), "with a stone in its way it says \"" + said + "\"");
            level.setBlock(stone, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            try {
                lua.setOpen(wing, true);
                helper.assertTrue(lua.isOpen(wing) && lua.hasRoom(wing) && lua.getOpenness(wing) < 1 && lua.getWings(wing) == 1, "setOpen(true) left it folded");
                lua.setOpen(wing, false);
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("with room it says " + e.getMessage());
            }
            helper.assertFalse(lua.isOpen(wing), "setOpen(false) left it out");
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** A Docking Collar answers as a Docking Clamp does, at the piece of its ring with the box, and at no other. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDockingCollarIsAPeripheralAtItsBox(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_884_100, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var collar = (com.voidreclaimer.station.DockingCollarBlock) ModBlocks.TUBES.get("docking_collar").get();
            int turn = 5;
            for (int spot = 0; spot < 8; spot++) {
                level.setBlock(pos.offset(collar.part().turns().get(turn).turn(collar.part().cells().get(spot))), collar.state(turn, spot), 3);
            }
            List<BlockPos> ring = collar.ring(pos.offset(collar.part().turns().get(turn).turn(collar.part().cells().get(0))), collar.state(turn, 0));
            BlockPos box = ring.get(com.voidreclaimer.station.DockingCollarBlock.MAIN);
            requireMethods(helper, Lookup.of(level, box), "Docking Collar", "isDocked", "getDockedName", "getStatus", "dock", "release");
            helper.assertTrue(ring.stream().filter(piece -> Lookup.of(level, piece).type != null).toList().equals(List.of(box)), "more of its pieces than the one with the box answer");
            ring.forEach(piece -> level.setBlock(piece, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2));
            helper.succeed();
        });
    }

    /** The Swarm Dish's computer reads what it takes, holds and sees (swarm-dish-block, 2026-12-08). The swarm is left as it is. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSwarmDishIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(330_308, 80, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            com.voidreclaimer.compat.cc.SwarmDishPeripheral lua = new com.voidreclaimer.compat.cc.SwarmDishPeripheral();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var dish = place(level, pos, ModBlocks.SWARM_DISH.get(), com.voidreclaimer.dyson.SwarmDishBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Swarm Dish", "getGeneration", "getEnergy", "getEnergyCapacity", "seesSun", "getDishesSharing", "getSwarmPower");
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(lua.seesSun(dish) && dish.seesSun(), "a dish under deep space's open sky does not see the sun");
                helper.assertTrue(lua.getGeneration(dish) == dish.generation(), "getGeneration " + lua.getGeneration(dish));
                helper.assertTrue(lua.getEnergy(dish) == dish.storedEnergy(), "getEnergy " + lua.getEnergy(dish));
                helper.assertTrue(lua.getEnergyCapacity(dish) == dish.energyCapacity(), "getEnergyCapacity");
                helper.assertTrue(lua.getDishesSharing(dish) >= 1, "getDishesSharing " + lua.getDishesSharing(dish) + " with a dish in the sun");
                helper.assertTrue(lua.getSwarmPower(dish) == com.voidreclaimer.dyson.SwarmDishes.power(), "getSwarmPower " + lua.getSwarmPower(dish));
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** The Greenhouse's computer reads what it makes and holds (oxygen, PR 2, 2026-11-19). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theGreenhouseIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(330_608, 80, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            com.voidreclaimer.compat.cc.GreenhousePeripheral lua = new com.voidreclaimer.compat.cc.GreenhousePeripheral();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var greenhouse = place(level, pos, ModBlocks.GREENHOUSE.get(), com.voidreclaimer.machine.GreenhouseBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Greenhouse", "getOxygenMade", "getRate", "getSunShare", "getWater", "getOxygen", "getCapacity",
                    "getMirroredLight");
            greenhouse.fluids().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            helper.runAfterDelay(25, () -> {
                int water = lua.getWater(greenhouse);
                int oxygen = lua.getOxygen(greenhouse);
                int made = lua.getOxygenMade(greenhouse);
                double sun = lua.getSunShare(greenhouse);
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(sun == 1.0, "deep space's sun gave the greenhouse " + sun);
                helper.assertTrue(made == lua.getRate(greenhouse) && made == com.voidreclaimer.Config.GREENHOUSE_OXYGEN.get(), "getOxygenMade " + made);
                // One second's work or two, by when the test started: each turns as much water into oxygen.
                helper.assertTrue(oxygen > 0 && oxygen % made == 0 && water == 1000 - oxygen, "getOxygen " + oxygen + ", getWater " + water);
                helper.assertTrue(lua.getCapacity(greenhouse) == com.voidreclaimer.Config.GREENHOUSE_TANK.get(), "getCapacity " + lua.getCapacity(greenhouse));
                helper.assertTrue(lua.getMirroredLight(greenhouse) == 1.0, "getMirroredLight off Earth " + lua.getMirroredLight(greenhouse));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSteamTurbineIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(329_104, 80, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            com.voidreclaimer.compat.cc.SteamTurbinePeripheral lua = new com.voidreclaimer.compat.cc.SteamTurbinePeripheral();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var turbine = place(level, pos, ModBlocks.STEAM_TURBINE.get(), com.voidreclaimer.machine.SteamTurbineBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Steam Turbine", "isRunning", "getSpeed", "getStressCapacity", "getWater",
                    "getWaterCapacity", "getIce", "getFuel", "getBurnTicks");
            turbine.inventory().setStackInSlot(com.voidreclaimer.machine.SteamTurbineBlockEntity.ICE, new ItemStack(net.minecraft.world.item.Items.ICE, 3));
            turbine.inventory().setStackInSlot(com.voidreclaimer.machine.SteamTurbineBlockEntity.FUEL, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 2));
            helper.assertTrue(lua.getIce(turbine) == 3 && lua.getFuel(turbine) == 2, "getIce " + lua.getIce(turbine) + ", getFuel " + lua.getFuel(turbine));
            helper.assertTrue(lua.getWaterCapacity(turbine) == turbine.waterCapacity(), "getWaterCapacity");
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(lua.isRunning(turbine) && lua.getSpeed(turbine) == com.voidreclaimer.Config.STEAM_TURBINE_RPM.get(),
                        "isRunning " + lua.isRunning(turbine) + ", getSpeed " + lua.getSpeed(turbine));
                helper.assertTrue(lua.getWater(turbine) == turbine.water() && lua.getWater(turbine) > 0, "getWater " + lua.getWater(turbine));
                helper.assertTrue(lua.getBurnTicks(turbine) > 0, "getBurnTicks " + lua.getBurnTicks(turbine));
                helper.assertTrue(Math.abs(lua.getStressCapacity(turbine) - com.voidreclaimer.Config.STEAM_TURBINE_STRESS.get()) < 0.01,
                        "getStressCapacity " + lua.getStressCapacity(turbine));
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** The controller at chunk-local x 8 facing south keeps its 15 x 15 pad in one force-loaded chunk. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theLaunchComplexIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_904, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            DysonPeripheral lua = new DysonPeripheral();
            net.minecraft.core.Direction facing = net.minecraft.core.Direction.SOUTH;
            for (int across = -LaunchPad.HALF; across <= LaunchPad.HALF; across++) {
                for (int forward = 0; forward < LaunchPad.SIZE; forward++) {
                    level.setBlock(LaunchPad.cell(pos, facing, across, forward), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }
            level.setBlock(pos, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing), 3);
            LaunchControllerBlockEntity controller = (LaunchControllerBlockEntity) level.getBlockEntity(pos);
            requireMethods(helper, Lookup.of(level, pos), "Launch Controller",
                    "isAssembled", "assemble", "disassemble", "getProgress", "getLaunches", "getSpeed", "hasPayload", "getItems", "getSphere");
            helper.assertTrue("ring_incomplete".equals(lua.assemble(controller)), "assemble() without a ring: " + lua.assemble(controller));
            for (BlockPos cell : LaunchPad.ring(pos, facing)) {
                level.setBlock(cell, ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
            }
            helper.assertTrue("assembled".equals(lua.assemble(controller)) && lua.isAssembled(controller), "assemble() with a ring");
            helper.assertFalse(lua.hasPayload(controller), "an empty controller has a payload");
            controller.inventory().setStackInSlot(1, new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get(), 3));
            helper.assertTrue(lua.hasPayload(controller), "a loaded controller reads as empty");
            helper.assertTrue(lua.getItems(controller).size() == 1, "getItems " + lua.getItems(controller));
            helper.assertTrue(lua.getLaunches(controller) == 0 && lua.getProgress(controller) == 0.0, "fresh counters");
            Map<String, Object> sphere = lua.getSphere(controller);
            helper.assertTrue(Long.valueOf(DysonSphereData.of(level).trusses()).equals(sphere.get("trusses")), "getSphere " + sphere);
            helper.assertTrue("disassembled".equals(lua.disassemble(controller)) && !lua.isAssembled(controller), "disassemble()");
            helper.assertTrue("not_assembled".equals(lua.disassemble(controller)), "disassemble() twice");
            controller.inventory().setStackInSlot(1, ItemStack.EMPTY);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSpireIsAPeripheralAndPulsesUnderThePlayersRules(GameTestHelper helper) {
        SpirePeripheral lua = new SpirePeripheral();
        // In deep space the Spire refuses, as it does for a right-click.
        BlockPos spacePos = new BlockPos(60_200, 80, 0);
        TestAreas.inLoadedArea(helper, spacePos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            SpireBlockEntity idle = place(space, spacePos, ModBlocks.TERRAFORMING_SPIRE.get(), SpireBlockEntity.class);
            requireMethods(helper, Lookup.of(space, spacePos), "Terraforming Spire",
                    "isRunning", "getProgress", "getPulses", "getRadius", "pulse", "isAssembled", "assemble", "disassemble", "getSpeed",
                    "getSector", "getSectors", "getRestoredCount", "isCharging", "getCharge", "getCost", "getStock", "getMirroredLight");
            helper.assertFalse(lua.isAssembled(idle), "a lone Spire reads as assembled");
            helper.assertTrue("frame_incomplete".equals(lua.assemble(idle)), "assemble() without a frame: " + lua.assemble(idle));
            helper.assertTrue("not_assembled".equals(lua.disassemble(idle)), "disassemble() without a tower: " + lua.disassemble(idle));
            helper.assertTrue(lua.getSpeed(idle) == 0.0, "getSpeed " + lua.getSpeed(idle));
            helper.assertTrue(lua.getMirroredLight(idle) == 1.0, "getMirroredLight off Earth " + lua.getMirroredLight(idle));
            Object[] refused = lua.pulse(idle).getResult();
            helper.assertTrue(Boolean.FALSE.equals(refused[0]) && "wrong_world".equals(refused[1]),
                    "pulse() in deep space: " + Arrays.toString(refused));
            helper.assertFalse(lua.isRunning(idle), "running in deep space");
            helper.assertTrue(lua.getRadius(idle) == 0, "getRadius away from the planet " + lua.getRadius(idle));
            space.setBlock(spacePos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);

            // On ruined Earth pulse() starts it, and a second call is refused while it runs. The block is removed in
            // the same tick, before the wave touches any ground of the persistent test world.
            ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
            BlockPos earthPos = new BlockPos(344, 200, -304);
            SpireTowerGameTests.clear(earth, earthPos);
            SpireBlockEntity spire = SpireTowerGameTests.place(earth, earthPos);
            try {
                Object[] noTower = lua.pulse(spire).getResult();
                helper.assertTrue(Boolean.FALSE.equals(noTower[0]) && "not_assembled".equals(noTower[1]), "pulse() with no tower: " + Arrays.toString(noTower));
                SpireTowerGameTests.frame(earth, earthPos, ModBlocks.SCAFFOLD.get());
                helper.assertTrue("assembled".equals(lua.assemble(spire)) && lua.isAssembled(spire), "assemble() with a frame");
                java.util.Map<String, Object> sector = lua.getSector(spire);
                helper.assertTrue(sector != null && sector.get("column").equals(4) && sector.get("row").equals(1), "getSector " + sector);
                helper.assertTrue(lua.getRadius(spire) > 128, "getRadius of a tower off the middle of its sector " + lua.getRadius(spire));
                com.voidreclaimer.earth.SectorMap map = com.voidreclaimer.earth.SectorMap.of(earth);
                helper.assertTrue(lua.getRestoredCount(idle) == map.count() && lua.getSectors(idle).size() == 16, "the planet read from deep space");
                Object[] unpaid = lua.pulse(spire).getResult();
                helper.assertTrue(Boolean.FALSE.equals(unpaid[0]) && "no_catalyst".equals(unpaid[1]), "pulse() with nothing loaded: " + Arrays.toString(unpaid));
                helper.assertTrue(lua.getCost(spire).get("water") == com.voidreclaimer.Config.SPIRE_WATER.get(), "getCost " + lua.getCost(spire));
                spire.catalyst().setStackInSlot(0, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.ATMOSPHERIC_CATALYST_CORE.get()));
                spire.waterTank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.PURIFIED_WATER.source().get(), 8000),
                        net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                spire.slurryTank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.BIO_NUTRIENT_SLURRY.source().get(), 4000),
                        net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                Object[] noOxygen = lua.pulse(spire).getResult();
                helper.assertTrue(Boolean.FALSE.equals(noOxygen[0]) && "no_oxygen".equals(noOxygen[1]), "pulse() with no oxygen: " + Arrays.toString(noOxygen));
                spire.oxygenTank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.OXYGEN_GAS.source().get(),
                        com.voidreclaimer.Config.SPIRE_OXYGEN.get()), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(lua.getStock(spire).get("catalysts") == 1 && lua.getStock(spire).get("slurry") == 4000
                        && lua.getStock(spire).get("oxygen").equals(com.voidreclaimer.Config.SPIRE_OXYGEN.get()), "getStock " + lua.getStock(spire));
                helper.assertTrue(lua.getCost(spire).get("oxygen").equals(com.voidreclaimer.Config.SPIRE_OXYGEN.get()), "getCost " + lua.getCost(spire));
                Object[] still = lua.pulse(spire).getResult();
                helper.assertTrue(Boolean.FALSE.equals(still[0]) && "no_rotation".equals(still[1]), "pulse() with no rotation: " + Arrays.toString(still));
                spire.setSpeed(64f);
                Object[] started = lua.pulse(spire).getResult();
                helper.assertTrue(started.length == 1 && Boolean.TRUE.equals(started[0]), "pulse() on ruined Earth: " + Arrays.toString(started));
                helper.assertTrue(lua.isCharging(spire) && !lua.isRunning(spire), "not charging after pulse()");
                helper.assertTrue(lua.getCharge(spire) == 0.0, "charge before the first tick " + lua.getCharge(spire));
                Object[] busy = lua.pulse(spire).getResult();
                helper.assertTrue(Boolean.FALSE.equals(busy[0]) && "busy".equals(busy[1]), "a second pulse(): " + Arrays.toString(busy));
                helper.assertTrue("disassembled".equals(lua.disassemble(spire)) && !lua.isAssembled(spire), "disassemble()");
            } finally {
                SpireTowerGameTests.clear(earth, earthPos);
            }
            helper.succeed();
        });
    }

    /** The peripheral CC finds through its block capability, for our plain blocks (no block entity). */
    private static dan200.computercraft.api.peripheral.IPeripheral capability(ServerLevel level, BlockPos pos) {
        return level.getCapability(dan200.computercraft.api.peripheral.PeripheralCapability.get(), pos, Direction.UP);
    }

    private static void requireLuaFunction(GameTestHelper helper, Class<?> type, String name) {
        boolean found = Arrays.stream(type.getMethods()).anyMatch(m -> m.getName().equals(name)
                && m.isAnnotationPresent(dan200.computercraft.api.lua.LuaFunction.class));
        helper.assertTrue(found, type.getSimpleName() + "." + name + " is not a Lua function");
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSpawnAndTravelBlocksArePeripherals(GameTestHelper helper) {
        BlockPos base = new BlockPos(60_300, 80, 0);
        TestAreas.inLoadedArea(helper, base, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var coreLua = new SpawnTravelPeripherals.BackupCore();

            // Backup Core (block entity: a generic peripheral).
            BackupCoreBlockEntity core = place(level, base, ModBlocks.BACKUP_CORE.get(), BackupCoreBlockEntity.class);
            core.setName("Home");
            core.setCharges(2);
            requireMethods(helper, Lookup.of(level, base), "Backup Core", "getName", "getOwner", "getCharges", "getMaxCharges", "getSunProgress",
                    "isListed", "isWaiting", "getWaitingPlace");
            helper.assertTrue("Home".equals(coreLua.getName(core)) && coreLua.getCharges(core) == 2
                    && coreLua.getMaxCharges(core) == com.voidreclaimer.core.CoreCharging.MAX_CHARGES, "Backup Core values");
            helper.assertTrue(coreLua.getOwner(core) == null, "an unplaced core has an owner");
            helper.assertTrue(!coreLua.isListed(core) && !coreLua.isWaiting(core) && coreLua.getWaitingPlace(core) == 0, "an unplaced core is listed or waits");

            // Tether Anchor (plain block: a capability peripheral).
            BlockPos anchorPos = base.east(3);
            level.setBlock(anchorPos, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            var anchor = capability(level, anchorPos);
            helper.assertTrue(anchor instanceof SpawnTravelPeripherals.TetherAnchor && "void_reclaimer:tether_anchor".equals(anchor.getType()),
                    "CC finds no Tether Anchor peripheral: " + anchor);
            requireLuaFunction(helper, SpawnTravelPeripherals.TetherAnchor.class, "getTethered");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchorPos.getX() + 0.5, anchorPos.getY() + 1, anchorPos.getZ() + 2.5);
            try {
                helper.assertTrue(((SpawnTravelPeripherals.TetherAnchor) anchor).getTethered().isEmpty(), "someone is tethered already");
                com.voidreclaimer.tether.Tether.toggleClip(player, anchorPos);
                helper.assertTrue(((SpawnTravelPeripherals.TetherAnchor) anchor).getTethered().contains(player.getGameProfile().getName()),
                        "the clipped player is not listed: " + ((SpawnTravelPeripherals.TetherAnchor) anchor).getTethered());
            } finally {
                TestPlayers.remove(player);
            }

            // Atmospheric Portal Frame (plain block): nil alone, then a frame 3 wide and 5 high inside (the least to light), unlit and lit.
            BlockPos origin = base.west(6);
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-1, -1, 0), origin.offset(3, 5, 0))) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            BlockPos bottom = origin.below();
            level.setBlock(bottom, ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3);
            var frame = capability(level, bottom);
            helper.assertTrue(frame instanceof SpawnTravelPeripherals.PortalFrame, "CC finds no portal frame peripheral: " + frame);
            requireLuaFunction(helper, SpawnTravelPeripherals.PortalFrame.class, "getPortal");
            helper.assertTrue(((SpawnTravelPeripherals.PortalFrame) frame).getPortal() == null, "a lone frame block reports a portal");
            for (int i = 0; i < 3; i++) {
                for (BlockPos pos : List.of(origin.east(i).below(), origin.east(i).above(5))) {
                    level.setBlock(pos, ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3);
                }
            }
            for (int i = 0; i < 5; i++) {
                for (BlockPos pos : List.of(origin.west().above(i), origin.east(3).above(i))) {
                    level.setBlock(pos, ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3);
                }
            }
            Map<String, Object> unlit = ((SpawnTravelPeripherals.PortalFrame) frame).getPortal();
            helper.assertTrue(unlit != null && Boolean.FALSE.equals(unlit.get("lit")) && Integer.valueOf(3).equals(unlit.get("width"))
                    && Integer.valueOf(5).equals(unlit.get("height")) && "x".equals(unlit.get("axis")), "unlit frame " + unlit);
            helper.assertTrue(com.voidreclaimer.earth.AtmosphericPortals.tryLight(level, bottom), "the test frame did not light");
            helper.assertTrue(Boolean.TRUE.equals(((SpawnTravelPeripherals.PortalFrame) frame).getPortal().get("lit")), "a lit frame reads as unlit");

            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-1, -1, 0), origin.offset(3, 5, 0))) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(base, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(anchorPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theChemicalThrusterIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ThrusterPeripheral lua = new ThrusterPeripheral();
            ChemicalThrusterBlockEntity thruster = place(level, pos, ModBlocks.CHEMICAL_THRUSTER.get(), ChemicalThrusterBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Chemical Thruster", "getThrottle", "getForce", "isFiring", "getSpeed", "getTanks");
            thruster.tank().fill(new FluidStack(com.voidreclaimer.registry.ModFluids.NEBULITE_PROPELLANT.source().get(), 500), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(lua.getThrottle(thruster) == 0.0 && !lua.isFiring(thruster), "idle thruster reads as open");
            helper.assertTrue(Integer.valueOf(500).equals(lua.getTanks(thruster).get(0).get("amount")), "getTanks " + lua.getTanks(thruster));
            level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.assertTrue(lua.getThrottle(thruster) == 1.0, "getThrottle with a redstone block: " + lua.getThrottle(thruster));
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theIonThrusterIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ThrusterPeripheral lua = new ThrusterPeripheral();
            IonThrusterBlockEntity thruster = place(level, pos, ModBlocks.ION_THRUSTER.get(), IonThrusterBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Ion Thruster", "getThrottle", "getForce", "isFiring", "getEnergy", "getEnergyCapacity");
            thruster.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getEnergy(thruster) == 500 && lua.getEnergyCapacity(thruster) == com.voidreclaimer.Config.ION_FE_BUFFER.get(),
                    "energy " + lua.getEnergy(thruster));
            helper.assertTrue(lua.getThrottle(thruster) == 0.0 && !lua.isFiring(thruster), "idle thruster reads as open");
            // The RCS Thruster shares the functions through their common base class.
            BlockPos rcs = pos.east(2);
            level.setBlock(rcs, ModBlocks.RCS_THRUSTER.get().defaultBlockState(), 3);
            requireMethods(helper, Lookup.of(level, rcs), "RCS Thruster", "getThrottle", "getForce", "isFiring", "getEnergy", "getEnergyCapacity");
            level.setBlock(rcs, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            BlockPos wheel = pos.east(4);
            var gyroscope = place(level, wheel, ModBlocks.GYROSCOPE.get(), com.voidreclaimer.ship.GyroscopeBlockEntity.class);
            requireMethods(helper, Lookup.of(level, wheel), "Reaction Wheel Gyroscope", "getTurn", "getEnergy", "getEnergyCapacity");
            gyroscope.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getEnergy(gyroscope) == 500 && lua.getEnergyCapacity(gyroscope) == com.voidreclaimer.Config.GYRO_FE_BUFFER.get() && lua.getTurn(gyroscope) == 0.0,
                    "energy " + lua.getEnergy(gyroscope) + ", turn " + lua.getTurn(gyroscope));
            level.setBlock(wheel, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            BlockPos blades = pos.east(6);
            var propeller = place(level, blades, ModBlocks.AIRSHIP_PROPELLER.get(), com.voidreclaimer.ship.AirshipPropellerBlockEntity.class);
            requireMethods(helper, Lookup.of(level, blades), "Airship Propeller", "isActive", "getThrust", "getAirflow");
            helper.assertTrue(!lua.isActive(propeller) && lua.getThrust(propeller) == 0.0, "a still propeller pushes: " + lua.getThrust(propeller));
            level.setBlock(blades, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A computer scales an Airship Propeller's push (n1214e-q-thr-which): with no computer it pushes fully, as Aeronautics' code gives it;
     * {@code setPower(5)} gives a third of that in {@code getThrust}, the number Sable's physics tick pushes with (its
     * {@code getScaledThrust} is it times the air's pressure); {@code release()} or the computer going gives the full push back. Out of range is clamped,
     * a power and a gyroscope's turn alike, and only not a number is refused (the owner's answer of 2026-12-14).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aComputerScalesAPropellersPush(GameTestHelper helper) {
        BlockPos pos = new BlockPos(64_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ThrusterPeripheral lua = new ThrusterPeripheral();
            var propeller = place(level, pos, ModBlocks.AIRSHIP_PROPELLER.get(), com.voidreclaimer.ship.AirshipPropellerBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Airship Propeller", "setPower", "setPowerNormalized", "getPower", "release", "getThrust");
            BlockPos wheel = pos.east(3);
            var gyroscope = place(level, wheel, ModBlocks.GYROSCOPE.get(), com.voidreclaimer.ship.GyroscopeBlockEntity.class);
            requireMethods(helper, Lookup.of(level, wheel), "Reaction Wheel Gyroscope", "setTurn", "release");
            TestComputer first = new TestComputer("left");
            TestComputer second = new TestComputer("right");
            propeller.rotationSpeed = 8.0f;
            double plain = propeller.getConfigThrust() * Math.abs(8.0f * 3.3333333f);
            double full = propeller.getThrust();
            helper.assertTrue(lua.getPower(propeller) == 15.0 && plain > 0.0 && Math.abs(Math.abs(full) - plain) < 1e-6 * plain,
                    "with no computer: power " + lua.getPower(propeller) + ", thrust " + full + " against Aeronautics' " + plain);
            try {
                lua.setPower(propeller, first, 5);
            } catch (LuaException e) {
                helper.fail("setPower refused: " + e.getMessage());
            }
            helper.assertTrue(lua.getPower(propeller) == 5.0 && Math.abs(propeller.getThrust() - full / 3.0) < 1e-9 * Math.abs(full),
                    "setPower 5: power " + lua.getPower(propeller) + ", thrust " + propeller.getThrust() + " of " + full);
            // The client's copy reads the share from the block's update packet, so the goggles' thrust line scales too (prop-share-client).
            var client = new com.voidreclaimer.ship.AirshipPropellerBlockEntity(pos, level.getBlockState(pos));
            client.handleUpdateTag(propeller.getUpdateTag(level.registryAccess()), level.registryAccess());
            helper.assertTrue(Math.abs(client.share() - 1.0 / 3.0) < 1e-9, "the client's copy was not sent the share: it reads " + client.share());
            helper.assertTrue(lua.release(propeller, first) && lua.getPower(propeller) == 15.0 && propeller.getThrust() == full,
                    "released: power " + lua.getPower(propeller) + ", thrust " + propeller.getThrust());
            try {
                lua.setPowerNormalized(propeller, second, 0.0);
            } catch (LuaException e) {
                helper.fail("setPowerNormalized refused: " + e.getMessage());
            }
            helper.assertTrue(propeller.getThrust() == 0.0 && !lua.release(propeller, first), "power 0 pushes " + propeller.getThrust());
            second.attached = false;
            helper.assertTrue(lua.getPower(propeller) == 15.0 && propeller.getThrust() == full,
                    "its computer went: power " + lua.getPower(propeller) + ", thrust " + propeller.getThrust());
            TestComputer third = new TestComputer("top");
            for (LuaCall call : List.<LuaCall>of(() -> lua.setPowerNormalized(propeller, third, Double.NaN), () -> lua.setTurn(gyroscope, third, Double.NaN, 0, 0))) {
                helper.assertTrue(refusal(call) != null, "an argument that is not a number was taken");
            }
            helper.assertTrue(lua.getPower(propeller) == 15.0 && !propeller.computerHeld() && !gyroscope.computerHeld(), "a refused call held it");
            helper.assertTrue(refusal(() -> lua.setPower(propeller, third, 4_294_967_301L)) == null && lua.getPower(propeller) == 15.0 && propeller.computerHeld(),
                    "setPower(4294967301) is not clamped to 15 and held: power " + lua.getPower(propeller) + ", held " + propeller.computerHeld());
            helper.assertTrue(refusal(() -> lua.setPowerNormalized(propeller, third, -0.5)) == null && lua.getPower(propeller) == 0.0,
                    "setPowerNormalized(-0.5) is not clamped to 0: power " + lua.getPower(propeller));
            helper.assertTrue(refusal(() -> lua.setTurn(gyroscope, third, 0, 1.5, 0)) == null && gyroscope.computerHeld(), "setTurn(0, 1.5, 0) is not clamped but refused");
            helper.assertTrue(lua.release(propeller, third) && lua.release(gyroscope, third), "the clamped calls did not hold");
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(wheel, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A computer sets a thruster's power with Create Propulsion's names (n1214e-q-thr-names) and holds it from redstone until it lets go
     * or goes (n1214e-q-thr-redstone): an Ion Thruster under a redstone block fires at what the computer set, through its own firing, so
     * the push is that share of full; the last computer to set it holds it, and only its release or its going gives it back to
     * redstone (n1214e-da-thr-two-computers). A power out of range is clamped as Propulsion's is, a huge one never wrapping round to a
     * small one (the owner's answer of 2026-12-14), and only not a number is refused. A computer that reboots
     * lets go, though CC keeps it attached through the reboot (its boot count, {@code ComputerBoots}, moves). With no energy or
     * fuel a set power pushes nothing (control follows player rules); the Chemical Thruster, and so the Bio Engine, takes it too.
     */
    /** The stand-in computer that reboots in {@link #aComputersPowerBeatsRedstoneUntilItLetsGo}: an id no real computer of the tests has. */
    private static final int REBOOTED_STAND_IN = 5_226_162;

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aComputersPowerBeatsRedstoneUntilItLetsGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(64_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ThrusterPeripheral lua = new ThrusterPeripheral();
            BlockPos dryPos = pos.east(3);
            BlockPos chemicalPos = pos.east(6);
            IonThrusterBlockEntity thruster = place(level, pos, ModBlocks.ION_THRUSTER.get(), IonThrusterBlockEntity.class);
            var dry = place(level, dryPos, ModBlocks.RCS_THRUSTER.get(), com.voidreclaimer.ship.RcsThrusterBlockEntity.class);
            ChemicalThrusterBlockEntity chemical = place(level, chemicalPos, ModBlocks.CHEMICAL_THRUSTER.get(), ChemicalThrusterBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Ion Thruster", "setPower", "setPowerNormalized", "getPower", "release");
            requireMethods(helper, Lookup.of(level, chemicalPos), "Chemical Thruster", "setPower", "setPowerNormalized", "getPower", "release");
            thruster.energy().receiveEnergy(com.voidreclaimer.Config.ION_FE_BUFFER.get(), false);
            level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            TestComputer first = new TestComputer("left");
            TestComputer second = new TestComputer("right");
            TestComputer third = new TestComputer("top");
            double[] full = new double[1];
            helper.startSequence().thenIdle(2).thenExecute(() -> {
                full[0] = thruster.force();
                helper.assertTrue(lua.getPower(thruster) == 15.0 && full[0] > 0.0, "under a redstone block: power " + lua.getPower(thruster) + ", force " + full[0]);
                try {
                    lua.setPower(thruster, first, 5);
                    lua.setPower(dry, first, 15);
                    lua.setPower(chemical, first, 15);
                } catch (LuaException e) {
                    helper.fail("setPower refused: " + e.getMessage());
                }
            }).thenIdle(2).thenExecute(() -> {
                double share = thruster.force() / full[0];
                helper.assertTrue(lua.getPower(thruster) == 5.0 && Math.abs(share - 5.0 / 15.0) < 0.01,
                        "a computer's power 5 under a redstone block: power " + lua.getPower(thruster) + ", push " + share + " of full");
                helper.assertTrue(lua.getPower(dry) == 15.0 && dry.force() == 0.0, "with no energy a computer's power pushes: " + dry.force());
                helper.assertTrue(lua.getThrottle(chemical) == 1.0 && lua.getPower(chemical) == 15.0 && chemical.force() == 0.0,
                        "a Chemical Thruster with no fuel set to 15: throttle " + lua.getThrottle(chemical) + ", force " + chemical.force());
                try {
                    lua.setPowerNormalized(thruster, second, 0.5);
                } catch (LuaException e) {
                    helper.fail("setPowerNormalized refused: " + e.getMessage());
                }
                helper.assertTrue(lua.getPower(thruster) == 7.5, "the last computer to set it does not hold it: power " + lua.getPower(thruster));
                helper.assertTrue(!lua.release(thruster, first) && lua.getPower(thruster) == 7.5,
                        "the computer that lost it let it go: power " + lua.getPower(thruster));
                first.attached = false;
                helper.assertTrue(lua.getPower(thruster) == 7.5, "the computer that lost it went and took it along: power " + lua.getPower(thruster));
                helper.assertTrue(lua.release(thruster, second) && lua.getPower(thruster) == 15.0,
                        "released, it does not follow redstone: power " + lua.getPower(thruster));
                try {
                    lua.setPower(thruster, third, 0);
                } catch (LuaException e) {
                    helper.fail("setPower 0 refused: " + e.getMessage());
                }
                helper.assertTrue(lua.getPower(thruster) == 0.0, "setPower 0 under a redstone block: power " + lua.getPower(thruster));
                third.attached = false;
                helper.assertTrue(lua.getPower(thruster) == 15.0, "its computer went and it does not follow redstone: power " + lua.getPower(thruster));
                TestComputer fourth = new TestComputer("bottom");
                helper.assertTrue(refusal(() -> lua.setPowerNormalized(thruster, fourth, Double.NaN)) != null, "a power that is not a number was taken");
                helper.assertTrue(lua.getPower(thruster) == 15.0 && !thruster.computerHeld(), "a refused power held it: power " + lua.getPower(thruster));
                record Clamped(String asked, LuaCall call, double power) {}
                for (Clamped clamped : List.of(new Clamped("setPower(20)", () -> lua.setPower(thruster, fourth, 20), 15.0),
                        new Clamped("setPower(-3)", () -> lua.setPower(thruster, fourth, -3), 0.0),
                        new Clamped("setPower(4294967301)", () -> lua.setPower(thruster, fourth, 4_294_967_301L), 15.0),
                        new Clamped("setPowerNormalized(1.5)", () -> lua.setPowerNormalized(thruster, fourth, 1.5), 15.0),
                        new Clamped("setPowerNormalized(-0.5)", () -> lua.setPowerNormalized(thruster, fourth, -0.5), 0.0))) {
                    helper.assertTrue(refusal(clamped.call()) == null && thruster.computerHeld() && lua.getPower(thruster) == clamped.power(),
                            clamped.asked() + " is not clamped to " + clamped.power() + " as Propulsion's is: power " + lua.getPower(thruster));
                }
                helper.assertTrue(lua.release(thruster, fourth) && lua.getPower(thruster) == 15.0, "released, it does not follow redstone: power " + lua.getPower(thruster));
                TestComputer rebooted = new TestComputer("front", REBOOTED_STAND_IN);
                try {
                    lua.setPower(thruster, rebooted, 3);
                } catch (LuaException e) {
                    helper.fail("setPower 3 refused: " + e.getMessage());
                }
                helper.assertTrue(lua.getPower(thruster) == 3.0, "setPower 3 under a redstone block: power " + lua.getPower(thruster));
                com.voidreclaimer.compat.cc.ComputerBoots.bump(REBOOTED_STAND_IN);
                com.voidreclaimer.compat.cc.ComputerBoots.bump(REBOOTED_STAND_IN);
                helper.assertTrue(rebooted.attached && lua.getPower(thruster) == 15.0 && !thruster.computerHeld(),
                        "a computer that rebooted, attached all along, still holds it: power " + lua.getPower(thruster));
            }).thenExecute(() -> {
                for (BlockPos spot : List.of(pos, pos.above(), dryPos, chemicalPos)) {
                    level.setBlock(spot, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theUplinkSeatIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(61_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.UplinkSeatPeripheral();
            var seat = place(level, pos, ModBlocks.UPLINK_SEAT.get(), com.voidreclaimer.link.UplinkSeatBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Uplink Seat", "getSeatId", "getRange", "isOccupied", "getOccupant", "getFacing", "isShielded");
            helper.assertTrue(lua.getRange(seat) >= com.voidreclaimer.Config.LINK_SEAT_RANGE.get(), "the seat reaches " + lua.getRange(seat));
            helper.assertTrue(seat.id().toString().equals(lua.getSeatId(seat)), "the seat's id");
            helper.assertTrue(!lua.isOccupied(seat) && "".equals(lua.getOccupant(seat)), "a fresh seat reads as taken");
            helper.assertTrue("south".equals(lua.getFacing(seat)), "a seat with no facing named reads " + lua.getFacing(seat));
            level.setBlock(pos, seat.getBlockState().setValue(com.voidreclaimer.link.UplinkSeatBlock.FACING, net.minecraft.core.Direction.WEST), 3);
            helper.assertTrue("west".equals(lua.getFacing(seat)), "a seat turned west reads " + lua.getFacing(seat));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void theMonolithIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(195_608, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.MonolithPeripheral();
            var monolith = place(level, pos, ModBlocks.DATA_MONOLITH.get(), com.voidreclaimer.monolith.MonolithBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Data Monolith", "getLogsDecoded", "isDecoding", "isOnline", "isRaised", "getTrust", "getSector", "getEnergy", "getEnergyCapacity", "getEnergyUse");
            helper.assertTrue(!lua.isOnline(monolith) && lua.getEnergy(monolith) == 0, "a fresh Monolith reads as running");
            helper.assertTrue(lua.getEnergyCapacity(monolith) == com.voidreclaimer.Config.MONOLITH_FE_BUFFER.get(), "the Monolith's buffer reads " + lua.getEnergyCapacity(monolith));
            helper.assertTrue(lua.getEnergyUse(monolith) == com.voidreclaimer.Config.MONOLITH_FE_PER_TICK.get(), "the Monolith's use reads " + lua.getEnergyUse(monolith));
            helper.assertTrue(lua.getSector(monolith) == com.voidreclaimer.earth.Sectors.NONE, "off the planet it has no sector: " + lua.getSector(monolith));
            monolith.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getEnergy(monolith) == 500, "the Monolith's energy reads " + lua.getEnergy(monolith));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theRelayIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_432, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.RelayPeripheral();
            var relay = place(level, pos, ModBlocks.RELAY.get(), com.voidreclaimer.link.RelayBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Relay", "getRelayId", "isOnline", "isShielded", "getRange", "getEnergy", "getEnergyCapacity", "getEnergyUse", "getRelayCount", "listen", "stopListening");
            helper.assertTrue(relay.id().toString().equals(lua.getRelayId(relay)), "the relay's id");
            helper.assertTrue(!lua.isOnline(relay) && lua.getEnergy(relay) == 0, "a fresh relay reads as running");
            helper.assertTrue(lua.getEnergyCapacity(relay) == com.voidreclaimer.Config.LINK_RELAY_FE_BUFFER.get(), "the relay's buffer reads " + lua.getEnergyCapacity(relay));
            helper.assertTrue(lua.getEnergyUse(relay) == com.voidreclaimer.Config.LINK_RELAY_FE_PER_TICK.get(), "the relay's use reads " + lua.getEnergyUse(relay));
            relay.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getEnergy(relay) == 500, "the relay's energy reads " + lua.getEnergy(relay));
            helper.assertTrue(lua.getRange(relay) >= com.voidreclaimer.Config.LINK_RELAY_RANGE.get(), "the relay's range reads " + lua.getRange(relay));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * The Gravity Generator is a peripheral: a script reads it and sets its mode, radius and strength, kept in range, and its shape and
     * box: a box's sides are kept in range too, and it pays by its volume (the owner's answers of 2026-11-10), its height included.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theGravityGeneratorIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.GravityGeneratorPeripheral();
            var generator = place(level, pos, ModBlocks.GRAVITY_GENERATOR.get(), com.voidreclaimer.station.GravityGeneratorBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Gravity Generator", "isOnline", "isPowered", "getMode", "setMode", "getRadius", "setRadius",
                    "getMaxRadius", "getStrength", "setStrength", "getEnergy", "getEnergyCapacity", "getEnergyUse", "getShape", "setShape", "getBox", "setBox",
                    "isOn", "setOn");
            helper.assertTrue(!lua.isOnline(generator) && !lua.isPowered(generator) && lua.isOn(generator) && "plane".equals(lua.getMode(generator)),
                    "a new generator reads online " + lua.isOnline(generator) + ", switched on " + lua.isOn(generator) + ", mode " + lua.getMode(generator));
            try {
                helper.assertTrue("point".equals(lua.setMode(generator, "POINT")) && generator.mode() == com.voidreclaimer.space.GravityMode.POINT, "setMode did not set point");
                lua.setMode(generator, "sideways");
                helper.fail("setMode took an unknown mode");
            } catch (dan200.computercraft.api.lua.LuaException expected) {
                helper.assertTrue(generator.mode() == com.voidreclaimer.space.GravityMode.POINT, "a refused mode changed it to " + generator.mode());
            }
            helper.assertTrue(lua.setRadius(generator, 30) == 30 && lua.getRadius(generator) == 30, "setRadius(30) gave " + lua.getRadius(generator));
            helper.assertTrue(lua.setRadius(generator, 100_000) == lua.getMaxRadius(generator), "setRadius past the largest gave " + lua.getRadius(generator));
            helper.assertTrue(lua.setStrength(generator, 0.25) == 0.25 && lua.setStrength(generator, 9) == 1.0, "setStrength out of range gave " + lua.getStrength(generator));
            int full = lua.getEnergyUse(generator);
            lua.setStrength(generator, 0.25);
            helper.assertTrue(lua.getEnergyUse(generator) < full, "a weaker field uses " + lua.getEnergyUse(generator) + " FE/t, a full one " + full);
            helper.assertTrue(lua.getEnergyCapacity(generator) == com.voidreclaimer.Config.GRAVITY_FE_BUFFER.get(), "the buffer reads " + lua.getEnergyCapacity(generator));
            generator.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getEnergy(generator) == 500, "the energy reads " + lua.getEnergy(generator));
            // The box shape: a script swaps it, sets its sides (kept to 1 up to the largest radius), and pays by its volume.
            try {
                lua.setMode(generator, "plane");
                helper.assertTrue("sphere".equals(lua.getShape(generator)) && "box".equals(lua.setShape(generator, "BOX")) && generator.boxShape(),
                        "setShape did not make a box: " + lua.getShape(generator));
                lua.setShape(generator, "cube");
                helper.fail("setShape took an unknown shape");
            } catch (dan200.computercraft.api.lua.LuaException expected) {
                helper.assertTrue(generator.boxShape(), "a refused shape changed the box back to a sphere");
            }
            helper.assertTrue(lua.setBox(generator, 4, 6, 12).equals(java.util.Map.of("width", 4, "height", 6, "depth", 12)), "setBox(4, 6, 12) gave " + lua.getBox(generator));
            int largest = lua.getMaxRadius(generator);
            helper.assertTrue(lua.setBox(generator, 0, 100_000, 5).equals(java.util.Map.of("width", 1, "height", largest, "depth", 5)),
                    "setBox out of range gave " + lua.getBox(generator) + ", the largest " + largest);
            // At full strength, so the steps are not lost in the rounding of a weak field's small cost.
            lua.setStrength(generator, 1.0);
            lua.setBox(generator, 4, 4, 4);
            int small = lua.getEnergyUse(generator);
            lua.setBox(generator, 8, 4, 8);
            int wide = lua.getEnergyUse(generator);
            lua.setBox(generator, 8, 8, 8);
            int tall = lua.getEnergyUse(generator);
            helper.assertTrue(small < wide && wide < tall, "a box's use: 4 x 4 x 4 " + small + " FE/t, 8 x 4 x 8 " + wide + ", 8 x 8 x 8 " + tall);
            try {
                helper.assertTrue("sphere".equals(lua.setShape(generator, "sphere")) && !generator.boxShape(), "setShape did not make a sphere again");
            } catch (dan200.computercraft.api.lua.LuaException unexpected) {
                helper.fail("setShape refused sphere: " + unexpected.getMessage());
            }
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A script switches a powered Gravity Generator off, and it goes dark and keeps its power; switched on again, it runs. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aScriptSwitchesTheGravityGeneratorOffAndOn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(295_000, 80, -4_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.GravityGeneratorPeripheral();
            var generator = place(level, pos, ModBlocks.GRAVITY_GENERATOR.get(), com.voidreclaimer.station.GravityGeneratorBlockEntity.class);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(lua.isOnline(generator) && lua.isOn(generator), "a powered generator reads online " + lua.isOnline(generator));
                boolean saidOff = lua.setOn(generator, false);
                helper.assertTrue(!saidOff, "setOn(false) returned true");
                helper.assertTrue(!lua.isOn(generator) && !lua.isOnline(generator), "setOn(false) left it switched on " + lua.isOn(generator) + ", online " + lua.isOnline(generator));
                int held = lua.getEnergy(generator);
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(!lua.isOnline(generator) && lua.getEnergy(generator) == held,
                            "switched off by a script it reads online " + lua.isOnline(generator) + ", energy " + held + " then " + lua.getEnergy(generator));
                    helper.assertTrue(lua.setOn(generator, true), "setOn(true) returned false");
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(lua.isOn(generator) && lua.isOnline(generator), "setOn(true) left it dark with " + lua.getEnergy(generator) + " FE");
                        level.removeBlock(pos, false);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * The Artificial Mass block is a peripheral, and runs as its rules say: a script reads it and sets its mass, kept to 0 up to 1; it
     * has mass only while it has power; more mass uses more power; and a redstone signal switches it off.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theArtificialMassIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(291_700, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var lua = new com.voidreclaimer.compat.cc.ArtificialMassPeripheral();
            var mass = place(level, pos, ModBlocks.ARTIFICIAL_MASS.get(), com.voidreclaimer.station.ArtificialMassBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Artificial Mass", "isOnline", "isPowered", "getMass", "setMass", "getPulledMass", "getGravity", "getEnergy",
                    "getEnergyCapacity", "getEnergyUse");
            helper.assertTrue(!lua.isOnline(mass) && !lua.isPowered(mass) && lua.getMass(mass) == 1.0 && lua.getPulledMass(mass) == 0.0,
                    "a new block reads online " + lua.isOnline(mass) + ", mass " + lua.getMass(mass) + ", pulled " + lua.getPulledMass(mass));
            int full = lua.getEnergyUse(mass);
            helper.assertTrue(lua.setMass(mass, 0.25) == 0.25 && lua.getEnergyUse(mass) < full && lua.getEnergyUse(mass) > com.voidreclaimer.Config.MASS_FE_BASE.get(),
                    "a quarter mass uses " + lua.getEnergyUse(mass) + " FE/t, a full one " + full);
            helper.assertTrue(lua.setMass(mass, 9) == 1.0 && lua.setMass(mass, -3) == 0.0 && lua.setMass(mass, 0.5) == 0.5, "setMass out of range gave " + lua.getMass(mass));
            // To the nearest twentieth, as the screen's buttons and the Control Panel's row set it (n1208d-cc-setmass-twentieths).
            helper.assertTrue(lua.setMass(mass, 0.333) == 0.35 && lua.getMass(mass) == 0.35 && lua.setMass(mass, 0.32) == 0.3 && lua.setMass(mass, 0.5) == 0.5,
                    "setMass between the twentieths gave " + lua.getMass(mass));
            helper.assertTrue(level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, null) != null, "it takes no Forge Energy");
            mass.energy().receiveEnergy(lua.getEnergyCapacity(mass), false);
            helper.runAfterDelay(5, () -> {
                var lit = (com.voidreclaimer.station.ArtificialMassBlockEntity) level.getBlockEntity(pos);
                boolean on = lua.isOnline(lit);
                double pulled = lua.getPulledMass(lit);
                int left = lua.getEnergy(lit);
                level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                helper.runAfterDelay(5, () -> {
                    var off = (com.voidreclaimer.station.ArtificialMassBlockEntity) level.getBlockEntity(pos);
                    String facts = "with power: online " + on + ", pulled " + pulled + ", " + left + " FE left of " + lua.getEnergyCapacity(off)
                            + "; under redstone: online " + lua.isOnline(off) + ", powered " + lua.isPowered(off) + ", pulled " + lua.getPulledMass(off);
                    boolean ran = on && pulled == 0.5 && left < lua.getEnergyCapacity(off);
                    boolean switchedOff = !lua.isOnline(off) && lua.isPowered(off) && lua.getPulledMass(off) == 0.0 && lua.getMass(off) == 0.5;
                    level.removeBlock(pos.above(), false);
                    level.removeBlock(pos, false);
                    helper.assertTrue(ran, "it did not run on its power: " + facts);
                    helper.assertTrue(switchedOff, "redstone did not switch it off: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /** A Hull Hatch (and so a Hull Door) is a peripheral: a script opens, shuts and toggles it, but not against redstone. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theHullDoorIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_160, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.HULL_HATCH.get().defaultBlockState(), 3);
            var peripheral = capability(level, pos);
            helper.assertTrue(peripheral instanceof com.voidreclaimer.compat.cc.DoorPeripheral && "void_reclaimer:hull_door".equals(peripheral.getType()),
                    "CC finds no hatch peripheral: " + peripheral);
            for (String name : List.of("isOpen", "open", "close", "toggle", "isPowered")) {
                requireLuaFunction(helper, com.voidreclaimer.compat.cc.DoorPeripheral.class, name);
            }
            var lua = (com.voidreclaimer.compat.cc.DoorPeripheral) peripheral;
            helper.assertTrue(!lua.isOpen() && !lua.isPowered(), "a new hatch reads shut and unpowered");
            helper.assertTrue(lua.open() && lua.isOpen() && !lua.open(), "open() opens it once");
            helper.assertTrue(lua.toggle() && !lua.isOpen(), "toggle() shuts it");
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.assertTrue(lua.isPowered() && lua.isOpen() && !lua.close() && !lua.toggle() && lua.isOpen(), "redstone holds it open against the script");
            level.removeBlock(pos.east(), false);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A wreck's door is a peripheral that says whether it is open, and has nothing that opens it: only waking the wreck does. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWrecksDoorIsAPeripheralThatOnlyReads(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_728_000, 120, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(at, ModBlocks.WRECK_DOOR.get().defaultBlockState(), 3);
            var peripheral = capability(level, at);
            helper.assertTrue(peripheral instanceof com.voidreclaimer.compat.cc.WreckDoorPeripheral && "void_reclaimer:wreck_door".equals(peripheral.getType()),
                    "CC finds no wreck door peripheral: " + peripheral);
            List<String> functions = java.util.Arrays.stream(com.voidreclaimer.compat.cc.WreckDoorPeripheral.class.getMethods())
                    .filter(method -> method.isAnnotationPresent(dan200.computercraft.api.lua.LuaFunction.class)).map(java.lang.reflect.Method::getName).toList();
            helper.assertTrue(functions.equals(List.of("isOpen")), "its functions are " + functions);
            var door = (com.voidreclaimer.compat.cc.WreckDoorPeripheral) peripheral;
            helper.assertTrue(!door.isOpen(), "a shut door reads open");
            level.setBlock(at, level.getBlockState(at).setValue(com.voidreclaimer.relic.WreckDoorBlock.OPEN, true), 3);
            helper.assertTrue(door.isOpen(), "an open door reads shut");
            helper.succeed();
        });
    }

    /**
     * A Sliding Hatch door is a peripheral that opens partway and at a speed (the owner's ask of 2026-11-04): half open, the half away from
     * the wall lets things through and the half by it doesn't; a speed out of range is kept in range; redstone still holds it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSlidingHatchIsAPeripheral(GameTestHelper helper) {
        BlockPos west = new BlockPos(275_852, 80, 0);
        TestAreas.inLoadedArea(helper, west.east(2), 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var east = ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS, Direction.Axis.Z)
                    .setValue(com.voidreclaimer.hull.SlidingHatchBlock.SLIDE, Direction.EAST);
            for (int x = 0; x < 4; x++) {
                level.setBlock(west.east(x), east, 3);
            }
            var peripheral = capability(level, west);
            helper.assertTrue(peripheral instanceof com.voidreclaimer.compat.cc.SlidingHatchPeripheral && "void_reclaimer:sliding_hatch".equals(peripheral.getType()),
                    "CC finds no sliding hatch peripheral: " + peripheral);
            for (String name : List.of("isOpen", "open", "close", "toggle", "isPowered", "getOpenness", "setOpenness", "isMoving", "getSpeed", "setSpeed", "getSize")) {
                requireLuaFunction(helper, com.voidreclaimer.compat.cc.SlidingHatchPeripheral.class, name);
            }
            var lua = (com.voidreclaimer.compat.cc.SlidingHatchPeripheral) peripheral;
            helper.assertTrue(lua.getSize().get("blocks").equals(4) && lua.getSize().get("travel").equals(4) && !lua.isOpen() && lua.getOpenness() == 0,
                    "a new door of four reads shut, and slides four: " + lua.getSize());
            helper.assertTrue(lua.setOpenness(0.5) && lua.isOpen() && lua.getOpenness() == 0.5 && lua.isMoving(), "setOpenness(0.5) sends it halfway");
            List<Boolean> clear = new java.util.ArrayList<>();
            for (int x = 0; x < 4; x++) {
                clear.add(level.getBlockState(west.east(x)).getValue(com.voidreclaimer.hull.SlidingHatchBlock.OPEN));
            }
            helper.assertTrue(clear.equals(List.of(true, true, false, false)), "half open, the half away from the wall lets things through: " + clear);
            helper.assertTrue(lua.setSpeed(2) == 2 && ((com.voidreclaimer.hull.SlidingHatchBlockEntity) level.getBlockEntity(west.east(3))).speed() == 2f,
                    "setSpeed sets the whole door's speed");
            helper.assertTrue(lua.setSpeed(100) == com.voidreclaimer.hull.DoorGroups.FASTEST_SPEED, "a speed out of range is kept in range: " + lua.getSpeed());
            helper.assertTrue(lua.close() && !lua.isOpen(), "close() shuts it from partway");
            level.setBlock(west.east(3).below(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.assertTrue(lua.isPowered() && lua.getOpenness() == 1 && !lua.setOpenness(0.25) && !lua.close(), "redstone holds the door fully open");
            level.removeBlock(west.east(3).below(), false);
            for (int x = 0; x < 4; x++) {
                level.removeBlock(west.east(x), false);
            }
            helper.succeed();
        });
    }

    /** A Hull Redstone Link as a script sees it: its frequency set by name, a signal sent, switched over, and what it refuses. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theHullLinkIsAPeripheral(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_915_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var link = place(level, at, ModBlocks.HULL_LINK.get(), com.voidreclaimer.hull.HullLinkBlockEntity.class);
            var lua = new com.voidreclaimer.compat.cc.HullLinkPeripheral();
            for (String name : List.of("isReceiver", "setReceiver", "getSignal", "send", "getFrequency", "setFrequency", "isOwnVessel", "setOwnVessel")) {
                requireLuaFunction(helper, com.voidreclaimer.compat.cc.HullLinkPeripheral.class, name);
            }
            try {
                lua.setFrequency(link, java.util.Optional.of("minecraft:lapis_lazuli"), java.util.Optional.empty());
                Object[] frequency = lua.getFrequency(link).getResult();
                helper.assertTrue("minecraft:lapis_lazuli".equals(frequency[0]) && frequency[1] == null, "its frequency reads " + java.util.Arrays.toString(frequency));
                lua.send(link, 5);
            } catch (LuaException e) {
                helper.fail("a plain call was refused: " + e.getMessage());
            }
            refused(helper, "an unknown item", () -> lua.setFrequency(link, java.util.Optional.of("minecraft:no_such_item"), java.util.Optional.empty()));
            refused(helper, "a strength of 16", () -> lua.send(link, 16));
            helper.runAfterDelay(4, () -> {
                helper.assertTrue(!lua.isReceiver(link) && lua.getSignal(link) == 5, "sent 5 it reads " + lua.getSignal(link));
                lua.setReceiver(link, true);
                helper.assertTrue(lua.isReceiver(link) && lua.getSignal(link) == 0, "switched over it reads " + lua.getSignal(link));
                refused(helper, "sending from a receiver", () -> lua.send(link, 5));
                lua.setOwnVessel(link, true);
                boolean kept = lua.isOwnVessel(link) && link.ownVessel();
                lua.setOwnVessel(link, false);
                helper.assertTrue(kept && !lua.isOwnVessel(link) && !link.ownVessel(), "kept to its vessel it reads " + kept + ", let go " + lua.isOwnVessel(link));
                level.removeBlock(at, false);
                helper.succeed();
            });
        });
    }

    private static void refused(GameTestHelper helper, String what, LuaCall call) {
        try {
            call.run();
        } catch (LuaException e) {
            return;
        }
        helper.fail(what + " was not refused");
    }

    /** An Airlock Panel as a script sees it: its doors counted from 1, one asked for by its number, a door that isn't there or is open already refused, and what its lamp shows. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theAirlockPanelIsAPeripheral(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_799_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, floor.east(), 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos at = com.voidreclaimer.gametest.ships.AirlockRooms.build(level, floor);
            var panel = (com.voidreclaimer.hull.AirlockPanelBlockEntity) level.getBlockEntity(at);
            var lua = new com.voidreclaimer.compat.cc.AirlockPanelPeripheral();
            for (String name : List.of("getDoorCount", "getOpenDoor", "getState", "cycle", "openDoor")) {
                requireLuaFunction(helper, com.voidreclaimer.compat.cc.AirlockPanelPeripheral.class, name);
            }
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(lua.getDoorCount(panel) == 2 && lua.getOpenDoor(panel) == null && lua.getState(panel).equals("ready"),
                        "a new airlock reads " + lua.getDoorCount(panel) + " doors, open " + lua.getOpenDoor(panel) + ", " + lua.getState(panel));
                helper.assertTrue(!lua.openDoor(panel, 0) && !lua.openDoor(panel, 3), "a door that isn't there is opened");
                helper.assertTrue(lua.openDoor(panel, 2) && !lua.cycle(panel), "door 2 isn't opened, or it cycles again on its way");
                helper.runAfterDelay(60, () -> {
                    helper.assertTrue(com.voidreclaimer.hull.HullDoors.isOpen(level, floor.east(3)) && Integer.valueOf(2).equals(lua.getOpenDoor(panel)) && !lua.openDoor(panel, 2),
                            "openDoor(2) opened door " + lua.getOpenDoor(panel));
                    helper.assertTrue(lua.cycle(panel), "cycle() is refused with door 2 open");
                    helper.runAfterDelay(60, () -> {
                        helper.assertTrue(Integer.valueOf(1).equals(lua.getOpenDoor(panel)), "cycle() after door 2 opened door " + lua.getOpenDoor(panel));
                        com.voidreclaimer.gametest.ships.AirlockRooms.clear(level, floor);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** An Alarm Panel as a script sees it: quiet, sounded and silenced again, and why. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theAlarmPanelIsAPeripheral(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_743_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var panel = place(level, at, ModBlocks.ALARM_PANEL.get(), com.voidreclaimer.hull.AlarmPanelBlockEntity.class);
            var lua = new com.voidreclaimer.compat.cc.AlarmPanelPeripheral();
            for (String name : List.of("isSounding", "getReason", "sound", "silence")) {
                requireLuaFunction(helper, com.voidreclaimer.compat.cc.AlarmPanelPeripheral.class, name);
            }
            helper.assertTrue(!lua.isSounding(panel) && lua.getReason(panel) == null, "a new panel sounds, because of " + lua.getReason(panel));
            lua.sound(panel);
            helper.assertTrue(lua.isSounding(panel) && "called".equals(lua.getReason(panel)) && level.getSignal(at, net.minecraft.core.Direction.UP) == 15,
                    "sounded, its reason is " + lua.getReason(panel) + " and its signal " + level.getSignal(at, net.minecraft.core.Direction.UP));
            lua.silence(panel);
            helper.assertTrue(!lua.isSounding(panel) && level.getSignal(at, net.minecraft.core.Direction.UP) == 0, "silence() left it sounding");
            level.removeBlock(at, false);
            helper.succeed();
        });
    }

    /** A 2 x 2 Iris Hatch is one peripheral: its size, partway, a speed kept in range, and open and shut. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theIrisHatchIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_204, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (int x = 0; x < 2; x++) {
                for (int y = 0; y < 2; y++) {
                    level.setBlock(pos.offset(x, y, 0), ModBlocks.IRIS_HATCH.get().defaultBlockState(), 3);
                }
            }
            var peripheral = capability(level, pos.offset(1, 1, 0));
            helper.assertTrue(peripheral instanceof com.voidreclaimer.compat.cc.IrisHatchPeripheral && "void_reclaimer:iris_hatch".equals(peripheral.getType()),
                    "CC finds no iris peripheral: " + peripheral);
            for (String name : List.of("isOpen", "open", "close", "toggle", "isPowered", "getOpenness", "setOpenness", "isMoving", "getSpeed", "setSpeed", "getSize")) {
                requireLuaFunction(helper, com.voidreclaimer.compat.cc.IrisHatchPeripheral.class, name);
            }
            var lua = (com.voidreclaimer.compat.cc.IrisHatchPeripheral) peripheral;
            helper.assertTrue(lua.getSize().get("blocks").equals(4) && lua.getSize().get("width").equals(2) && lua.getSize().get("height").equals(2),
                    "a 2 x 2 iris reads its size: " + lua.getSize());
            helper.assertTrue(lua.setOpenness(0.5) && lua.isOpen() && lua.isMoving()
                    && !level.getBlockState(pos).getValue(com.voidreclaimer.hull.IrisHatchBlock.OPEN), "half open, a 2 x 2 iris's corners still catch");
            helper.assertTrue(lua.setSpeed(0.1) == com.voidreclaimer.hull.DoorGroups.SLOWEST_SPEED, "a speed out of range is kept in range: " + lua.getSpeed());
            helper.assertTrue(lua.open() && level.getBlockState(pos).getValue(com.voidreclaimer.hull.IrisHatchBlock.OPEN), "open() clears every segment");
            helper.assertTrue(lua.toggle() && !lua.isOpen(), "toggle() shuts it");
            for (int x = 0; x < 2; x++) {
                for (int y = 0; y < 2; y++) {
                    level.removeBlock(pos.offset(x, y, 0), false);
                }
            }
            helper.succeed();
        });
    }

    /**
     * A Hull Camera's peripheral: its id is the block's, its name is set and read and a name over 32 characters refused, its facing is
     * the block's, and its range starts at the config's default and is clamped to 1 and the config's limit.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theHullCameraIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_950, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.HullCameraPeripheral();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.HULL_CAMERA.get().defaultBlockState().setValue(com.voidreclaimer.shipcam.HullCameraBlock.FACING,
                    net.minecraft.core.Direction.WEST), 3);
            var camera = (com.voidreclaimer.shipcam.HullCameraBlockEntity) level.getBlockEntity(pos);
            requireMethods(helper, Lookup.of(level, pos), "Hull Camera", "getId", "getLabel", "setLabel", "getFacing", "getRange", "setRange");
            int id = lua.getId(camera);
            helper.assertTrue(id > 0 && id == camera.id(), "getId reads " + id + ", the camera holds " + camera.id());
            helper.assertTrue("west".equals(lua.getFacing(camera)), "getFacing reads " + lua.getFacing(camera) + " for a camera looking west");
            helper.assertTrue(lua.getLabel(camera) == null, "a new camera has no name: " + lua.getLabel(camera));
            try {
                helper.assertTrue(lua.setLabel(camera, "  Port bow  ") && "Port bow".equals(lua.getLabel(camera)), "setLabel names it: " + lua.getLabel(camera));
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("setLabel(\"Port bow\") was refused: " + e.getMessage());
            }
            try {
                lua.setLabel(camera, "x".repeat(com.voidreclaimer.control.BlockNames.MAX_LENGTH + 1));
                helper.fail("a name over " + com.voidreclaimer.control.BlockNames.MAX_LENGTH + " characters should be an error");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.assertTrue("Port bow".equals(lua.getLabel(camera)), "a refused name leaves the old one: " + lua.getLabel(camera));
            }
            int limit = com.voidreclaimer.Config.CAMERA_RANGE_LIMIT.get();
            helper.assertTrue(lua.getRange(camera) == com.voidreclaimer.Config.CAMERA_DEFAULT_RANGE.get(), "a new camera sees " + lua.getRange(camera) + " blocks, not the default");
            helper.assertTrue(lua.setRange(camera, 10) == 10 && lua.getRange(camera) == 10, "setRange(10) gives 10: " + lua.getRange(camera));
            helper.assertTrue(lua.setRange(camera, limit + 100) == limit && lua.getRange(camera) == limit, "setRange over the limit gives the limit " + limit + ": " + lua.getRange(camera));
            helper.assertTrue(lua.setRange(camera, 0) == 1 && lua.getRange(camera) == 1, "setRange(0) gives 1: " + lua.getRange(camera));
            helper.assertTrue(lua.getId(camera) == id, "the id stays " + id + ": " + lua.getId(camera));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A Hull Camera turned and zoomed from CC (cam-turn): each call keeps its numbers within 60 degrees each way and 1x to 4x and returns
     * what it took; the target goes out to a player near it in the camera's update, and a client's camera loading that update holds the
     * same turn; set back to its facing, the next update sets a client's back too; and the target is kept in the camera's saved data.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theHullCameraTurnsAndZoomsFromCCAndItsTargetIsSent(GameTestHelper helper) {
        BlockPos pos = new BlockPos(278_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.HullCameraPeripheral();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.HULL_CAMERA.get().defaultBlockState().setValue(com.voidreclaimer.shipcam.HullCameraBlock.FACING,
                    net.minecraft.core.Direction.NORTH), 3);
            var camera = (com.voidreclaimer.shipcam.HullCameraBlockEntity) level.getBlockEntity(pos);
            requireMethods(helper, Lookup.of(level, pos), "Hull Camera", "turn", "getTurn", "setZoom", "getZoom");
            helper.assertTrue(turnOf(lua.getTurn(camera)).equals(List.of(0.0, 0.0)) && lua.getZoom(camera) == 1.0,
                    "a new camera is turned " + turnOf(lua.getTurn(camera)) + " at zoom " + lua.getZoom(camera) + ", not straight at 1x");
            helper.assertTrue(turnOf(lua.turn(camera, 90, -100)).equals(List.of(60.0, -60.0)) && turnOf(lua.getTurn(camera)).equals(List.of(60.0, -60.0)),
                    "turn(90, -100) took " + turnOf(lua.getTurn(camera)) + ", not 60 and -60");
            helper.assertTrue(lua.setZoom(camera, 10) == 4.0 && lua.setZoom(camera, 0.25) == 1.0 && lua.setZoom(camera, 2.5) == 2.5 && lua.getZoom(camera) == 2.5,
                    "setZoom kept " + lua.getZoom(camera) + ", not within 1 to 4");
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 2.5);
            List<net.minecraft.nbt.CompoundTag> sent = TestPlayers.blockEntityUpdates(near, pos);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> {
                        sent.clear();
                        helper.assertTrue(turnOf(lua.turn(camera, 15, 10)).equals(List.of(15.0, 10.0)), "turn(15, 10) took " + turnOf(lua.getTurn(camera)));
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        helper.assertTrue(sent.size() == 1, "turning the camera sent " + sent.size() + " updates: " + sent);
                        var client = loaded(pos, camera.getBlockState(), sent.get(0), level);
                        helper.assertTrue(client.turnYaw() == 15f && client.turnPitch() == 10f && client.zoom() == 2.5f,
                                "a client's camera reads the update as " + client.turnYaw() + ", " + client.turnPitch() + " at " + client.zoom() + "x");
                        var saved = loaded(pos, camera.getBlockState(), camera.saveWithoutMetadata(level.registryAccess()), level);
                        helper.assertTrue(saved.turnYaw() == 15f && saved.turnPitch() == 10f && saved.zoom() == 2.5f,
                                "the saved camera loads turned " + saved.turnYaw() + ", " + saved.turnPitch() + " at " + saved.zoom() + "x");
                        sent.clear();
                        lua.turn(camera, 0, 0);
                        lua.setZoom(camera, 1);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        helper.assertTrue(!sent.isEmpty(), "setting the camera back sent no update");
                        var fresh = loaded(pos, camera.getBlockState(), sent.get(sent.size() - 1), level);
                        helper.assertTrue(fresh.turnYaw() == 0f && fresh.turnPitch() == 0f && fresh.zoom() == 1f,
                                "the update back to the facing reads " + fresh.turnYaw() + ", " + fresh.turnPitch() + " at " + fresh.zoom() + "x");
                        var turned = loaded(pos, camera.getBlockState(), camera.saveWithoutMetadata(level.registryAccess()), level);
                        turned.turn(20, 20);
                        // Read the way a client reads a later update (onDataPacket, which skips an empty tag), not loadWithComponents.
                        turned.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(camera), level.registryAccess());
                        helper.assertTrue(turned.turnYaw() == 0f && turned.turnPitch() == 0f, "a client's turned camera kept " + turned.turnYaw() + " after the update back");
                        TestPlayers.remove(near);
                        level.removeBlock(pos, false);
                        helper.succeed();
                    });
        });
    }

    /** A camera at {@code pos} with no level, as a client's is before its update, loaded from {@code tag}. */
    private static com.voidreclaimer.shipcam.HullCameraBlockEntity loaded(BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.nbt.CompoundTag tag, ServerLevel level) {
        var camera = new com.voidreclaimer.shipcam.HullCameraBlockEntity(pos, state);
        camera.loadWithComponents(tag, level.registryAccess());
        return camera;
    }

    /** A {@code turn} or {@code getTurn} result as two numbers. */
    private static List<Double> turnOf(dan200.computercraft.api.lua.MethodResult result) {
        Object[] values = result.getResult();
        return List.of(((Number) values[0]).doubleValue(), ((Number) values[1]).doubleValue());
    }

    /** Off any vessel a Registry Plate offers its functions, reads nil, and turns a name and a switch away. Aboard: {@code RegistryPlateGameTests}. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theRegistryPlateIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_837_200, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.RegistryPlatePeripheral();
            level.setBlock(pos, ModBlocks.REGISTRY_PLATE.get().defaultBlockState(), 3);
            var plate = (com.voidreclaimer.ship.identity.RegistryPlateBlockEntity) level.getBlockEntity(pos);
            requireMethods(helper, Lookup.of(level, pos), "Registry Plate", "getRegistryNumber", "getVesselName", "setVesselName", "getLogbook", "isTransponderOn", "setTransponder");
            boolean nothing = lua.getRegistryNumber(plate) == null && lua.getVesselName(plate) == null && lua.getLogbook(plate) == null && lua.isTransponderOn(plate) == null;
            boolean named = (null == refusal(() -> lua.setVesselName(plate, "Test Heron"))), tooLong = (null == refusal(() -> lua.setVesselName(plate, "x".repeat(200))));
            boolean switched = (null == refusal(() -> lua.setTransponder(plate, false)));
            level.removeBlock(pos, false);
            helper.assertTrue(nothing, "off any vessel it reads something");
            helper.assertTrue(!named && !tooLong && !switched, "off any vessel it was named: " + named + ", " + tooLong + ", or switched: " + switched);
            helper.succeed();
        });
    }

    /**
     * A Video Screen reads and sets its joined screen's feed (nil, 0 and below clear it), and lists the loaded cameras of its dimension
     * that have an id, with their names and places: never one of another dimension, never one with no id yet, and listing gives none.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theVideoScreenIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(277_050, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.VideoScreenPeripheral();
            BlockPos named = pos.west(2), unread = pos.west(4), overworld = helper.absolutePos(new BlockPos(1, 2, 1));
            for (BlockPos p : new BlockPos[] {pos, pos.east(), named, unread}) {
                level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            for (BlockPos p : new BlockPos[] {pos, pos.east()}) {
                var state = ModBlocks.VIDEO_SCREEN.get().defaultBlockState();
                level.setBlock(p, state, 3);
                state.getBlock().setPlacedBy(level, p, state, null, new net.minecraft.world.item.ItemStack(ModBlocks.VIDEO_SCREEN.get()));
            }
            var screen = (com.voidreclaimer.shipcam.VideoScreenBlockEntity) level.getBlockEntity(pos);
            var other = (com.voidreclaimer.shipcam.VideoScreenBlockEntity) level.getBlockEntity(pos.east());
            helper.assertTrue(screen.wide() == 2, "the two screens did not join: " + screen.wide() + " wide");
            requireMethods(helper, Lookup.of(level, pos), "Video Screen", "getFeed", "setFeed", "getCameras");
            helper.assertTrue(lua.getFeed(screen) == null, "a new screen's feed is " + lua.getFeed(screen) + ", not nil");
            lua.setFeed(screen, java.util.Optional.of(31));
            helper.assertTrue(Integer.valueOf(31).equals(lua.getFeed(other)) && other.feed() == 31, "setFeed(31) on one screen; the other screen of it reads " + lua.getFeed(other));
            lua.setFeed(other, java.util.Optional.empty());
            helper.assertTrue(lua.getFeed(screen) == null, "setFeed(nil) left " + lua.getFeed(screen));
            lua.setFeed(screen, java.util.Optional.of(31));
            lua.setFeed(screen, java.util.Optional.of(0));
            helper.assertTrue(lua.getFeed(other) == null, "setFeed(0) left " + lua.getFeed(other));

            level.setBlock(named, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            var camera = (com.voidreclaimer.shipcam.HullCameraBlockEntity) level.getBlockEntity(named);
            int id = camera.id();
            helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(camera, "Aft", null), "the camera took no name");
            level.setBlock(unread, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            var noId = (com.voidreclaimer.shipcam.HullCameraBlockEntity) level.getBlockEntity(unread);
            helper.getLevel().setBlock(overworld, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            int elsewhere = ((com.voidreclaimer.shipcam.HullCameraBlockEntity) helper.getLevel().getBlockEntity(overworld)).id();
            // A block entity set this tick is loaded (onLoad, which lists a camera) at the level's next tick, as NeoForge adds it.
            helper.runAfterDelay(2, () -> {
                try {
                    java.util.List<java.util.Map<String, Object>> cameras = lua.getCameras(screen);
                    java.util.Map<String, Object> row = cameras.stream().filter(c -> Integer.valueOf(id).equals(c.get("id"))).findFirst().orElse(null);
                    helper.assertTrue(row != null, "camera " + id + " is not listed: " + cameras);
                    helper.assertTrue("Aft".equals(row.get("label")) && Integer.valueOf(named.getX()).equals(row.get("x"))
                            && Integer.valueOf(named.getY()).equals(row.get("y")) && Integer.valueOf(named.getZ()).equals(row.get("z")),
                            "camera " + id + " at " + named + " named Aft is listed as " + row);
                    helper.assertTrue(cameras.stream().noneMatch(c -> Integer.valueOf(elsewhere).equals(c.get("id"))), "camera " + elsewhere + " in the overworld is listed: " + cameras);
                    helper.assertTrue(noId.existingId() == com.voidreclaimer.shipcam.CameraRules.NO_ID, "listing gave the camera set by a command id " + noId.existingId());
                    helper.assertTrue(cameras.stream().allMatch(c -> c.get("id") instanceof Integer n && n > 0), "a camera with no id is listed: " + cameras);
                    for (int i = 1; i < cameras.size(); i++) {
                        helper.assertTrue((Integer) cameras.get(i - 1).get("id") <= (Integer) cameras.get(i).get("id"), "the cameras are not listed by id: " + cameras);
                    }
                    level.removeBlock(named, false);
                    helper.assertTrue(lua.getCameras(screen).stream().noneMatch(c -> Integer.valueOf(id).equals(c.get("id"))), "a broken camera is still listed");
                } finally {
                    for (BlockPos p : new BlockPos[] {pos, pos.east(), named, unread}) {
                        level.removeBlock(p, false);
                    }
                    helper.getLevel().removeBlock(overworld, false);
                }
                helper.succeed();
            });
        });
    }

    /** A ship light reads its power and state, and a script switches it off and on. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theShipLightIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_176, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.ShipLightPeripheral();
            var light = place(level, pos, ModBlocks.HULL_LAMP.get(), com.voidreclaimer.hull.ShipLightBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Ship light", "isLit", "isOn", "setOn", "isHeldByRedstone", "getEnergy", "getEnergyCapacity", "getEnergyUse", "getColor", "setColor", "isFlashing", "setFlashing");
            helper.assertTrue(!lua.isLit(light) && lua.isOn(light) && !lua.isHeldByRedstone(light) && lua.getEnergy(light) == 0, "a new light reads dark, on and empty");
            helper.assertTrue("white".equals(lua.getColor(light)), "a new light reads white: " + lua.getColor(light));
            try {
                lua.setColor(light, " Light_Blue ");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("setColor(\" Light_Blue \") should dye it, whatever its case and spaces: " + e.getMessage());
            }
            helper.assertTrue("light_blue".equals(lua.getColor(light)) && level.getBlockState(pos).getValue(com.voidreclaimer.hull.ShipLightBlock.COLOR)
                    == net.minecraft.world.item.DyeColor.LIGHT_BLUE, "setColor dyes the block, and getColor reads it: " + lua.getColor(light));
            try {
                lua.setColor(light, "plaid");
                helper.fail("setColor(\"plaid\") should say it is no colour");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.assertTrue(e.getMessage().contains("plaid") && e.getMessage().contains("light_blue"), "the error names the colour and lists the dyes: " + e.getMessage());
            }
            helper.assertTrue("light_blue".equals(lua.getColor(light)), "a name that is no colour leaves it as it was");
            helper.assertTrue(lua.getEnergyCapacity(light) == com.voidreclaimer.Config.SHIP_LIGHT_FE_BUFFER.get()
                    && lua.getEnergyUse(light) == com.voidreclaimer.Config.SHIP_LIGHT_FE_PER_TICK.get(), "buffer and use: " + lua.getEnergyCapacity(light) + ", " + lua.getEnergyUse(light));
            try {
                lua.setFlashing(light, true);
                helper.fail("setFlashing should say a Hull Lamp can't flash");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.assertTrue(e.getMessage().contains("Nav Light") && !lua.isFlashing(light), "the error names the light that can: " + e.getMessage());
            }
            var nav = place(level, pos.above(2), ModBlocks.NAV_LIGHT.get(), com.voidreclaimer.hull.ShipLightBlockEntity.class);
            for (boolean flashing : new boolean[] {true, false}) {
                try {
                    lua.setFlashing(nav, flashing);
                } catch (dan200.computercraft.api.lua.LuaException e) {
                    helper.fail("a Nav Light should take setFlashing(" + flashing + "): " + e.getMessage());
                }
                helper.assertTrue(lua.isFlashing(nav) == flashing && level.getBlockState(pos.above(2)).getValue(com.voidreclaimer.hull.NavLightBlock.FLASHING) == flashing,
                        "setFlashing(" + flashing + ") left it " + level.getBlockState(pos.above(2)));
            }
            level.removeBlock(pos.above(2), false);
            light.energy().receiveEnergy(200, false);
            helper.assertTrue(lua.getEnergy(light) == 200, "its energy reads " + lua.getEnergy(light));
            helper.runAfterDelay(com.voidreclaimer.hull.LightPower.STEP + 1, () -> {
                helper.assertTrue(lua.isLit(light), "with power it reads lit");
                lua.setOn(light, false);
                helper.assertTrue(!lua.isOn(light) && !lua.isLit(light), "setOn(false) switches it off");
                lua.setOn(light, true);
                helper.runAfterDelay(com.voidreclaimer.hull.LightPower.STEP + 1, () -> {
                    helper.assertTrue(lua.isOn(light) && lua.isLit(light), "setOn(true) lights it again");
                    level.removeBlock(pos, false);
                    helper.succeed();
                });
            });
        });
    }

    /** A Carved Block says how many pieces it has of each block, logs lying either way together. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theCarvedBlockIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_772_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.CarvedBlockPeripheral();
            var carved = place(level, pos, ModBlocks.CARVED_BLOCK.get(), com.voidreclaimer.hull.CarvedBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Carved Block", "getPieces");
            helper.assertTrue(lua.getPieces(carved).isEmpty(), "with no pieces it says " + lua.getPieces(carved));
            var log = net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState();
            carved.carve(com.voidreclaimer.hull.Carving.full(net.minecraft.core.Direction.Axis.Z, log).with(i -> i < 20, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())
                    .with(i -> i > 120, log.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.X)));
            helper.assertTrue(java.util.Map.of("minecraft:stone", 20, "minecraft:oak_log", 108).equals(lua.getPieces(carved)), "it says " + lua.getPieces(carved));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A Cover Frame says which block it looks like, and nil while it is bare. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theCoverFrameIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_761_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.CoverFramePeripheral();
            var frame = place(level, pos, ModBlocks.COVER_FRAMES.get("cover_frame").block().get(), com.voidreclaimer.hull.CoverFrameBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Cover Frame", "getCover");
            helper.assertTrue(lua.getCover(frame) == null, "a bare frame looks like " + lua.getCover(frame));
            frame.cover(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE));
            helper.assertTrue("minecraft:stone".equals(lua.getCover(frame)), "a frame in stone looks like " + lua.getCover(frame));
            frame.clearContent();
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A Marking says what it shows and its colour, and a computer can change neither: a turtle does ({@code CCRealTurtleGameTests}). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theMarkingIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_627_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.MarkingPeripheral();
            var marking = place(level, pos, ModBlocks.MARKING.get(), com.voidreclaimer.hull.MarkingBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Marking", "getMarking", "getMarkings", "getColor");
            helper.assertTrue(java.util.Arrays.stream(lua.getClass().getMethods()).noneMatch(method -> method.getName().startsWith("set")), "a computer can change a marking");
            helper.assertTrue("line".equals(lua.getMarking(marking)) && "white".equals(lua.getColor(marking)), "a new one is a " + lua.getColor(marking) + " " + lua.getMarking(marking));
            marking.show(com.voidreclaimer.hull.Marking.of(level.registryAccess(), "a"));
            marking.dye(net.minecraft.world.item.DyeColor.LIME);
            helper.assertTrue("a".equals(lua.getMarking(marking)) && "lime".equals(lua.getColor(marking)), "made a lime a: " + lua.getColor(marking) + " " + lua.getMarking(marking));
            helper.assertTrue(lua.getMarkings(marking).size() == com.voidreclaimer.hull.Marking.all(level.registryAccess()).size(), "it lists " + lua.getMarkings(marking));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A stenciled plate's painted sides are read one at a time, and a bare side reads nil; nothing changes them, for that is a turtle's work. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theStenciledPlateIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_891_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.StenciledPlatePeripheral();
            var plate = place(level, pos, ModBlocks.HULL.get("hull_plating").stenciled().get(), com.voidreclaimer.hull.StenciledPlateBlockEntity.class);
            com.voidreclaimer.hull.StenciledPlateBlock.paint(level, pos, Direction.UP, com.voidreclaimer.hull.Marking.BUILT_IN.get("hazard_stripes"), Direction.NORTH);
            com.voidreclaimer.hull.StenciledPlateBlock.paint(level, pos, Direction.EAST, com.voidreclaimer.hull.Marking.BUILT_IN.get("a"), Direction.NORTH);
            requireMethods(helper, Lookup.of(level, pos), "Stenciled plate", "getSides", "getMarking", "getMarkings", "getColor");
            try {
                helper.assertTrue(lua.getSides(plate).equals(List.of("up", "east")), "its painted sides are " + lua.getSides(plate));
                helper.assertTrue("a".equals(lua.getMarking(plate, "East")) && "white".equals(lua.getColor(plate, "east")), "the east side reads " + lua.getColor(plate, "east") + " " + lua.getMarking(plate, "east"));
                helper.assertTrue("hazard_stripes".equals(lua.getMarking(plate, "up")) && "yellow".equals(lua.getColor(plate, "up")), "the upper side reads " + lua.getColor(plate, "up") + " " + lua.getMarking(plate, "up"));
                helper.assertTrue(lua.getMarking(plate, "down") == null && lua.getColor(plate, "down") == null, "a bare side reads " + lua.getMarking(plate, "down"));
                helper.assertTrue(lua.getMarkings(plate).equals(com.voidreclaimer.hull.Marking.names(level.registryAccess())), "it lists " + lua.getMarkings(plate));
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("refused: " + e.getMessage());
            }
            try {
                lua.getMarking(plate, "left");
                helper.fail("it read a side called left");
            } catch (dan200.computercraft.api.lua.LuaException expected) {
                helper.assertTrue(expected.getMessage().contains("unknown side"), "it said " + expected.getMessage());
            }
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A wired hull plate reads its power. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theWiredHullPlateIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.WiredPlatePeripheral();
            var plate = place(level, pos, ModBlocks.WIRED_HULL_PLATE.get(), com.voidreclaimer.hull.WiredPlateBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Wired hull plate", "getEnergy", "getEnergyCapacity", "getEnergyPerStep");
            helper.assertTrue(lua.getEnergy(plate) == 0, "a new plate reads empty");
            plate.energy().receiveEnergy(300, false);
            helper.assertTrue(lua.getEnergy(plate) == 300, "its energy reads " + lua.getEnergy(plate));
            helper.assertTrue(lua.getEnergyCapacity(plate) == com.voidreclaimer.Config.WIRED_PLATE_FE_BUFFER.get()
                    && lua.getEnergyPerStep(plate) == com.voidreclaimer.Config.WIRED_PLATE_FE_PER_STEP.get(), "buffer and step: " + lua.getEnergyCapacity(plate) + ", " + lua.getEnergyPerStep(plate));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A Hull Battery reads its power, its size and its rate. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theHullBatteryIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_370, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.HullBatteryPeripheral();
            var battery = place(level, pos, ModBlocks.HULL_BATTERY.get(), com.voidreclaimer.hull.HullBatteryBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Hull battery", "getEnergy", "getEnergyCapacity", "getTransferRate");
            helper.assertTrue(lua.getEnergy(battery) == 0, "a new battery reads empty");
            battery.energy().receiveEnergy(300, false);
            helper.assertTrue(lua.getEnergy(battery) == 300, "its energy reads " + lua.getEnergy(battery));
            helper.assertTrue(lua.getEnergyCapacity(battery) == com.voidreclaimer.Config.HULL_BATTERY_FE_CAPACITY.get()
                    && lua.getTransferRate(battery) == com.voidreclaimer.Config.HULL_BATTERY_FE_PER_TICK.get(), "capacity and rate: " + lua.getEnergyCapacity(battery) + ", " + lua.getTransferRate(battery));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A Jump Drive reads its charge, its size, its rate and the pool of the drives that jump with it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theJumpDriveIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_250, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.JumpDrivePeripheral();
            var drive = place(level, pos, ModBlocks.JUMP_DRIVE.get(), com.voidreclaimer.ship.jump.JumpDriveBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Jump drive", "getEnergy", "getEnergyCapacity", "getChargeRate", "getVesselEnergy",
                    "getVesselCapacity", "getDrives", "getPlaces", "canJump", "jump", "cancel", "getSpool", "listen", "stopListening");
            helper.assertTrue(lua.getEnergy(drive) == 0, "a new drive reads charged");
            drive.energy().receiveEnergy(150, false);
            helper.assertTrue(lua.getEnergy(drive) == 150 && lua.getVesselEnergy(drive) == 150 && lua.getDrives(drive) == 1,
                    "its charge reads " + lua.getEnergy(drive) + ", its pool " + lua.getVesselEnergy(drive) + " in " + lua.getDrives(drive));
            helper.assertTrue(lua.getEnergyCapacity(drive) == com.voidreclaimer.Config.JUMP_BUFFER.get()
                    && lua.getVesselCapacity(drive) == com.voidreclaimer.Config.JUMP_BUFFER.get()
                    && lua.getChargeRate(drive) == com.voidreclaimer.Config.JUMP_CHARGE_RATE.get(), "capacity and rate: " + lua.getEnergyCapacity(drive) + ", " + lua.getChargeRate(drive));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A Matter Extractor reads whether its casing is formed and the energy it holds, and CC's own inventory functions reach its output
     * (asked of the peripheral a computer really gets, {@link Lookup#whole}).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theMatterExtractorIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_860, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.MatterExtractorPeripheral();
            var extractor = place(level, pos, ModBlocks.MATTER_EXTRACTOR.get(), com.voidreclaimer.blackhole.MatterExtractorBlockEntity.class);
            requireMethods(helper, Lookup.whole(level, pos), "Matter extractor", "isFormed", "getEnergy", "getEnergyCapacity", "getStanding", "getShare",
                    "getRate", "getSharing", "getWhyNot", "getDust", "getDustCapacity", "getWaiting", "list", "pushItems");
            helper.assertTrue(!lua.isFormed(extractor) && lua.getEnergy(extractor) == 0, "a new extractor reads formed or charged");
            helper.assertTrue(lua.getStanding(extractor) == null && "not_formed".equals(lua.getWhyNot(extractor)) && lua.getShare(extractor) == 0.0
                    && lua.getRate(extractor) == 0.0 && lua.getSharing(extractor) == 0,
                    "a new extractor reads standing " + lua.getStanding(extractor) + ", stopped by " + lua.getWhyNot(extractor));
            int taken = extractor.energy().receiveEnergy(1_500, false);
            helper.assertTrue(taken == 1_500 && lua.getEnergy(extractor) == 1_500 && extractor.energy().extractEnergy(100, false) == 0,
                    "it took " + taken + " and reads " + lua.getEnergy(extractor));
            helper.assertTrue(lua.getEnergyCapacity(extractor) == com.voidreclaimer.Config.BLACK_HOLE_EXTRACTOR_BUFFER.get(),
                    "its capacity reads " + lua.getEnergyCapacity(extractor));
            extractor.energy().receiveEnergy(Integer.MAX_VALUE, false);
            helper.assertTrue(lua.getEnergy(extractor) == lua.getEnergyCapacity(extractor), "it filled past its buffer: " + lua.getEnergy(extractor));
            boolean given = extractor.dustSource().give(java.util.Map.of(com.voidreclaimer.dust.DustKinds.METALLIC, 12.5f), false);
            helper.assertTrue(given && lua.getDust(extractor).equals(java.util.Map.of(com.voidreclaimer.dust.DustKinds.METALLIC.toString(), 12.5))
                    && lua.getDustCapacity(extractor) == com.voidreclaimer.dust.DustTankBlockEntity.capacity() && lua.getWaiting(extractor) == 0,
                    "its dust reads " + lua.getDust(extractor) + " of " + lua.getDustCapacity(extractor) + ", waiting " + lua.getWaiting(extractor));
            extractor.clearContent();
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A wired conduit is the plate's block entity, so it is the same peripheral: it reads its power as a plate does. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theWiredConduitIsAPeripheralToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_340, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.WiredPlatePeripheral();
            var conduit = place(level, pos, ModBlocks.WIRED_CONDUIT.get(), com.voidreclaimer.hull.WiredPlateBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Wired conduit", "getEnergy", "getEnergyCapacity", "getEnergyPerStep");
            conduit.energy().receiveEnergy(120, false);
            helper.assertTrue(lua.getEnergy(conduit) == 120, "its energy reads " + lua.getEnergy(conduit));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** The Fabricator reads its queue and its output; a job queued by a player shows with its recipe and progress. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theFabricatorIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(270_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Fabricator", "getJobs", "getQueueLimit", "getOutput", "cancel", "isWaitingForRoom", "getEnergy", "getEnergyCapacity", "isPowered");
            fabricator.energy().receiveEnergy(300, false);
            helper.assertTrue(lua.getEnergy(fabricator) == 300 && lua.getEnergyCapacity(fabricator) == com.voidreclaimer.Config.FABRICATOR_FE_BUFFER.get() && !lua.isPowered(fabricator),
                    "the Fabricator's energy reads " + lua.getEnergy(fabricator) + "/" + lua.getEnergyCapacity(fabricator) + ", powered " + lua.isPowered(fabricator));
            helper.assertTrue(lua.getJobs(fabricator).isEmpty() && lua.getOutput(fabricator).isEmpty() && Arrays.asList(lua.isWaitingForRoom(fabricator).getResult()).equals(List.of(false)), "a fresh Fabricator reads as busy");
            helper.assertTrue(lua.getQueueLimit(fabricator) == com.voidreclaimer.Config.FABRICATOR_QUEUE.get(), "the queue limit reads " + lua.getQueueLimit(fabricator));
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 2));
            var result = com.voidreclaimer.fabricator.Fabricator.queue(player, fabricator, net.minecraft.resources.ResourceLocation.withDefaultNamespace("stick"));
            helper.assertTrue(result == com.voidreclaimer.fabricator.FabricatorRules.Result.QUEUED, "the stick job was not queued: " + result);
            var jobs = lua.getJobs(fabricator);
            helper.assertTrue(jobs.size() == 1 && "minecraft:stick".equals(jobs.get(0).get("recipe")) && "minecraft:stick".equals(jobs.get(0).get("name"))
                    && Integer.valueOf(4).equals(jobs.get(0).get("count")) && Double.valueOf(0.0).equals(jobs.get(0).get("progress")), "the jobs read " + jobs);
            fabricator.output().setStackInSlot(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 5));
            var output = lua.getOutput(fabricator);
            helper.assertTrue(output.size() == 1 && output.containsKey(3) && Integer.valueOf(5).equals(output.get(3).get("count")), "the output reads " + output);
            // A computer's cancel puts the job's items into the output, and refuses when they wouldn't fit.
            try {
                helper.assertTrue(lua.cancel(fabricator, 1) && lua.getJobs(fabricator).isEmpty(), "Lua could not cancel the job");
                int planks = fabricator.output().getStackInSlot(0).is(net.minecraft.world.item.Items.OAK_PLANKS) ? fabricator.output().getStackInSlot(0).getCount() : 0;
                helper.assertTrue(planks == 2, "the cancel put " + planks + " planks in the output, want 2: " + lua.getOutput(fabricator));
                boolean threw = false;
                try {
                    lua.cancel(fabricator, 1);
                } catch (LuaException e) {
                    threw = true;
                }
                helper.assertTrue(threw, "cancelling a job that isn't there did not raise a Lua error");
                player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 2));
                com.voidreclaimer.fabricator.Fabricator.queue(player, fabricator, net.minecraft.resources.ResourceLocation.withDefaultNamespace("stick"));
                for (int slot = 0; slot < com.voidreclaimer.fabricator.FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                    fabricator.output().setStackInSlot(slot, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
                }
                helper.assertTrue(!lua.cancel(fabricator, 1) && lua.getJobs(fabricator).size() == 1, "a cancel into a full output went through");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            for (int slot = 0; slot < com.voidreclaimer.fabricator.FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                fabricator.output().setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
            }
            TestPlayers.remove(player);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(3)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /**
     * A computer queues Fabricator jobs from the storage touching it (step 3): {@code getStorage} lists it, {@code getMissing} says what is
     * short, {@code canCraft} and {@code craft} answer with the same reasons, a craft pays from the chest and queues a job with no owner,
     * and what only a body has (dust, a milestone, a learned recipe) is refused.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aComputerCraftsFromTheStorageTouchingAFabricator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Fabricator", "craft", "canCraft", "getMissing", "getStorage");
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(pos.east());
            chest.clearContent();
            try {
                helper.assertTrue(lua.getStorage(fabricator).isEmpty(), "an empty chest reads as " + lua.getStorage(fabricator));
                var none = lua.canCraft(fabricator, "minecraft:stick").getResult();
                helper.assertTrue(none.length == 2 && Boolean.FALSE.equals(none[0]) && "missing_items".equals(none[1]), "canCraft with nothing: " + java.util.Arrays.toString(none));
                var lacking = lua.getMissing(fabricator, "minecraft:stick");
                helper.assertTrue(lacking.size() == 1 && Integer.valueOf(2).equals(lacking.get(0).get("count"))
                                && lacking.get(0).get("accepts") instanceof java.util.List<?> accepts && accepts.contains("minecraft:oak_planks"),
                        "getMissing with nothing: " + lacking);
                helper.assertTrue(lua.getMissing(fabricator, "minecraft:no_such_recipe").isEmpty(), "getMissing of no recipe is not empty");
                var nope = lua.craft(fabricator, "minecraft:no_such_recipe", java.util.Optional.empty()).getResult();
                helper.assertTrue(nope.length == 2 && Integer.valueOf(0).equals(nope[0]) && "not_a_recipe".equals(nope[1]), "craft of no recipe: " + java.util.Arrays.toString(nope));
                chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 5));
                var stored = lua.getStorage(fabricator);
                helper.assertTrue(stored.size() == 1 && "minecraft:oak_planks".equals(stored.get(0).get("name")) && Integer.valueOf(5).equals(stored.get(0).get("count")), "getStorage: " + stored);
                helper.assertTrue(Boolean.TRUE.equals(lua.canCraft(fabricator, "stick").getResult()[0]) && lua.getMissing(fabricator, "minecraft:stick").isEmpty(),
                        "canCraft or getMissing disagree with five planks in the chest");
                helper.assertTrue(chest.getItem(0).getCount() == 5 && lua.getJobs(fabricator).isEmpty(), "canCraft or getMissing paid something");
                var two = lua.craft(fabricator, "minecraft:stick", java.util.Optional.of(2)).getResult();
                helper.assertTrue(two.length == 1 && Integer.valueOf(2).equals(two[0]) && chest.getItem(0).getCount() == 1 && lua.getJobs(fabricator).size() == 2,
                        "craft two: " + java.util.Arrays.toString(two) + ", planks left " + chest.getItem(0).getCount() + ", jobs " + lua.getJobs(fabricator).size());
                helper.assertTrue(fabricator.jobs().stream().allMatch(job -> job.owner().isEmpty()), "a computer's job has an owner");
                var more = lua.craft(fabricator, "minecraft:stick", java.util.Optional.of(3)).getResult();
                helper.assertTrue(more.length == 2 && Integer.valueOf(0).equals(more[0]) && "missing_items".equals(more[1]) && chest.getItem(0).getCount() == 1,
                        "craft with one plank left: " + java.util.Arrays.toString(more));
                // What only a body has: dust, a milestone, and in a world that limits crafting, a learned recipe.
                chest.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 8));
                helper.assertTrue("missing_dust".equals(lua.canCraft(fabricator, "void_reclaimer_test:fabricator/dusty").getResult()[1]), "a recipe that takes dust");
                helper.assertTrue("locked".equals(lua.canCraft(fabricator, "void_reclaimer_test:fabricator/locked").getResult()[1]), "a recipe behind a milestone");
                var free = lua.craft(fabricator, "void_reclaimer_test:fabricator/free", java.util.Optional.empty()).getResult();
                helper.assertTrue(free.length == 1 && Integer.valueOf(1).equals(free[0]) && chest.getItem(1).getCount() == 7 && lua.getJobs(fabricator).size() == 3,
                        "one of the Fabricator's own recipes with no dust: " + java.util.Arrays.toString(free) + ", iron left " + chest.getItem(1).getCount());
                var limited = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_LIMITED_CRAFTING);
                boolean was = limited.get();
                chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 5));
                Object[] learned;
                try {
                    limited.set(true, level.getServer());
                    learned = lua.canCraft(fabricator, "minecraft:stick").getResult();
                } finally {
                    limited.set(was, level.getServer());
                }
                helper.assertTrue(learned.length == 2 && "locked".equals(learned[1]), "a world limiting crafting: " + java.util.Arrays.toString(learned));
                // Addons are asked about a computer's job, with NeoForge's fake player: one that vetoes or adds to a player's job does so here.
                var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
                int before = lua.getJobs(fabricator).size();
                Object[] vetoed;
                fake.addTag(TestEventListeners.NO_FABRICATING);
                try {
                    vetoed = lua.craft(fabricator, "minecraft:stick", java.util.Optional.empty()).getResult();
                } finally {
                    fake.removeTag(TestEventListeners.NO_FABRICATING);
                }
                helper.assertTrue(vetoed.length == 2 && Integer.valueOf(0).equals(vetoed[0]) && "refused".equals(vetoed[1]) && chest.getItem(0).getCount() == 5
                        && lua.getJobs(fabricator).size() == before, "an addon vetoing a computer's job: " + java.util.Arrays.toString(vetoed) + ", planks " + chest.getItem(0).getCount());
                fake.addTag(TestEventListeners.FABRICATOR_BONUS);
                try {
                    lua.craft(fabricator, "minecraft:stick", java.util.Optional.empty());
                } finally {
                    fake.removeTag(TestEventListeners.FABRICATOR_BONUS);
                }
                var queuedLast = fabricator.jobs().get(fabricator.jobs().size() - 1);
                helper.assertTrue(fabricator.jobs().size() == before + 1 && queuedLast.results().stream().anyMatch(stack -> stack.is(net.minecraft.world.item.Items.DIAMOND)),
                        "an addon adding to a computer's job: " + queuedLast.results());
                chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 64));
                for (int i = 0; i < com.voidreclaimer.Config.FABRICATOR_QUEUE.get(); i++) {
                    lua.craft(fabricator, "minecraft:stick", java.util.Optional.empty());
                }
                var full = lua.canCraft(fabricator, "minecraft:stick").getResult();
                helper.assertTrue(full.length == 2 && "queue_full".equals(full[1]), "a full queue: " + java.util.Arrays.toString(full));
                boolean threw = false;
                try {
                    lua.craft(fabricator, "minecraft:stick", java.util.Optional.of(0));
                } catch (LuaException e) {
                    threw = true;
                }
                helper.assertTrue(threw, "a count of 0 did not raise a Lua error");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            level.removeBlock(pos.east(), false);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /**
     * A computer gives a Fabricator standing orders (step 3, auto-crafting): {@code setStock}, {@code getStock} and {@code clearStock}.
     * A bad recipe or amount raises an error, a full list answers {@code too_many}, and {@code getStock} says how each order stands.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "fabricator_orders_queue_size")
    public static void aComputerGivesAFabricatorStandingOrders(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Fabricator", "setStock", "getStock", "clearStock");
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(pos.east());
            chest.clearContent();
            try {
                helper.assertTrue(stockOf(lua, fabricator).isEmpty(), "a new Fabricator has orders: " + stockOf(lua, fabricator));
                var set = lua.setStock(fabricator, "stick", 4).getResult();
                helper.assertTrue(set.length == 1 && Boolean.TRUE.equals(set[0]) && fabricator.orders().size() == 1
                        && fabricator.orders().get(0).recipe().toString().equals("minecraft:stick"), "setStock: " + java.util.Arrays.toString(set) + ", orders " + fabricator.orders());
                var none = stockOf(lua, fabricator);
                helper.assertTrue(none.size() == 1 && "minecraft:stick".equals(none.get(0).get("recipe")) && "minecraft:stick".equals(none.get(0).get("name"))
                                && Integer.valueOf(4).equals(none.get(0).get("keep")) && Integer.valueOf(0).equals(none.get(0).get("held")) && "missing_items".equals(none.get(0).get("status")),
                        "getStock with an empty chest: " + none);
                chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 4));
                helper.assertTrue("ready".equals(stockOf(lua, fabricator).get(0).get("status")), "getStock with planks: " + stockOf(lua, fabricator));
                chest.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 6));
                var stocked = stockOf(lua, fabricator).get(0);
                helper.assertTrue("stocked".equals(stocked.get("status")) && Integer.valueOf(6).equals(stocked.get("held")), "getStock with six sticks: " + stocked);
                helper.assertTrue(lua.craft(fabricator, "stick", java.util.Optional.empty()).getResult().length == 1 && fabricator.jobs().size() == 1 && chest.getItem(0).getCount() == 2,
                        "getStock or setStock paid something, or craft did not");
                helper.assertTrue(lua.getStock(fabricator).getResult().length == 2 && Integer.valueOf(0).equals(lua.getStock(fabricator).getResult()[1]),
                        "getStock should answer the orders and then how many it can't read: " + java.util.Arrays.toString(lua.getStock(fabricator).getResult()));
                helper.assertTrue(lua.getJobs(fabricator).size() == 1, "jobs: " + lua.getJobs(fabricator));
                // Two jobs of one order are all it may have waiting, and then it says it is making them.
                fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(net.minecraft.resources.ResourceLocation.parse("minecraft:stick"), 100), 16);
                chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 8));
                helper.assertTrue(Integer.valueOf(1).equals(lua.craft(fabricator, "stick", java.util.Optional.empty()).getResult()[0]) && fabricator.jobs().size() == 2
                        && "making".equals(stockOf(lua, fabricator).get(0).get("status")), "two jobs for one order: " + stockOf(lua, fabricator));
                // Orders may fill the whole queue: with two jobs in it, a short order for something else is ready when the queue has a third
                // place and is told the queue is full when it has two (it was told so one place early, the last being kept for a player).
                int queueWas = com.voidreclaimer.Config.FABRICATOR_QUEUE.get();
                fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(net.minecraft.resources.ResourceLocation.parse("minecraft:oak_slab"), 100), 16);
                try {
                    com.voidreclaimer.Config.FABRICATOR_QUEUE.set(3);
                    var roomFor = stockOf(lua, fabricator).stream().filter(entry -> "minecraft:oak_slab".equals(entry.get("recipe"))).findFirst().orElse(null);
                    com.voidreclaimer.Config.FABRICATOR_QUEUE.set(2);
                    var noRoomFor = stockOf(lua, fabricator).stream().filter(entry -> "minecraft:oak_slab".equals(entry.get("recipe"))).findFirst().orElse(null);
                    helper.assertTrue(roomFor != null && "ready".equals(roomFor.get("status")) && noRoomFor != null && "queue_full".equals(noRoomFor.get("status")),
                            "an order with a place left in the queue and one with none: " + roomFor + ", " + noRoomFor);
                } finally {
                    com.voidreclaimer.Config.FABRICATOR_QUEUE.set(queueWas);
                }
                fabricator.clearOrder(net.minecraft.resources.ResourceLocation.parse("minecraft:oak_slab"));
                // Replacing, errors, and the most there may be.
                lua.setStock(fabricator, "minecraft:stick", 9);
                helper.assertTrue(fabricator.orders().size() == 1 && fabricator.orders().get(0).keep() == 9, "an order for the same recipe should replace: " + fabricator.orders());
                for (int keep : new int[] {0, -3, com.voidreclaimer.fabricator.StockOrder.MAX_KEEP + 1}) {
                    boolean threw = false;
                    try {
                        lua.setStock(fabricator, "stick", keep);
                    } catch (LuaException e) {
                        threw = true;
                    }
                    helper.assertTrue(threw, "setStock with an amount of " + keep + " did not raise an error");
                }
                boolean threw = false;
                try {
                    lua.setStock(fabricator, "minecraft:no_such_recipe", 1);
                } catch (LuaException e) {
                    threw = true;
                }
                helper.assertTrue(threw && fabricator.orders().size() == 1, "setStock of no recipe did not raise an error");
                var recipes = com.voidreclaimer.fabricator.Fabricator.recipes(level).stream().map(holder -> holder.id().toString()).filter(id -> !id.equals("minecraft:stick")).limit(20).toList();
                int most = com.voidreclaimer.Config.FABRICATOR_STOCK_ORDERS.get();
                helper.assertTrue(recipes.size() >= most, "the test needs " + most + " other recipes, found " + recipes.size());
                for (int i = 0; i < most - 1; i++) {
                    helper.assertTrue(Boolean.TRUE.equals(lua.setStock(fabricator, recipes.get(i), 1).getResult()[0]), "order " + (i + 2) + " of " + most + " refused");
                }
                var full = lua.setStock(fabricator, recipes.get(most - 1), 1).getResult();
                helper.assertTrue(full.length == 2 && Boolean.FALSE.equals(full[0]) && "too_many".equals(full[1]) && fabricator.orders().size() == most, "setStock past the most: " + java.util.Arrays.toString(full));
                helper.assertTrue(Boolean.TRUE.equals(lua.setStock(fabricator, "stick", 2).getResult()[0]), "replacing an order when the list is full");
                helper.assertTrue(lua.clearStock(fabricator, "minecraft:stick") && !lua.clearStock(fabricator, "stick") && fabricator.orders().size() == most - 1,
                        "clearStock should say true once, then false");
                // A recipe that is gone stays in the list and says so.
                fabricator.setOrder(new com.voidreclaimer.fabricator.StockOrder(net.minecraft.resources.ResourceLocation.parse("minecraft:no_such_recipe"), 5), most + 1);
                var gone = stockOf(lua, fabricator).stream().filter(entry -> "minecraft:no_such_recipe".equals(entry.get("recipe"))).findFirst().orElse(null);
                helper.assertTrue(gone != null && "not_a_recipe".equals(gone.get("status")) && "minecraft:air".equals(gone.get("name")), "an order for a recipe that is gone: " + gone);
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            level.removeBlock(pos.east(), false);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    /** What {@code getStock} answers first: the list of how each order stands. */
    @SuppressWarnings("unchecked")
    private static List<java.util.Map<String, Object>> stockOf(com.voidreclaimer.compat.cc.FabricatorPeripheral lua, com.voidreclaimer.fabricator.FabricatorBlockEntity fabricator) {
        return (List<java.util.Map<String, Object>>) lua.getStock(fabricator).getResult()[0];
    }

    /**
     * Orders a Fabricator can't read are kept as saved and counted against the most there may be, whatever the tag was, until a computer lets
     * them go ({@code clearUnreadStock}); {@code stockOrders} 0 answers {@code disabled} and not {@code too_many}.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "fabricator_stock_orders_cc")
    public static void aComputerCanLetGoOfStandingOrdersAFabricatorCantRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_700, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            int was = com.voidreclaimer.Config.FABRICATOR_STOCK_ORDERS.get();
            try {
                helper.assertTrue(Boolean.TRUE.equals(lua.setStock(fabricator, "stick", 4).getResult()[0]), "the order was refused");
                var saved = fabricator.saveWithFullMetadata(level.registryAccess());
                net.minecraft.nbt.CompoundTag odd = new net.minecraft.nbt.CompoundTag();
                odd.putString("recipe", "Not An Id!");
                odd.putInt("keep", 5);
                saved.getList("stock", 10).add(odd);
                fabricator.loadCustomOnly(saved, level.registryAccess());
                var second = lua.getStock(fabricator).getResult();
                helper.assertTrue(fabricator.orders().size() == 1 && second.length == 2 && Integer.valueOf(1).equals(second[1]) && fabricator.unreadOrderCount() == 1,
                        "one order read and one not: " + java.util.Arrays.toString(second));
                // It counts against the most.
                com.voidreclaimer.Config.FABRICATOR_STOCK_ORDERS.set(2);
                var full = lua.setStock(fabricator, "chest", 1).getResult();
                helper.assertTrue(full.length == 2 && Boolean.FALSE.equals(full[0]) && "too_many".equals(full[1]), "an order it can't read should count: " + java.util.Arrays.toString(full));
                var kept = fabricator.saveWithFullMetadata(level.registryAccess()).getList("stock", 10);
                helper.assertTrue(kept.size() == 2 && kept.getCompound(1).equals(odd), "the unread order should be kept as saved: " + kept);
                com.voidreclaimer.Config.FABRICATOR_STOCK_ORDERS.set(0);
                var off = lua.setStock(fabricator, "chest", 1).getResult();
                helper.assertTrue(off.length == 2 && Boolean.FALSE.equals(off[0]) && "disabled".equals(off[1]), "with auto-crafting off: " + java.util.Arrays.toString(off));
                com.voidreclaimer.Config.FABRICATOR_STOCK_ORDERS.set(16);
                helper.assertTrue(lua.clearUnreadStock(fabricator) == 1 && lua.clearUnreadStock(fabricator) == 0 && fabricator.unreadOrderCount() == 0,
                        "clearUnreadStock should say how many it let go, then none");
                helper.assertTrue(fabricator.saveWithFullMetadata(level.registryAccess()).getList("stock", 10).size() == 1, "the cleared order was still saved");
                // A stock tag that is no list at all is kept whole, and does not stop the orders given afterwards.
                var odder = fabricator.saveWithFullMetadata(level.registryAccess());
                odder.putString("stock", "not a list");
                fabricator.loadCustomOnly(odder, level.registryAccess());
                helper.assertTrue(fabricator.orders().isEmpty() && fabricator.unreadOrderCount() == 1, "a stock tag that is no list: " + fabricator.unreadOrderCount() + " unread");
                helper.assertTrue(Boolean.TRUE.equals(lua.setStock(fabricator, "stick", 2).getResult()[0]), "an order after it");
                var whole = fabricator.saveWithFullMetadata(level.registryAccess()).getList("stock", 10);
                helper.assertTrue(whole.size() == 2 && whole.getCompound(1).getString("unread_stock").equals("not a list"), "the tag that is no list should be kept whole: " + whole);
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            } finally {
                com.voidreclaimer.Config.FABRICATOR_STOCK_ORDERS.set(was);
            }
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A computer gives a Fabricator saved patterns (step 3, trees): {@code savePattern}, {@code forgetPattern} and {@code getSavedPatterns}.
     * A recipe it doesn't run raises an error; a full list answers {@code too_many}, patterns it can't read counting; {@code fabricator.patterns}
     * 0 answers {@code disabled}; {@code clearUnreadSavedPatterns} lets go of the ones it can't read, which are otherwise kept as saved.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "fabricator_patterns_cc")
    public static void aComputerSavesAndForgetsFabricatorPatterns(GameTestHelper helper) {
        BlockPos pos = new BlockPos(601_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Fabricator", "savePattern", "forgetPattern", "getSavedPatterns", "clearUnreadSavedPatterns");
            int was = com.voidreclaimer.Config.FABRICATOR_PATTERNS.get();
            try {
                helper.assertTrue(patternsOf(lua, fabricator).isEmpty(), "a new Fabricator has patterns: " + patternsOf(lua, fabricator));
                var saved = lua.savePattern(fabricator, "stick").getResult();
                helper.assertTrue(saved.length == 1 && Boolean.TRUE.equals(saved[0]) && fabricator.savedPatterns().size() == 1, "savePattern: " + java.util.Arrays.toString(saved));
                var listed = patternsOf(lua, fabricator);
                helper.assertTrue(listed.size() == 1 && "minecraft:stick".equals(listed.get(0).get("recipe")) && "minecraft:stick".equals(listed.get(0).get("name")),
                        "getSavedPatterns: " + listed);
                var again = lua.savePattern(fabricator, "minecraft:stick").getResult();
                helper.assertTrue(again.length == 1 && Boolean.TRUE.equals(again[0]) && fabricator.savedPatterns().size() == 1, "saving the same pattern again: " + java.util.Arrays.toString(again));
                // A recipe it doesn't run raises an error and saves nothing.
                for (String bad : new String[] {"minecraft:no_such_recipe", "minecraft:charcoal"}) {
                    boolean threw = false;
                    try {
                        lua.savePattern(fabricator, bad);
                    } catch (LuaException e) {
                        threw = true;
                    }
                    helper.assertTrue(threw && fabricator.savedPatterns().size() == 1, "savePattern of " + bad + " did not raise an error");
                }
                // A computer has no body, so no milestone or learned recipe is asked for: one of ours behind a milestone saves.
                var gated = lua.savePattern(fabricator, "void_reclaimer_test:fabricator/locked").getResult();
                helper.assertTrue(gated.length == 1 && Boolean.TRUE.equals(gated[0]) && fabricator.savedPatterns().size() == 2, "a recipe behind a milestone: " + java.util.Arrays.toString(gated));
                // The most there may be.
                com.voidreclaimer.Config.FABRICATOR_PATTERNS.set(3);
                helper.assertTrue(Boolean.TRUE.equals(lua.savePattern(fabricator, "bowl").getResult()[0]) && fabricator.savedPatterns().size() == 3, "the third pattern was refused");
                var full = lua.savePattern(fabricator, "chest").getResult();
                helper.assertTrue(full.length == 2 && Boolean.FALSE.equals(full[0]) && "too_many".equals(full[1]) && fabricator.savedPatterns().size() == 3,
                        "savePattern past the most: " + java.util.Arrays.toString(full));
                helper.assertTrue(Boolean.TRUE.equals(lua.savePattern(fabricator, "bowl").getResult()[0]), "saving one it holds when the list is full");
                helper.assertTrue(lua.forgetPattern(fabricator, "minecraft:bowl") && !lua.forgetPattern(fabricator, "bowl") && fabricator.savedPatterns().size() == 2,
                        "forgetPattern should say true once, then false");
                // One it can't read is kept as saved, counts against the most, and is let go of only by a script's choice.
                var onDisk = fabricator.saveWithFullMetadata(level.registryAccess());
                net.minecraft.nbt.CompoundTag odd = new net.minecraft.nbt.CompoundTag();
                odd.putString("recipe", "Not An Id!");
                onDisk.getList("saved_patterns", 10).add(odd);
                fabricator.loadCustomOnly(onDisk, level.registryAccess());
                var second = lua.getSavedPatterns(fabricator).getResult();
                helper.assertTrue(fabricator.savedPatterns().size() == 2 && second.length == 2 && Integer.valueOf(1).equals(second[1]) && fabricator.unreadSavedPatternCount() == 1,
                        "two read and one not: " + java.util.Arrays.toString(second));
                var counted = lua.savePattern(fabricator, "chest").getResult();
                helper.assertTrue(counted.length == 2 && Boolean.FALSE.equals(counted[0]) && "too_many".equals(counted[1]),
                        "a pattern it can't read should count against the most: " + java.util.Arrays.toString(counted));
                var kept = fabricator.saveWithFullMetadata(level.registryAccess()).getList("saved_patterns", 10);
                helper.assertTrue(kept.size() == 3 && kept.getCompound(2).equals(odd), "the one it can't read should be kept as saved: " + kept);
                helper.assertTrue(lua.clearUnreadSavedPatterns(fabricator) == 1 && lua.clearUnreadSavedPatterns(fabricator) == 0 && fabricator.unreadSavedPatternCount() == 0,
                        "clearUnreadSavedPatterns should say how many it let go, then none");
                helper.assertTrue(fabricator.saveWithFullMetadata(level.registryAccess()).getList("saved_patterns", 10).size() == 2, "the cleared one was still saved");
                // With patterns off it says so, and not that the list is full.
                com.voidreclaimer.Config.FABRICATOR_PATTERNS.set(0);
                var off = lua.savePattern(fabricator, "chest").getResult();
                helper.assertTrue(off.length == 2 && Boolean.FALSE.equals(off[0]) && "disabled".equals(off[1]), "with patterns off: " + java.util.Arrays.toString(off));
                // A recipe that is gone stays in the list and says so.
                fabricator.savePattern(net.minecraft.resources.ResourceLocation.parse("minecraft:no_such_recipe"), 10);
                var gone = patternsOf(lua, fabricator).stream().filter(entry -> "minecraft:no_such_recipe".equals(entry.get("recipe"))).findFirst().orElse(null);
                helper.assertTrue(gone != null && "minecraft:air".equals(gone.get("name")), "a pattern for a recipe that is gone: " + gone);
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            } finally {
                com.voidreclaimer.Config.FABRICATOR_PATTERNS.set(was);
            }
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** What {@code getSavedPatterns} answers first: the list of patterns, each {@code {recipe, name}}. */
    @SuppressWarnings("unchecked")
    private static List<java.util.Map<String, Object>> patternsOf(com.voidreclaimer.compat.cc.FabricatorPeripheral lua, com.voidreclaimer.fabricator.FabricatorBlockEntity fabricator) {
        return (List<java.util.Map<String, Object>>) lua.getSavedPatterns(fabricator).getResult()[0];
    }

    /** A computer in a test: it writes down the events queued on it, and can be cut off as a real one is when its block goes. */
    public static class TestComputer implements dan200.computercraft.api.peripheral.IComputerAccess {
        public final String name;
        public final List<Object[]> events = new java.util.ArrayList<>();
        public boolean attached = true;
        private final int id;

        /**
         * The id a stand-in answers to unless a test gives it one: -1, which CC never gives a computer that runs (it numbers them from 0 as
         * they first turn on). A computer's holds end when the boot count of its id moves ({@code compat/cc/ComputerBoots}), so a stand-in
         * on 0 lost its Helm script whenever a real computer that CC had numbered 0 in a fresh world started or stopped in the same batch
         * (a red main on ab9169a4c, helm-script-boots-red).
         */
        public static final int STAND_IN_ID = -1;

        public TestComputer(String name) {
            this(name, STAND_IN_ID);
        }

        /** One that answers to the id {@code id}, as the running computer of that id would ({@code compat/cc/ComputerPlacers}). */
        public TestComputer(String name, int id) {
            this.name = name;
            this.id = id;
        }

        @Override
        public void queueEvent(String event, Object... arguments) {
            requireAttached();
            Object[] all = new Object[(arguments == null ? 0 : arguments.length) + 1];
            all[0] = event;
            if (arguments != null) {
                System.arraycopy(arguments, 0, all, 1, arguments.length);
            }
            events.add(all);
        }

        @Override
        public String getAttachmentName() {
            requireAttached();
            return name;
        }

        private void requireAttached() {
            if (!attached) {
                throw new dan200.computercraft.api.peripheral.NotAttachedException();
            }
        }

        @Override
        public String mount(String desiredLocation, dan200.computercraft.api.filesystem.Mount mount, String driveName) {
            return null;
        }

        @Override
        public String mountWritable(String desiredLocation, dan200.computercraft.api.filesystem.WritableMount mount, String driveName) {
            return null;
        }

        @Override
        public void unmount(String location) {}

        @Override
        public int getID() {
            return id;
        }

        @Override
        public Map<String, dan200.computercraft.api.peripheral.IPeripheral> getAvailablePeripherals() {
            return Map.of();
        }

        @Override
        public dan200.computercraft.api.peripheral.IPeripheral getAvailablePeripheral(String name) {
            return null;
        }

        @Override
        public dan200.computercraft.api.peripheral.WorkMonitor getMainThreadMonitor() {
            throw new UnsupportedOperationException("a test computer has no main thread monitor");
        }
    }

    /**
     * CC events (the CC track's item 1): a computer that called the Fabricator's listen() gets vr_fabricator_done when a job finishes,
     * with the name it knows the block by, the recipe and what was made. listen() is called through CC's own peripheral object, which
     * proves CC hands a generic source's function its computer. One that never asked, or stopped, gets nothing; one that was cut off is
     * dropped; and the Fabricator keeps CC's built-in inventory functions.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aListeningComputerHearsAFabricatorFinish(GameTestHelper helper) {
        BlockPos pos = new BlockPos(271_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(3)).forEach(net.minecraft.world.entity.Entity::discard);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            Lookup lookup = Lookup.whole(level, pos);
            requireMethods(helper, lookup, "Fabricator", "listen", "stopListening", "getJobs", "list", "pushItems");
            TestComputer beside = new TestComputer("left");
            TestComputer wired = new TestComputer("void_reclaimer:fabricator_0");
            TestComputer silent = new TestComputer("right");
            TestComputer stopped = new TestComputer("top");
            TestComputer gone = new TestComputer("back");
            try {
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "listen")[0]), "listen() did not answer true");
                helper.assertTrue(Boolean.FALSE.equals(lookup.call(beside, "listen")[0]), "a second listen() did not answer false");
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(wired, "listen")[0]) && Boolean.TRUE.equals(lookup.call(gone, "listen")[0])
                        && Boolean.TRUE.equals(lookup.call(stopped, "listen")[0]), "three more computers could not listen");
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(stopped, "stopListening")[0]) && Boolean.FALSE.equals(lookup.call(stopped, "stopListening")[0])
                        && Boolean.FALSE.equals(lookup.call(silent, "stopListening")[0]), "stopListening() answered wrongly");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            gone.attached = false;
            int listening = com.voidreclaimer.compat.cc.ListeningComputers.count(level, pos);
            helper.assertTrue(listening == 3, listening + " computers listen, want 3");
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.getInventory().add(new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 2));
            var result = com.voidreclaimer.fabricator.Fabricator.queue(player, fabricator, net.minecraft.resources.ResourceLocation.withDefaultNamespace("stick"));
            helper.assertTrue(result == com.voidreclaimer.fabricator.FabricatorRules.Result.QUEUED, "the stick job was not queued: " + result);
            helper.assertTrue(beside.events.isEmpty(), "an event came before the job was done: " + describe(beside));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(fabricator.jobs().isEmpty(), "the job is still in the queue"))
                    .thenExecute(() -> {
                        for (TestComputer computer : List.of(beside, wired)) {
                            helper.assertTrue(computer.events.size() == 1, "a listening computer got " + describe(computer));
                            Object[] event = computer.events.get(0);
                            helper.assertTrue(event.length == 4 && com.voidreclaimer.compat.cc.CCEventBridge.FABRICATOR_DONE.equals(event[0])
                                    && "vr_fabricator_done".equals(event[0]) && computer.name.equals(event[1]) && "minecraft:stick".equals(event[2])
                                    && event[3] instanceof List<?> made && made.size() == 1 && made.get(0) instanceof Map<?, ?> item
                                    && "minecraft:stick".equals(item.get("name")) && Integer.valueOf(4).equals(item.get("count")),
                                    "the event reads " + describe(computer));
                        }
                        helper.assertTrue(silent.events.isEmpty() && stopped.events.isEmpty() && gone.events.isEmpty(),
                                "a computer that was not listening heard: " + describe(silent) + describe(stopped) + describe(gone));
                        int left = com.voidreclaimer.compat.cc.ListeningComputers.count(level, pos);
                        helper.assertTrue(left == 2, "after the event " + left + " computers listen, want 2: the one cut off was kept");
                        try {
                            lookup.call(beside, "stopListening");
                            lookup.call(wired, "stopListening");
                        } catch (LuaException e) {
                            helper.fail("Lua error: " + e.getMessage());
                        }
                        helper.assertTrue(com.voidreclaimer.compat.cc.ListeningComputers.count(level, pos) == 0, "the list was not emptied");
                        TestPlayers.remove(player);
                        level.removeBlock(pos, false);
                        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(3)).forEach(net.minecraft.world.entity.Entity::discard);
                        helper.succeed();
                    });
        });
    }

    /** The crash numbers {@code ShipCrashGameTests.setup} set, put back after {@link #aHelmsComputerHearsItsShipCrashIntoAWall}. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "cc_ship_crash")
    public static void afterShipCrash(ServerLevel level) {
        ShipCrashGameTests.afterCrashes(level);
    }

    /**
     * A computer listening to a ship's Helm hears what the ship layer itself posts in a real crash, where
     * {@code AeronauticsGameTests.aListeningComputerHearsItsShip} posts the events itself: a 9 by 9 iron deck with a Helm in its middle
     * and a row of glass along its leading edge, flown at 60 into a stone wall twelve blocks off. The computer hears {@code vr_ship_hit}
     * against the world, closing at about 60 and the whole stop its own, and {@code vr_ship_crash} at about 60, the counts adding up to
     * the blocks the deck lost: its glass is weaker than the stone, so it breaks first, and stone of the world is nobody's. Measured
     * 2026-11-15: the hit closing at 60.0, share 1.0; the deck lost 18 of its 83 blocks, the crash told at 60.0 counting 18, 9 stone broke.
     * Its batch is its own: {@code ShipCrashGameTests.aSpeedFromBeforeCrashesWentOffIsNotAHit} turns crashes off for a few ticks, and
     * beside it in {@code ship_crash_fast} this deck once hit the wall in those ticks and broke nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "cc_ship_crash")
    public static void aHelmsComputerHearsItsShipCrashIntoAWall(GameTestHelper helper) {
        ShipCrashGameTests.setup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        BlockPos pos = new BlockPos(5_000, 200, 6_400);
        double sent = 60.0;
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(24, 8, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new org.joml.Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3);
                for (int dz = -4; dz <= 4; dz++) {
                    level.setBlock(top.offset(4, -1, dz), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                }
            });
            BlockPos found = null;
            int[] before = {0};
            for (BlockPos at : com.voidreclaimer.station.StationAssembly.blocksOf(space, deck.ship())) {
                before[0]++;
                if (space.getBlockEntity(at) instanceof HelmBlockEntity) {
                    found = at.immutable();
                }
            }
            BlockPos helm = found;
            helper.assertTrue(helm != null && before[0] >= 82, "the deck has no Helm, or fewer than its 81 blocks and a Helm: " + before[0] + ", " + helm);
            TestComputer aboard = new TestComputer("back");
            try {
                helper.assertTrue(Boolean.TRUE.equals(Lookup.whole(space, helm).call(aboard, "listen")[0]), "the Helm would not listen");
            } catch (LuaException e) {
                throw new IllegalStateException("listen() failed", e);
            }
            List<BlockPos> wall = new java.util.ArrayList<>();
            helper.runAfterDelay(10, () -> {
                for (int dz = -6; dz <= 6; dz++) {
                    BlockPos at = pos.offset(17, 0, dz);
                    space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                    wall.add(at);
                }
                com.voidreclaimer.debug.ShipSpeed.set(deck.ship(), new net.minecraft.world.phys.Vec3(sent, 0, 0));
                helper.runAfterDelay(30, () -> {
                    int after = deck.ship().isRemoved() ? 0 : com.voidreclaimer.station.StationAssembly.blocksOf(space, deck.ship()).size();
                    int lost = before[0] - after;
                    long stoneBroken = wall.stream().filter(at -> !space.getBlockState(at).is(net.minecraft.world.level.block.Blocks.STONE)).count();
                    List<Object[]> hits = aboard.events.stream().filter(event -> com.voidreclaimer.compat.cc.CCEventBridge.SHIP_HIT.equals(event[0])).toList();
                    List<Object[]> crashes = aboard.events.stream().filter(event -> com.voidreclaimer.compat.cc.CCEventBridge.SHIP_CRASH.equals(event[0])).toList();
                    int told = crashes.stream().mapToInt(event -> ((Number) event[3]).intValue()).sum();
                    String facts = String.format(java.util.Locale.ROOT, "sent at %.0f: the deck lost %d of %d blocks, %d stone broke; the computer heard %s",
                            sent, lost, before[0], stoneBroken, describe(aboard));
                    VoidReclaimer.LOGGER.info("CCCRASH {}", facts);
                    com.voidreclaimer.compat.cc.ListeningComputers.stop(space, helm, aboard);
                    if (!deck.ship().isRemoved()) {
                        deck.remove(space);
                    }
                    wall.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2));
                    helper.assertTrue(!hits.isEmpty() && Math.abs(((Number) hits.get(0)[2]).doubleValue() - sent) < 0.15 * sent
                            && ((Number) hits.get(0)[3]).doubleValue() == 1.0, "no hit against the world closing at about " + sent + ": " + facts);
                    helper.assertTrue(lost > 0, "the deck lost no blocks: " + facts);
                    helper.assertTrue(!crashes.isEmpty() && Math.abs(((Number) crashes.get(0)[2]).doubleValue() - sent) < 0.15 * sent,
                            "no crash told at about " + sent + ": " + facts);
                    helper.assertTrue(told == lost, "the crashes told " + told + " blocks, the deck lost " + lost + ": " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A computer listening to a Docking Clamp hears vr_rock_kept with the rock's blocks when the clamp keeps a rock as a ship, and
     * vr_rock_let_go with why when it lets go; nothing for a broken clamp, which has no computer left (the owner's answer of 2026-11-13,
     * {@code n1113z-clamp-keep-event}). The events are posted as the clamp posts them; AsteroidTugGameTests has the clamp post them.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void listeningComputersHearAClampKeepAndLetGoOfARock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_400, 80, 200);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            place(level, pos, ModBlocks.DOCKING_CLAMP.get(), com.voidreclaimer.station.DockingClampBlockEntity.class);
            Lookup atClamp = Lookup.whole(level, pos);
            TestComputer listening = new TestComputer("back");
            try {
                helper.assertTrue(Boolean.TRUE.equals(atClamp.call(listening, "listen")[0]), "the clamp's listen() did not answer true");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            java.util.UUID rock = java.util.UUID.randomUUID();
            var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
            bus.post(new com.voidreclaimer.api.event.RockKeptEvent.Kept(level, pos, null, rock, 27));
            bus.post(new com.voidreclaimer.api.event.RockKeptEvent.LetGo(level, pos, null, rock, com.voidreclaimer.api.event.RockKeptEvent.LetGo.Reason.RELEASED));
            bus.post(new com.voidreclaimer.api.event.RockKeptEvent.LetGo(level, pos, null, rock, com.voidreclaimer.api.event.RockKeptEvent.LetGo.Reason.BROKEN));
            helper.assertTrue(listening.events.size() == 2, "the clamp's computer got " + describe(listening));
            Object[] kept = listening.events.get(0);
            Object[] letGo = listening.events.get(1);
            helper.assertTrue(kept.length == 3 && com.voidreclaimer.compat.cc.CCEventBridge.ROCK_KEPT.equals(kept[0]) && "vr_rock_kept".equals(kept[0])
                    && "back".equals(kept[1]) && Integer.valueOf(27).equals(kept[2]), "the keeping reads " + describe(listening));
            helper.assertTrue(letGo.length == 3 && "vr_rock_let_go".equals(letGo[0]) && "back".equals(letGo[1]) && "released".equals(letGo[2]), "the letting go reads " + describe(listening));
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A computer listening to a Mag Clamp hears vr_mag_locked with the held vessel's id when the clamp holds one, and vr_mag_let_go with
     * why and the id when it lets go; nothing for the lock about to be made ({@code MagClampEvent.Lock}), for a broken clamp, which has no
     * computer left, for a computer not listening or one that stopped (n1117d-clamp-cc-event). The events are posted as the clamp posts
     * them; MagClampGameTests has the clamp post them.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void listeningComputersHearAMagClampHoldAndLetGoOfAVessel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_450, 80, 200);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            place(level, pos, ModBlocks.MAG_CLAMP.get(), com.voidreclaimer.ship.MagClampBlockEntity.class);
            Lookup atClamp = Lookup.whole(level, pos);
            TestComputer listening = new TestComputer("back");
            TestComputer deaf = new TestComputer("left");
            TestComputer stopped = new TestComputer("right");
            try {
                helper.assertTrue(Boolean.TRUE.equals(atClamp.call(listening, "listen")[0]), "the clamp's listen() did not answer true");
                helper.assertTrue(Boolean.FALSE.equals(atClamp.call(listening, "listen")[0]), "a second listen() did not answer false");
                helper.assertTrue(Boolean.TRUE.equals(atClamp.call(stopped, "listen")[0]), "the second computer's listen() did not answer true");
                helper.assertTrue(Boolean.TRUE.equals(atClamp.call(stopped, "stopListening")[0]), "stopListening() did not answer true");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            java.util.UUID vessel = java.util.UUID.randomUUID();
            var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
            bus.post(new com.voidreclaimer.api.event.MagClampEvent.Lock(level, pos, com.voidreclaimer.api.event.MagClampEvent.NO_SHIP, vessel));
            helper.assertTrue(listening.events.isEmpty(), "the lock about to be made was told: " + describe(listening));
            bus.post(new com.voidreclaimer.api.event.MagClampEvent.Locked(level, pos, com.voidreclaimer.api.event.MagClampEvent.NO_SHIP, vessel));
            bus.post(new com.voidreclaimer.api.event.MagClampEvent.LetGo(level, pos, com.voidreclaimer.api.event.MagClampEvent.NO_SHIP, vessel,
                    com.voidreclaimer.api.event.MagClampEvent.LetGo.Reason.RELEASED));
            bus.post(new com.voidreclaimer.api.event.MagClampEvent.LetGo(level, pos, com.voidreclaimer.api.event.MagClampEvent.NO_SHIP, vessel,
                    com.voidreclaimer.api.event.MagClampEvent.LetGo.Reason.LOST));
            bus.post(new com.voidreclaimer.api.event.MagClampEvent.LetGo(level, pos, com.voidreclaimer.api.event.MagClampEvent.NO_SHIP, vessel,
                    com.voidreclaimer.api.event.MagClampEvent.LetGo.Reason.BROKEN));
            helper.assertTrue(listening.events.size() == 3, "the clamp's computer got " + describe(listening));
            Object[] locked = listening.events.get(0);
            Object[] released = listening.events.get(1);
            Object[] lost = listening.events.get(2);
            helper.assertTrue(locked.length == 3 && com.voidreclaimer.compat.cc.CCEventBridge.MAG_LOCKED.equals(locked[0]) && "vr_mag_locked".equals(locked[0])
                    && "back".equals(locked[1]) && vessel.toString().equals(locked[2]), "the lock reads " + describe(listening));
            helper.assertTrue(released.length == 4 && "vr_mag_let_go".equals(released[0]) && "back".equals(released[1]) && "released".equals(released[2])
                    && vessel.toString().equals(released[3]), "the letting go reads " + describe(listening));
            helper.assertTrue(lost.length == 4 && "vr_mag_let_go".equals(lost[0]) && "lost".equals(lost[2]) && vessel.toString().equals(lost[3]),
                    "the loss reads " + describe(listening));
            helper.assertTrue(deaf.events.isEmpty() && stopped.events.isEmpty(), "a computer that was not listening heard: " + describe(deaf) + describe(stopped));
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * CC events, PR 2: a computer listening to a Cargo Railgun gets vr_railgun_fired when it fires, with its Catcher's place and how
     * many stacks went, and one listening to the Catcher gets vr_railgun_arrived when the crate is caught. A shot an addon refused
     * queues nothing, and neither end hears the other's event.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void listeningComputersHearARailgunShotAndItsArrival(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_400, 80, 0);
        BlockPos far = pos.south(20);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Runnable clear = () -> {
                com.voidreclaimer.railgun.RailgunFlights.of(level).stream().filter(flight -> flight.link().catcher().pos().equals(far))
                        .toList().forEach(flight -> com.voidreclaimer.railgun.RailgunFlights.forget(level, flight.id()));
                for (BlockPos at : List.of(pos, far)) {
                    if (level.getBlockEntity(at) instanceof net.minecraft.world.Clearable holds) {
                        holds.clearContent();
                    }
                    level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(at).inflate(6), entity -> !(entity instanceof net.minecraft.world.entity.player.Player))
                            .forEach(net.minecraft.world.entity.Entity::discard);
                }
            };
            clear.run();
            var gun = place(level, pos, ModBlocks.CARGO_RAILGUN.get(), com.voidreclaimer.railgun.CargoRailgunBlockEntity.class);
            var catcher = place(level, far, ModBlocks.RAILGUN_CATCHER.get(), com.voidreclaimer.railgun.RailgunCatcherBlockEntity.class);
            Lookup atGun = Lookup.whole(level, pos);
            Lookup atCatcher = Lookup.whole(level, far);
            requireMethods(helper, atGun, "Cargo Railgun", "listen", "stopListening", "fire");
            requireMethods(helper, atCatcher, "Railgun Catcher", "listen", "stopListening", "getLoad");
            // A Catcher is not a gun: only the Cargo Railgun is offered what needs a gun, as the dispatch program tells them apart by it.
            forbidMethods(helper, atCatcher, "Railgun Catcher", "fire", "canFire", "getRange", "getTarget");
            requireMethods(helper, atGun, "Cargo Railgun", "canFire", "getRange", "getTarget");
            TestComputer byGun = new TestComputer("left");
            TestComputer byCatcher = new TestComputer("void_reclaimer:railgun_1");
            TestComputer silent = new TestComputer("right");
            try {
                helper.assertTrue(Boolean.TRUE.equals(atGun.call(byGun, "listen")[0]) && Boolean.FALSE.equals(atGun.call(byGun, "listen")[0]), "the railgun's listen() answered wrongly");
                helper.assertTrue(Boolean.TRUE.equals(atCatcher.call(byCatcher, "listen")[0]), "the Catcher's listen() did not answer true");
                helper.assertTrue(Boolean.FALSE.equals(atCatcher.call(silent, "stopListening")[0]), "stopListening() answered true for a computer that never listened");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            gun.setTarget(new com.voidreclaimer.railgun.SensorLink(net.minecraft.core.GlobalPos.of(level.dimension(), far), net.minecraft.world.phys.Vec3.atCenterOf(far)), null);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            for (int slot = 0; slot < TestEventListeners.REFUSED_CRATE_STACKS; slot++) {
                gun.crate().setItem(slot, new ItemStack(net.minecraft.world.item.Items.DIRT));
            }
            String refused = gun.fire();
            helper.assertTrue("refused".equals(refused), "the test's listener did not refuse the shot: " + refused);
            helper.assertTrue(byGun.events.isEmpty(), "a refused shot was told as fired: " + describe(byGun));
            gun.crate().clearContent();
            gun.crate().setItem(3, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 40));
            gun.crate().setItem(9, new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 3));
            String answer = gun.fire();
            helper.assertTrue(answer == null, "the railgun answered " + answer);
            helper.assertTrue(byGun.events.size() == 1, "the railgun's computer got " + describe(byGun));
            Object[] fired = byGun.events.get(0);
            helper.assertTrue(fired.length == 6 && com.voidreclaimer.compat.cc.CCEventBridge.RAILGUN_FIRED.equals(fired[0]) && "vr_railgun_fired".equals(fired[0])
                    && "left".equals(fired[1]) && Integer.valueOf(far.getX()).equals(fired[2]) && Integer.valueOf(far.getY()).equals(fired[3])
                    && Integer.valueOf(far.getZ()).equals(fired[4]) && Integer.valueOf(2).equals(fired[5]), "the event reads " + describe(byGun));
            helper.assertTrue(byCatcher.events.isEmpty(), "the Catcher's computer heard before the crate came: " + describe(byCatcher));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(!byCatcher.events.isEmpty(), "the Catcher's computer has heard nothing"))
                    .thenExecute(() -> {
                        helper.assertTrue(catcher.load() == 2, "the Catcher holds " + catcher.load() + " stacks");
                        helper.assertTrue(byCatcher.events.size() == 1, "the Catcher's computer got " + describe(byCatcher));
                        Object[] arrived = byCatcher.events.get(0);
                        helper.assertTrue(arrived.length == 4 && arrived[3] == null && com.voidreclaimer.compat.cc.CCEventBridge.RAILGUN_ARRIVED.equals(arrived[0]) && "vr_railgun_arrived".equals(arrived[0])
                                && "void_reclaimer:railgun_1".equals(arrived[1]) && Boolean.TRUE.equals(arrived[2]), "the event reads " + describe(byCatcher));
                        helper.assertTrue(byGun.events.size() == 1 && silent.events.isEmpty(), "the wrong computer heard: " + describe(byGun) + describe(silent));
                        try {
                            helper.assertTrue(Boolean.TRUE.equals(atGun.call(byGun, "stopListening")[0]) && Boolean.TRUE.equals(atCatcher.call(byCatcher, "stopListening")[0]),
                                    "stopListening() did not answer true");
                        } catch (LuaException e) {
                            helper.fail("Lua error: " + e.getMessage());
                        }
                        helper.assertTrue(com.voidreclaimer.compat.cc.ListeningComputers.count(level, pos) == 0 && com.voidreclaimer.compat.cc.ListeningComputers.count(level, far) == 0,
                                "a list was not emptied");
                        clear.run();
                        helper.succeed();
                    });
        });
    }

    /**
     * CC events, PR 2: a computer listening to a Railgun Catcher hears vr_railgun_arrived with {@code false} for a crate sent to it that
     * is knocked off course on the way ({@code RailgunFlights.knock}, what a storm does), and the Catcher takes nothing. The crate
     * drifts as a crate from where it was hit.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCatchersComputerHearsOfACrateKnockedOffCourse(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_400, 80, 600);
        BlockPos far = pos.south(20);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            java.util.function.Supplier<List<com.voidreclaimer.railgun.RailgunFlight>> flights = () -> com.voidreclaimer.railgun.RailgunFlights.of(level).stream()
                    .filter(flight -> flight.link().catcher().pos().equals(far)).toList();
            Runnable clear = () -> {
                for (var flight : flights.get()) {
                    net.minecraft.world.entity.Entity crate = level.getEntity(flight.id());
                    if (crate != null) {
                        crate.discard();
                    }
                    com.voidreclaimer.railgun.RailgunFlights.forget(level, flight.id());
                }
                for (BlockPos at : List.of(pos, far)) {
                    if (level.getBlockEntity(at) instanceof net.minecraft.world.Clearable holds) {
                        holds.clearContent();
                    }
                    level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    level.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(at).inflate(16))
                            .forEach(net.minecraft.world.entity.Entity::discard);
                }
            };
            clear.run();
            var gun = place(level, pos, ModBlocks.CARGO_RAILGUN.get(), com.voidreclaimer.railgun.CargoRailgunBlockEntity.class);
            var catcher = place(level, far, ModBlocks.RAILGUN_CATCHER.get(), com.voidreclaimer.railgun.RailgunCatcherBlockEntity.class);
            TestComputer byCatcher = new TestComputer("back");
            try {
                helper.assertTrue(Boolean.TRUE.equals(Lookup.whole(level, far).call(byCatcher, "listen")[0]), "the Catcher's listen() did not answer true");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            gun.setTarget(new com.voidreclaimer.railgun.SensorLink(net.minecraft.core.GlobalPos.of(level.dimension(), far), net.minecraft.world.phys.Vec3.atCenterOf(far)), null);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.crate().setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 40));
            String answer = gun.fire();
            helper.assertTrue(answer == null, "the railgun answered " + answer);
            List<com.voidreclaimer.railgun.RailgunFlight> sent = flights.get();
            helper.assertTrue(sent.size() == 1, "not one crate on its way to the Catcher: " + sent.size());
            java.util.UUID id = sent.get(0).id();
            com.voidreclaimer.railgun.RailgunFlights.knock(level, id);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(!byCatcher.events.isEmpty(), "the Catcher's computer has heard nothing"))
                    .thenExecute(() -> {
                        String heard = describe(byCatcher);
                        boolean drifting = level.getEntity(id) instanceof com.voidreclaimer.railgun.CargoCrate;
                        int load = catcher.load();
                        com.voidreclaimer.compat.cc.ListeningComputers.stop(level, far, byCatcher);
                        clear.run();
                        Object[] arrived = byCatcher.events.get(0);
                        helper.assertTrue(byCatcher.events.size() == 1 && arrived.length == 4 && arrived[3] == null && "vr_railgun_arrived".equals(arrived[0])
                                && "back".equals(arrived[1]) && Boolean.FALSE.equals(arrived[2]), "a crate knocked off course was told as " + heard);
                        helper.assertTrue(load == 0, "the Catcher holds " + load + " stacks of a crate knocked off course");
                        helper.assertTrue(drifting, "no crate drifts from where it was hit");
                        helper.succeed();
                    });
        });
    }

    /**
     * CC events, PR 3: a computer listening to a Probe Launcher gets vr_probe_fired when it fires, with the target and the payload. A
     * shot an addon refused queues nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aListeningComputerHearsAProbeFired(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var launcher = place(level, pos, ModBlocks.PROBE_LAUNCHER.get(), com.voidreclaimer.probe.ProbeLauncherBlockEntity.class);
            Lookup lookup = Lookup.whole(level, pos);
            requireMethods(helper, lookup, "Probe Launcher", "listen", "stopListening", "fire");
            TestComputer beside = new TestComputer("back");
            TestComputer silent = new TestComputer("right");
            try {
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "listen")[0]) && Boolean.FALSE.equals(lookup.call(beside, "listen")[0]), "listen() answered wrongly");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            BlockPos near = pos.offset(0, 0, 60);
            launcher.setOwner(java.util.UUID.randomUUID());
            launcher.payload().setStackInSlot(0, new ItemStack(com.voidreclaimer.registry.ModItems.DRONE_SHELL.get()));
            launcher.casings().setStackInSlot(0, new ItemStack(com.voidreclaimer.registry.ModItems.PROBE_CASING.get(), 2));
            launcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            launcher.setSpeed(com.voidreclaimer.Config.PROBE_MIN_RPM.get());
            launcher.setTarget(pos.above(TestEventListeners.REFUSED_PROBE_RISE));
            String refused = launcher.fire(null);
            helper.assertTrue("refused".equals(refused), "the test's listener did not refuse the shot: " + refused);
            helper.assertTrue(beside.events.isEmpty(), "a refused shot was told as fired: " + describe(beside));
            launcher.setTarget(near);
            String answer = launcher.fire(null);
            helper.assertTrue(answer == null, "the launcher answered " + answer);
            helper.assertTrue(beside.events.size() == 1 && silent.events.isEmpty(), "the computers got " + describe(beside) + describe(silent));
            Object[] fired = beside.events.get(0);
            helper.assertTrue(fired.length == 6 && com.voidreclaimer.compat.cc.CCEventBridge.PROBE_FIRED.equals(fired[0]) && "vr_probe_fired".equals(fired[0])
                    && "back".equals(fired[1]) && Integer.valueOf(near.getX()).equals(fired[2]) && Integer.valueOf(near.getY()).equals(fired[3])
                    && Integer.valueOf(near.getZ()).equals(fired[4]) && fired[5] instanceof Map<?, ?> payload
                    && "void_reclaimer:drone_shell".equals(payload.get("name")) && Integer.valueOf(1).equals(payload.get("count")), "the event reads " + describe(beside));
            try {
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "stopListening")[0]), "stopListening() did not answer true");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            helper.assertTrue(com.voidreclaimer.compat.cc.ListeningComputers.count(level, pos) == 0, "the list was not emptied");
            com.voidreclaimer.probe.ProbeFlights.forget(level, near);
            launcher.payload().setStackInSlot(0, ItemStack.EMPTY);
            launcher.casings().setStackInSlot(0, ItemStack.EMPTY);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(3)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    public static String describe(TestComputer computer) {
        return computer.events.stream().map(Arrays::deepToString).toList().toString();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theChargingPadIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_936, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            var pad = place(level, pos, ModBlocks.CHARGING_PAD.get(), com.voidreclaimer.helper.ChargingPadBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Charging Pad", "getDronesCharging", "getRange", "getEnergy", "getEnergyCapacity", "getEnergyUse",
                    "getWatchSignal", "getBodiesCharging");
            helper.assertTrue(lua.getDronesCharging(pad) == 0 && lua.getBodiesCharging(pad) == 0 && lua.getEnergy(pad) == 0, "a fresh pad reads as running");
            helper.assertTrue(lua.getEnergyCapacity(pad) == com.voidreclaimer.Config.HELPER_PAD_FE_BUFFER.get(), "the pad's buffer reads " + lua.getEnergyCapacity(pad));
            helper.assertTrue(lua.getEnergyUse(pad) == com.voidreclaimer.Config.HELPER_PAD_FE_PER_TICK.get(), "the pad's use reads " + lua.getEnergyUse(pad));
            helper.assertTrue(lua.getRange(pad) == com.voidreclaimer.Config.HELPER_PAD_RANGE.get(), "the pad's range reads " + lua.getRange(pad));
            pad.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getEnergy(pad) == 500, "the pad's energy reads " + lua.getEnergy(pad));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theBlueprintPrinterIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(62_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.BlueprintPrinterPeripheral();
            var printer = place(level, pos, ModBlocks.BLUEPRINT_PRINTER.get(), com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Blueprint Printer", "getStatus", "getEnergy", "getEnergyCapacity", "getEnergyUse", "getRange",
                    "getMissing", "getLeft", "getPrinted", "isPaused", "setPaused");
            helper.assertTrue("empty".equals(lua.getStatus(printer)) && lua.getMissing(printer) == null && lua.getPrinted(printer) == 0 && lua.getLeft(printer) == 0,
                    "a fresh printer reads " + lua.getStatus(printer) + ", missing " + lua.getMissing(printer));
            helper.assertTrue(lua.getEnergyCapacity(printer) == com.voidreclaimer.Config.PRINTER_FE_BUFFER.get(), "its buffer reads " + lua.getEnergyCapacity(printer));
            helper.assertTrue(lua.getEnergyUse(printer) == com.voidreclaimer.Config.PRINTER_FE_PER_BLOCK.get(), "its use reads " + lua.getEnergyUse(printer));
            helper.assertTrue(lua.getRange(printer) == com.voidreclaimer.Config.PRINTER_RANGE.get(), "its range reads " + lua.getRange(printer));
            printer.energy().receiveEnergy(700, false);
            helper.assertTrue(lua.getEnergy(printer) == 700, "its energy reads " + lua.getEnergy(printer));
            helper.assertTrue(!lua.isPaused(printer), "a fresh printer is paused");
            lua.setPaused(printer, true);
            helper.assertTrue(lua.isPaused(printer) && printer.paused(), "setPaused did not pause it");
            lua.setPaused(printer, false);
            helper.assertTrue(!lua.isPaused(printer), "setPaused(false) left it paused");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theRailgunIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(61_048, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.RailgunPeripheral();
            var gun = place(level, pos, ModBlocks.CARGO_RAILGUN.get(), com.voidreclaimer.railgun.CargoRailgunBlockEntity.class);
            var catcher = place(level, pos.east(), ModBlocks.RAILGUN_CATCHER.get(), com.voidreclaimer.railgun.RailgunCatcherBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Cargo Railgun", "getLoad", "getEnergy", "getEnergyCapacity", "getRange", "getTarget", "canFire", "fire");
            requireMethods(helper, Lookup.of(level, pos.east()), "Railgun Catcher", "getLoad", "getEnergy", "getEnergyCapacity");
            helper.assertTrue(lua.getEnergyCapacity(gun) == com.voidreclaimer.Config.RAILGUN_FE_BUFFER.get(), "its buffer reads " + lua.getEnergyCapacity(gun));
            helper.assertTrue(lua.getRange(gun) == gun.range(), "its range reads " + lua.getRange(gun));
            helper.assertTrue(lua.getTarget(gun) == null, "a fresh railgun has a target");
            var card = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.SENSOR_CARD.get());
            com.voidreclaimer.railgun.SensorCardItem.use(level, card, catcher);
            com.voidreclaimer.railgun.SensorCardItem.use(level, card, gun);
            var target = lua.getTarget(gun);
            helper.assertTrue(target != null && target.get("x").equals(pos.getX() + 1), "its target reads " + target);
            catcher.crate().setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE));
            catcher.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getLoad(catcher) == 1 && lua.getEnergy(catcher) == 500, "the Catcher reads " + lua.getLoad(catcher) + " and " + lua.getEnergy(catcher));
            level.removeBlock(pos, false);
            level.removeBlock(pos.east(), false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theProbeLauncherIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(61_040, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.ProbeLauncherPeripheral();
            var launcher = place(level, pos, ModBlocks.PROBE_LAUNCHER.get(), com.voidreclaimer.probe.ProbeLauncherBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Probe Launcher", "getRange", "getCoils", "getEnergy", "getEnergyCapacity", "getTarget", "setTarget", "canFire", "fire", "isBlind", "setBlind", "getHeading");
            helper.assertTrue(lua.getCoils(launcher) == 0 && lua.getRange(launcher) == com.voidreclaimer.Config.PROBE_BASE_RANGE.get(), "a fresh launcher reads " + lua.getRange(launcher));
            helper.assertTrue(lua.getEnergyCapacity(launcher) == com.voidreclaimer.Config.PROBE_FE_BUFFER.get(), "its buffer reads " + lua.getEnergyCapacity(launcher));
            launcher.coils().setStackInSlot(0, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.LAUNCHER_COIL.get()));
            launcher.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getCoils(launcher) == 1 && lua.getEnergy(launcher) == 500, "it reads " + lua.getCoils(launcher) + " coils and " + lua.getEnergy(launcher) + " FE");
            helper.assertTrue(lua.getTarget(launcher) == null, "a fresh launcher has a target");
            lua.setTarget(launcher, 100, 64, -200);
            helper.assertTrue(new BlockPos(100, 64, -200).equals(launcher.target()), "it aimed at " + launcher.target());
            var target = lua.getTarget(launcher);
            helper.assertTrue(target != null && target.get("x").equals(100) && target.get("y").equals(64) && target.get("z").equals(-200), "its target reads " + target);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theDockingClampIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.DockingClampPeripheral();
            var clamp = place(level, pos, ModBlocks.DOCKING_CLAMP.get(), com.voidreclaimer.station.DockingClampBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Docking Clamp", "isDocked", "getDockedName", "getStatus", "dock", "release", "listen", "stopListening",
                    "getKeepRocks", "setKeepRocks", "getKeptBlocks", "getFilling", "isFillOn", "setFillOn", "isUnloading", "setUnloading");
            helper.assertTrue(lua.getFilling(clamp) == null && lua.isFillOn(clamp), "a fresh clamp reads " + lua.getFilling(clamp) + " of filling, or is stopped");
            lua.setFillOn(clamp, false);
            helper.assertTrue(!lua.isFillOn(clamp) && !clamp.fills(), "setFillOn(false) didn't stop it");
            lua.setUnloading(clamp, true);
            helper.assertTrue(lua.isUnloading(clamp) && clamp.unloads(), "setUnloading(true) didn't turn it round");
            helper.assertTrue(!lua.isDocked(clamp) && "".equals(lua.getDockedName(clamp)) && "idle".equals(lua.getStatus(clamp)), "a fresh clamp reads wrongly");
            helper.assertTrue(!lua.getKeepRocks(clamp) && lua.getKeptBlocks(clamp) == 0, "a fresh clamp keeps rocks");
            lua.setKeepRocks(clamp, true);
            helper.assertTrue(lua.getKeepRocks(clamp) && clamp.keepsRocks(), "setKeepRocks(true) didn't set it");
            helper.assertTrue("not_on_ship".equals(lua.dock(clamp)), "docking in the world: " + lua.getStatus(clamp));
            helper.assertTrue("empty".equals(lua.release(clamp)), "releasing nothing: " + lua.getStatus(clamp));
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** Any cradle answers for its whole pad; in the world it is none. What it does with a ship: {@code HangarBayGameTests}. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theHangarCradleIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_860_000, 80, 3_600);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.HangarCradlePeripheral();
            for (int x = 1; x <= 2; x++) {
                level.setBlock(pos.east(x), ModBlocks.HANGAR_CRADLE.get().defaultBlockState(), 3);
            }
            var cradle = place(level, pos, ModBlocks.HANGAR_CRADLE.get(), com.voidreclaimer.station.HangarCradleBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Hangar Cradle", "getStatus", "isParked", "getShipName", "getPadSize", "release", "isOn", "setOn", "listen", "stopListening",
                    "getFilling", "isFillOn", "setFillOn", "isUnloading", "setUnloading");
            helper.assertTrue("not_on_ship".equals(lua.getStatus(cradle)) && !lua.isParked(cradle) && "".equals(lua.getShipName(cradle)) && "empty".equals(lua.release(cradle)),
                    "in the world it reads " + lua.getStatus(cradle));
            helper.assertTrue(lua.getPadSize(cradle).equals(java.util.Map.of("long", 3, "short", 1)), "the pad reads " + lua.getPadSize(cradle));
            helper.assertTrue(lua.isOn(cradle), "a fresh pad is off");
            lua.setOn(cradle, false);
            var other = (com.voidreclaimer.station.HangarCradleBlockEntity) level.getBlockEntity(pos.east(2));
            helper.assertTrue(!lua.isOn(other), "setOn(false) at one cradle left the pad on");
            lua.setOn(other, true);
            helper.assertTrue(lua.getFilling(cradle) == null && lua.isFillOn(cradle), "a fresh pad reads " + lua.getFilling(cradle) + " of filling, or is stopped");
            lua.setFillOn(cradle, false);
            helper.assertTrue(!lua.isFillOn(other), "setFillOn(false) at one cradle left the pad filling");
            helper.assertTrue(!lua.isUnloading(cradle), "a fresh pad is turned round");
            lua.setUnloading(cradle, true);
            helper.assertTrue(lua.isUnloading(other), "setUnloading(true) at one cradle left the pad as it was");
            level.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.assertTrue(!lua.isOn(other), "a signal at one cradle left the pad on");
            BlockPos.betweenClosed(pos.below(), pos.east(2)).forEach(at -> level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theAsteroidTugIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_968, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.AsteroidTugPeripheral();
            var tug = place(level, pos, ModBlocks.ASTEROID_TUG.get(), com.voidreclaimer.asteroid.AsteroidTugBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Asteroid Tug", "isHolding", "isHeldFast", "getHeldBlocks", "getStatus", "grab", "release");
            helper.assertTrue(!lua.isHolding(tug) && !lua.isHeldFast(tug) && lua.getHeldBlocks(tug) == 0 && "idle".equals(lua.getStatus(tug)), "a fresh tug reads wrongly");
            helper.assertTrue("not_on_ship".equals(lua.grab(tug)), "grabbing in the world: " + lua.getStatus(tug));
            helper.assertTrue("empty".equals(lua.release(tug)), "letting go of nothing: " + lua.getStatus(tug));
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theMagClampIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(62_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.MagClampPeripheral();
            var clamp = place(level, pos, ModBlocks.MAG_CLAMP.get(), com.voidreclaimer.ship.MagClampBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Mag Clamp", "isOn", "getComputerOn", "setOn", "isLocked", "isHeldFast", "getStatus", "isPulling", "getEnergy", "getEnergyCapacity");
            helper.assertTrue(!lua.isOn(clamp) && !lua.getComputerOn(clamp) && !lua.isLocked(clamp) && !lua.isHeldFast(clamp) && "idle".equals(lua.getStatus(clamp)),
                    "a fresh clamp reads wrongly");
            lua.setOn(clamp, true);
            helper.assertTrue(lua.isOn(clamp) && lua.getComputerOn(clamp), "setOn(true) didn't turn it on");
            helper.runAfterDelay(12, () -> {
                // On, in the world: it looked, and found it is not on a ship.
                helper.assertTrue("not_on_ship".equals(lua.getStatus(clamp)) && !lua.isLocked(clamp), "on in the world: " + lua.getStatus(clamp));
                lua.setOn(clamp, false);
                helper.runAfterDelay(12, () -> {
                    helper.assertTrue(!lua.isOn(clamp) && "idle".equals(lua.getStatus(clamp)), "turned off: " + lua.getStatus(clamp));
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theStationCoreIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_700, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.StationPeripheral();
            var core = place(level, pos, ModBlocks.STATION_CORE.get(), com.voidreclaimer.station.StationCoreBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Station Core", "getName", "setName", "isAssembled", "assemble", "disassemble", "getPosition", "getFilledSlots", "getDronesCharging", "preview", "getChestSize",
                    "getBuilder", "sharedWith", "share", "unshare");
            lua.setName(core, "Relay Nine");
            helper.assertTrue("Relay Nine".equals(lua.getName(core)) && !lua.isAssembled(core) && lua.getFilledSlots(core) == 0, "a fresh core reads wrongly");
            core.setItem(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 4));
            helper.assertTrue(lua.getChestSize(core) == com.voidreclaimer.Config.CORE_CHEST_SLOTS.get() && ChestRead.filled(core.chest()).size() == 1
                    && ChestRead.filled(core.chest()).get(3).getCount() == 4, "the core's chest by CC: " + lua.getChestSize(core) + " slots, " + ChestRead.filled(core.chest()));
            core.clearContent();
            helper.assertTrue(lua.getPosition(core).get("x") == pos.getX() + 0.5, "position " + lua.getPosition(core));
            var preview = lua.preview(core);
            helper.assertTrue("assemble".equals(preview.get("action")) && "nothing".equals(preview.get("problem"))
                    && Integer.valueOf(com.voidreclaimer.Config.STATION_MAX_BLOCKS.get()).equals(preview.get("limit")), "a lone core's preview: " + preview);
            helper.assertTrue("nothing".equals(lua.assemble(core)), "assembling a lone core: " + lua.assemble(core));
            helper.assertTrue("not_assembled".equals(lua.disassemble(core)), "disassembling a core in the world: " + lua.disassemble(core));
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theStationAnchorIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(68_000, 80, 600);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.StationAnchorPeripheral();
            var anchor = place(level, pos, ModBlocks.STATION_ANCHOR.get(), com.voidreclaimer.station.StationAnchorBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Station Anchor", "getName", "setName", "isAssembled", "assemble", "disassemble", "getMaxBlocks", "getPosition", "preview",
                    "getEnergy", "getEnergyCapacity", "getEnergyUse", "getHold", "setHold", "isHolding", "getChestSize", "getBuilder", "sharedWith", "share", "unshare");
            anchor.energy().receiveEnergy(500, false);
            helper.assertTrue(lua.getEnergy(anchor) == 500 && lua.getEnergyCapacity(anchor) == com.voidreclaimer.Config.ANCHOR_FE_BUFFER.get()
                    && lua.getEnergyUse(anchor) == com.voidreclaimer.Config.ANCHOR_FE_UPKEEP.get(), "the reserve reads " + lua.getEnergy(anchor) + " of " + lua.getEnergyCapacity(anchor) + ", use " + lua.getEnergyUse(anchor));
            helper.assertTrue(lua.getHold(anchor) && !lua.isHolding(anchor), "a charged Anchor in the world: switch " + lua.getHold(anchor) + ", holding " + lua.isHolding(anchor));
            lua.setHold(anchor, false);
            helper.assertTrue(!lua.getHold(anchor), "the switch did not turn");
            lua.setName(anchor, "Waystone");
            helper.assertTrue("Waystone".equals(lua.getName(anchor)) && !lua.isAssembled(anchor), "a fresh anchor reads wrongly");
            helper.assertTrue(lua.getMaxBlocks(anchor) == com.voidreclaimer.Config.ANCHOR_MAX_BLOCKS.get(), "max blocks " + lua.getMaxBlocks(anchor));
            helper.assertTrue(lua.getPosition(anchor).get("x") == pos.getX() + 0.5, "position " + lua.getPosition(anchor));
            helper.assertTrue("nothing".equals(lua.preview(anchor).get("problem")), "a lone anchor's preview: " + lua.preview(anchor));
            helper.assertTrue("nothing".equals(lua.assemble(anchor)), "assembling a lone anchor: " + lua.assemble(anchor));
            helper.assertTrue("not_assembled".equals(lua.disassemble(anchor)), "disassembling an anchor in the world: " + lua.disassemble(anchor));
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A computer at a station edits its shared-marker list by name, as the builder does at its screen: a Core's and an Anchor's alike.
     * Sharing twice, or unsharing one not on it, changes nothing; a name never seen on the server and a station with no builder are
     * errors.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aComputerSharesAStationsMarker(GameTestHelper helper) {
        BlockPos corePos = new BlockPos(60_700, 80, 400);
        BlockPos anchorPos = new BlockPos(60_700, 80, 410);
        TestAreas.inLoadedArea(helper, corePos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer friend = TestPlayers.joinAs(helper, java.util.UUID.nameUUIDFromBytes("vr_cc_share".getBytes()), "vr_cc_share");
            java.util.UUID builder = java.util.UUID.nameUUIDFromBytes("vr_cc_share_builder".getBytes());
            var coreLua = new com.voidreclaimer.compat.cc.StationPeripheral();
            var anchorLua = new com.voidreclaimer.compat.cc.StationAnchorPeripheral();
            var core = place(level, corePos, ModBlocks.STATION_CORE.get(), com.voidreclaimer.station.StationCoreBlockEntity.class);
            var anchor = place(level, anchorPos, ModBlocks.STATION_ANCHOR.get(), com.voidreclaimer.station.StationAnchorBlockEntity.class);
            // A computer the builder placed (CCComputerPlacerGameTests places them by hand and tries other placers).
            BlockPos computerPos = corePos.east(2);
            var placed = place(level, computerPos, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("computercraft", "computer_normal")), BlockEntity.class);
            placed.setData(com.voidreclaimer.registry.ModAttachments.COMPUTER_PLACER, builder);
            TestComputer computer = new TestComputer("computer", CCComputerPlacerGameTests.start(placed));
            String found;
            try {
                String noBuilder = refusal(() -> coreLua.share(core, computer, "vr_cc_share"));
                core.setOwner(builder);
                anchor.setOwner(builder);
                boolean coreShared = coreLua.share(core, computer, "VR_CC_SHARE") && !coreLua.share(core, computer, "vr_cc_share")
                        && coreLua.sharedWith(core).equals(java.util.List.of("vr_cc_share")) && core.sharedWith().equals(java.util.List.of(friend.getUUID()));
                String unknown = refusal(() -> coreLua.share(core, computer, "vr_cc_never_seen"));
                String offline = refusal(() -> coreLua.unshare(core, computer, "vr_cc_never_seen"));
                boolean coreUnshared = coreLua.unshare(core, computer, "vr_cc_share") && !coreLua.unshare(core, computer, "vr_cc_share") && coreLua.sharedWith(core).isEmpty();
                boolean anchorShared = anchorLua.share(anchor, computer, "vr_cc_share") && anchorLua.sharedWith(anchor).equals(java.util.List.of("vr_cc_share"))
                        && anchorLua.unshare(anchor, computer, "vr_cc_share") && anchor.sharedWith().isEmpty();
                coreLua.share(core, computer, "vr_cc_share");
                core.setOwner(builder);
                boolean sameBuilderKeeps = core.sharedWith().size() == 1;
                core.setOwner(java.util.UUID.nameUUIDFromBytes("vr_cc_share_other".getBytes()));
                boolean newBuilderClears = core.sharedWith().isEmpty();
                found = noBuilder == null ? "a station with no builder took a share"
                        : !coreShared ? "the Core's list by CC: " + coreLua.sharedWith(core)
                        : unknown == null ? "a player not online was shared"
                        : offline == null ? "unsharing a name on no list raised no error"
                        : !coreUnshared ? "unsharing on the Core: " + coreLua.sharedWith(core)
                        : !anchorShared ? "the Anchor's list by CC: " + anchorLua.sharedWith(anchor)
                        : !sameBuilderKeeps ? "setting the same builder again lost the list"
                        : !newBuilderClears ? "a new builder kept the old builder's list: " + core.sharedWith() : null;
            } catch (dan200.computercraft.api.lua.LuaException e) {
                found = "refused: " + e.getMessage();
            }
            TestPlayers.remove(friend);
            level.setBlock(corePos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(anchorPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(computerPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(found == null, found);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theHoloProjectorIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_868, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloPeripheral lua = new HoloPeripheral();
            HoloProjectorBlockEntity holo = HoloGameTests.place(level, pos);
            requireMethods(helper, Lookup.of(level, pos), "Holo Projector", "getLines", "getLine", "setLine", "setLines", "clear", "setColor",
                    "getScale", "setScale", "getHeight", "setHeight", "setBillboard", "setModel", "setBody", "setGlobe", "setShip", "setMap", "setNetworkMap", "setContactMap", "getModel", "getMode", "getSource", "setSource", "getSources", "getSize",
                    "getModes", "setMode");
            try {
                Object[] written = lua.setLine(holo, new ObjectArguments(2.0, "two", "red")).getResult();
                helper.assertTrue(Boolean.TRUE.equals(written[0]), "setLine refused");
                helper.assertTrue("two".equals(lua.getLine(holo, 2)), "lines count from 1 in Lua: " + lua.getLines(holo));
                helper.assertTrue(holo.display().lines().get(1).color() == DyeColor.RED.getTextColor(), "the dye name was not used");
                Object[] past = lua.setLine(holo, new ObjectArguments(9.0, "no")).getResult();
                helper.assertTrue(Boolean.FALSE.equals(past[0]) && "no_such_line".equals(past[1]), "line 9 " + Arrays.toString(past));
                lua.setColor(holo, new ObjectArguments("#123456"));
                helper.assertTrue(holo.display().color() == 0x123456, "setColor " + holo.display().color());
                boolean refused = false;
                try {
                    lua.setColor(holo, new ObjectArguments("plaid"));
                } catch (LuaException e) {
                    refused = true;
                }
                helper.assertTrue(refused, "setColor took a colour that is none");
            } catch (LuaException e) {
                throw new IllegalStateException(e);
            }
            helper.assertTrue(lua.setModel(holo, "entity/mining_probe"), "setModel refused a good id");
            helper.assertTrue("void_reclaimer:entity/mining_probe".equals(lua.getModel(holo)), "a bare model id is ours: " + lua.getModel(holo));
            helper.assertTrue("model".equals(lua.getMode(holo)), "getMode " + lua.getMode(holo));
            helper.assertTrue(!lua.setModel(holo, "Not An Id"), "setModel took a malformed id");
            helper.assertTrue(Boolean.TRUE.equals(lua.setGlobe(holo, "earth").getResult()[0]), "setGlobe refused earth");
            Object[] mars = lua.setGlobe(holo, "mars").getResult();
            helper.assertTrue(Boolean.FALSE.equals(mars[0]) && "unknown_globe".equals(mars[1]), "setGlobe " + Arrays.toString(mars));
            helper.assertTrue("globe".equals(lua.getMode(holo)), "getMode " + lua.getMode(holo));
            lua.setShip(holo);
            helper.assertTrue("ship".equals(lua.getMode(holo)), "getMode " + lua.getMode(holo));
            lua.setMap(holo);
            helper.assertTrue("map".equals(lua.getMode(holo)), "getMode " + lua.getMode(holo));
            lua.setBody(holo);
            helper.assertTrue("body".equals(lua.getMode(holo)), "getMode " + lua.getMode(holo));
            helper.assertTrue(lua.getModel(holo) == null, "a body has no model id");
            lua.setLines(holo, Map.of(1.0, "a", 2.0, "b"));
            helper.assertTrue(lua.getLines(holo).equals(List.of("a", "b")), "setLines " + lua.getLines(holo));
            lua.clear(holo);
            helper.assertTrue(lua.getLines(holo).isEmpty(), "clear " + lua.getLines(holo));
            try {
                lua.setScale(holo, 99);
                helper.assertTrue(lua.getScale(holo) == HoloDisplay.MAX_SCALE, "setScale " + lua.getScale(holo));
                lua.setHeight(holo, 2);
                helper.assertTrue(lua.getHeight(holo) == 2, "setHeight " + lua.getHeight(holo));
            } catch (LuaException e) {
                throw new IllegalStateException(e);
            }
            // n1201a-g-cc-holo-facing: 0/0 in Lua comes here as NaN, which the range let through and the picture vanished.
            String scaleNaN = refusal(() -> lua.setScale(holo, Double.NaN));
            helper.assertTrue("bad argument #1 (number expected, got nan)".equals(scaleNaN) && lua.getScale(holo) == HoloDisplay.MAX_SCALE,
                    "setScale(0/0): refused with " + scaleNaN + ", scale now " + lua.getScale(holo));
            String heightNaN = refusal(() -> lua.setHeight(holo, Double.NaN));
            helper.assertTrue("bad argument #1 (number expected, got nan)".equals(heightNaN) && lua.getHeight(holo) == 2,
                    "setHeight(0/0): refused with " + heightNaN + ", height now " + lua.getHeight(holo));
            lua.setBillboard(holo, false);
            helper.assertTrue(!holo.display().billboard(), "setBillboard");
            helper.assertTrue("text".equals(lua.getMode(holo)), "getMode " + lua.getMode(holo));
            helper.assertTrue(lua.getSources(holo).contains("void_reclaimer:clock"), "getSources " + lua.getSources(holo));
            Object[] unknown = lua.setSource(holo, "void_reclaimer:nope").getResult();
            helper.assertTrue(Boolean.FALSE.equals(unknown[0]) && "text".equals(lua.getMode(holo)), "an unknown source was taken");
            Object[] known = lua.setSource(holo, "clock").getResult();
            helper.assertTrue(Boolean.TRUE.equals(known[0]) && "readout".equals(lua.getMode(holo)), "a bare id means our namespace");
            helper.assertTrue("void_reclaimer:clock".equals(lua.getSource(holo)), "getSource " + lua.getSource(holo));
            helper.assertTrue(!lua.getLines(holo).isEmpty(), "the readout composed nothing");
            // i167: a program chooses any registered mode, an addon's too, as setSource chooses a readout.
            String tally = GameTestPack.TALLY.location().toString();
            helper.assertTrue(lua.getModes(holo).equals(List.of("body", "globe", "map", "model", "readout", "scene", "ship", "text", tally)), "getModes " + lua.getModes(holo));
            GameTestPack.TALLIES.remove(pos);
            Object[] addon = lua.setMode(holo, tally, java.util.Optional.of("east")).getResult();
            helper.assertTrue(Boolean.TRUE.equals(addon[0]) && tally.equals(lua.getMode(holo)) && "east".equals(holo.subject()) && lua.getLines(holo).equals(List.of("tally 1")),
                    "setMode for an addon's mode: " + Arrays.toString(addon) + ", mode " + lua.getMode(holo) + ", subject " + holo.subject() + ", lines " + lua.getLines(holo));
            Object[] gone = lua.setMode(holo, "removed_addon:radar", java.util.Optional.empty()).getResult();
            helper.assertTrue(Boolean.FALSE.equals(gone[0]) && "unknown_mode".equals(gone[1]) && tally.equals(lua.getMode(holo)), "a mode that is not registered: " + Arrays.toString(gone) + ", mode " + lua.getMode(holo));
            Object[] bare = lua.setMode(holo, "tally", java.util.Optional.empty()).getResult();
            helper.assertTrue(Boolean.FALSE.equals(bare[0]) && "unknown_mode".equals(bare[1]), "a bare id is ours, and we have no tally: " + Arrays.toString(bare));
            Object[] longOne = lua.setMode(holo, tally, java.util.Optional.of("x".repeat(HoloPeripheral.MAX_SUBJECT + 1))).getResult();
            helper.assertTrue(Boolean.FALSE.equals(longOne[0]) && "bad_subject".equals(longOne[1]) && "east".equals(holo.subject()), "a subject too long: " + Arrays.toString(longOne) + ", subject " + holo.subject().length() + " long");
            Object[] full = lua.setMode(holo, tally, java.util.Optional.of("x".repeat(HoloPeripheral.MAX_SUBJECT))).getResult();
            helper.assertTrue(Boolean.TRUE.equals(full[0]) && holo.subject().length() == HoloPeripheral.MAX_SUBJECT, "the longest subject: " + Arrays.toString(full));
            // The built-in modes are set up as their own functions set them.
            Object[] noModel = lua.setMode(holo, "model", java.util.Optional.empty()).getResult();
            helper.assertTrue(Boolean.FALSE.equals(noModel[0]) && "bad_subject".equals(noModel[1]) && tally.equals(lua.getMode(holo)), "model with no id: " + Arrays.toString(noModel) + ", mode " + lua.getMode(holo));
            Object[] model = lua.setMode(holo, "model", java.util.Optional.of("entity/mining_probe")).getResult();
            helper.assertTrue(Boolean.TRUE.equals(model[0]) && "void_reclaimer:entity/mining_probe".equals(lua.getModel(holo)), "model by setMode: " + Arrays.toString(model) + ", " + lua.getModel(holo));
            Object[] noGlobe = lua.setMode(holo, "globe", java.util.Optional.of("mars")).getResult();
            helper.assertTrue(Boolean.FALSE.equals(noGlobe[0]) && "unknown_globe".equals(noGlobe[1]) && "model".equals(lua.getMode(holo)), "globe mars: " + Arrays.toString(noGlobe) + ", mode " + lua.getMode(holo));
            Object[] globe = lua.setMode(holo, "void_reclaimer:globe", java.util.Optional.of("dyson")).getResult();
            helper.assertTrue(Boolean.TRUE.equals(globe[0]) && "globe".equals(lua.getMode(holo)) && "dyson".equals(holo.subject()), "globe by its whole id: " + Arrays.toString(globe) + ", mode " + lua.getMode(holo));
            Object[] noMap = lua.setMode(holo, "map", java.util.Optional.of("treasure")).getResult();
            helper.assertTrue(Boolean.FALSE.equals(noMap[0]) && "bad_subject".equals(noMap[1]) && "globe".equals(lua.getMode(holo)), "map treasure: " + Arrays.toString(noMap) + ", mode " + lua.getMode(holo));
            Object[] network = lua.setMode(holo, "map", java.util.Optional.of("network")).getResult();
            helper.assertTrue(Boolean.TRUE.equals(network[0]) && holo.display().showsNetwork(), "map network: " + Arrays.toString(network));
            Object[] contacts = lua.setMode(holo, "map", java.util.Optional.of("contacts")).getResult();
            helper.assertTrue(Boolean.TRUE.equals(contacts[0]) && holo.display().showsContacts(), "map contacts: " + Arrays.toString(contacts));
            Object[] map = lua.setMode(holo, "map", java.util.Optional.empty()).getResult();
            helper.assertTrue(Boolean.TRUE.equals(map[0]) && "map".equals(lua.getMode(holo)) && !holo.display().showsNetwork() && !holo.display().showsContacts(), "a plain map: " + Arrays.toString(map));
            // Ours with no subject take none: one given is dropped, not kept where a later mode would read it.
            for (String plain : List.of("body", "ship", "text", "readout")) {
                Object[] set = lua.setMode(holo, plain, java.util.Optional.of("east")).getResult();
                helper.assertTrue(Boolean.TRUE.equals(set[0]) && plain.equals(lua.getMode(holo)) && holo.subject().isEmpty(), "setMode " + plain + ": " + Arrays.toString(set) + ", mode " + lua.getMode(holo) + ", subject " + holo.subject());
            }
            helper.assertTrue("void_reclaimer:clock".equals(lua.getSource(holo)) && !lua.getLines(holo).isEmpty(), "readout by setMode keeps the source and composes: " + lua.getSource(holo) + ", " + lua.getLines(holo));
            Object[] size = lua.getSize(holo).getResult();
            helper.assertTrue(Integer.valueOf(HoloDisplay.MAX_LINES).equals(size[0]) && Integer.valueOf(HoloDisplay.MAX_CHARS).equals(size[1]), "getSize");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theCrewStationIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_861_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            com.voidreclaimer.compat.cc.CrewStationPeripheral lua = new com.voidreclaimer.compat.cc.CrewStationPeripheral();
            var station = place(level, pos, ModBlocks.CREW_STATION.get(), com.voidreclaimer.ship.CrewStationBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Crew Station", "getSitter", "isFlying", "hasHelm");
            helper.assertTrue(lua.getSitter(station) == null && !lua.isFlying(station) && !lua.hasHelm(station), "an empty station on no vessel reads as manned");
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** A Wall Shelf tells what is on each place, counted from 1, and how many places it has. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theShelfIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_737_000, 80, 12_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.ShelfPeripheral();
            for (var block : List.of(ModBlocks.WALL_SHELF.get(), ModBlocks.TOOL_HOOKS.get())) {
                var shelf = place(level, pos, block, com.voidreclaimer.hull.ShelfBlockEntity.class);
                requireMethods(helper, Lookup.of(level, pos), "Shelf", "getPlaces", "getItems", "getUnread");
                helper.assertTrue(lua.getPlaces(shelf) == block.layout().places() && lua.getItems(shelf).isEmpty() && lua.getUnread(shelf) == 0, "an empty one has " + lua.getItems(shelf));
                shelf.slots().setStackInSlot(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CLOCK, 9));
                helper.assertTrue(java.util.Map.of(4, java.util.Map.of("name", "minecraft:clock", "displayName", "Clock", "count", 9)).equals(lua.getItems(shelf)), "with a clock on the fourth place it has " + lua.getItems(shelf));
                shelf.clearContent();
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** A Table tells what lies on it, and nil for nothing. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theTableIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_871_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.TablePeripheral();
            var table = place(level, pos, ModBlocks.TABLE.get(), com.voidreclaimer.hull.TableBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Table", "getItem");
            helper.assertTrue(lua.getItem(table).getResult()[0] == null, "an empty table has " + Arrays.toString(lua.getItem(table).getResult()));
            table.slot().setStackInSlot(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CLOCK));
            helper.assertTrue(java.util.Map.of("name", "minecraft:clock", "displayName", "Clock").equals(lua.getItem(table).getResult()[0]), "a table with a clock has " + Arrays.toString(lua.getItem(table).getResult()));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void thePoweredPressIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_916_160, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.PoweredPressPeripheral();
            var press = place(level, pos, ModBlocks.POWERED_PRESS.get(), com.voidreclaimer.machine.press.PoweredPressBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Powered Press", "getStatus", "getProgress", "getEnergy", "getEnergyCapacity", "getDust", "getDustCapacity", "isEnabled", "setEnabled");
            press.energy().receiveEnergy(6_000, false);
            press.fluids().fill(com.voidreclaimer.dust.DustFluid.stack(com.voidreclaimer.dust.DustKinds.METALLIC, 3f), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            press.items().insertItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT), false);
            helper.assertTrue(lua.getEnergy(press) == 6_000 && lua.getEnergyCapacity(press) == 192_000, "it reads as holding " + lua.getEnergy(press) + " of " + lua.getEnergyCapacity(press) + " FE");
            helper.assertTrue(lua.getDust(press).equals(java.util.Map.of(com.voidreclaimer.dust.DustKinds.METALLIC.toString(), 3.0)) && lua.getDustCapacity(press) == 16, "its dust reads as " + lua.getDust(press));
            helper.runAfterDelay(10, () -> {
                double at = lua.getProgress(press);
                helper.assertTrue(lua.getStatus(press).equals("pressing") && at > 0 && at < 1, "at work it reads as " + lua.getStatus(press) + " at " + at);
                lua.setEnabled(press, false);
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(!lua.isEnabled(press) && lua.getStatus(press).equals("switched_off") && lua.getProgress(press) <= at + 0.05, "switched off it reads as " + lua.getStatus(press) + " at " + lua.getProgress(press));
                    level.removeBlock(pos, false);
                    helper.succeed();
                });
            });
        });
    }

    /** A Recycler tells what it does and what it holds, a computer switches it, and CC's own pushFluid sends its dust to a Dust Tank. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theRecyclerIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_777_480, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.RecyclerPeripheral();
            level.removeBlock(pos, false);
            level.removeBlock(pos.east(), false);
            var recycler = place(level, pos, ModBlocks.RECYCLER.get(), com.voidreclaimer.recycler.RecyclerBlockEntity.class);
            var tank = place(level, pos.east(), ModBlocks.DUST_TANK.get(), com.voidreclaimer.dust.DustTankBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Recycler", "getStatus", "getProgress", "getEnergy", "getEnergyCapacity", "getDust", "getDustCapacity", "isEnabled", "setEnabled");
            recycler.energy().receiveEnergy(6_000, false);
            helper.assertTrue(lua.getEnergy(recycler) == 6_000 && lua.getEnergyCapacity(recycler) == 96_000, "it reads as holding " + lua.getEnergy(recycler) + " of " + lua.getEnergyCapacity(recycler) + " FE");
            recycler.items().insertItem(0, new ItemStack(com.voidreclaimer.registry.ModItems.RELIC_SCRAP.get()), false);
            helper.startSequence().thenIdle(10).thenExecute(() -> {
                double at = lua.getProgress(recycler);
                helper.assertTrue(lua.getStatus(recycler).equals("recycling") && at > 0 && at < 1, "at work it reads as " + lua.getStatus(recycler) + " at " + at);
                lua.setEnabled(recycler, false);
            }).thenIdle(45).thenExecute(() -> {
                helper.assertTrue(!lua.isEnabled(recycler) && lua.getStatus(recycler).equals("switched_off") && lua.getDust(recycler).isEmpty(), "switched off it reads as " + lua.getStatus(recycler));
                lua.setEnabled(recycler, true);
            }).thenIdle(45).thenExecute(() -> {
                Map<String, Double> dust = lua.getDust(recycler);
                float total = recycler.dust().total();
                helper.assertTrue(lua.getStatus(recycler).equals("empty") && total > 0f && Math.abs(dust.values().stream().mapToDouble(d -> d).sum() - total) < 1e-3
                        && lua.getDustCapacity(recycler) == com.voidreclaimer.dust.DustTankBlockEntity.capacity(), "done, it reads as " + lua.getStatus(recycler) + " with " + dust);
                for (int kind = 0; kind < dust.size(); kind++) {
                    pushFluid(level, pos, pos.east());
                }
                helper.assertTrue(recycler.dust().total() < 0.05f && Math.abs(tank.held().total() - total) < 0.05f, "a computer sent " + tank.held().amounts() + " of " + total + " and left " + recycler.dust().amounts());
                tank.clearContent();
                level.removeBlock(pos, false);
                level.removeBlock(pos.east(), false);
            }).thenSucceed();
        });
    }

    /** Calls CC's own {@code pushFluid} on the block at {@code from}, for the one at {@code to}, as a computer wired to both does; its main-thread task runs here. */
    private static void pushFluid(ServerLevel level, BlockPos from, BlockPos to) {
        var target = Lookup.whole(level, to).peripheral;
        var source = Lookup.whole(level, from).peripheral;
        var computer = new TestComputer("push_test") {
            @Override
            public dan200.computercraft.api.peripheral.IPeripheral getAvailablePeripheral(String name) {
                return name.equals("tank") ? target : null;
            }
        };
        try {
            source.callMethod(computer, task -> {
                task.execute();
                return 1;
            }, Arrays.asList(source.getMethodNames()).indexOf("pushFluid"), new ObjectArguments("tank"));
        } catch (LuaException e) {
            throw new IllegalStateException("pushFluid", e);
        }
    }

    /** An Intake tells what it does, how fast and into what: with no tank beside it, and then with one. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theIntakeIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_871_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.IntakePeripheral();
            var intake = place(level, pos, ModBlocks.INTAKE.get(), com.voidreclaimer.hull.IntakeBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Intake", "getStatus", "getRate", "getKind", "hasTank");
            helper.assertTrue(!lua.hasTank(intake) && lua.getRate(intake) == 0 && lua.getKind(intake).getResult()[0] == null, "an Intake alone reads as scooping");
            level.setBlock(pos.below(), ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
            helper.assertTrue(lua.hasTank(intake), "an Intake on a Dust Tank says it has no tank");
            helper.runAfterDelay(25, () -> {
                String status = lua.getStatus(intake);
                helper.assertTrue(status.equals("no_cloud") || status.equals("still"), "an Intake that stands still on a tank is " + status);
                level.removeBlock(pos, false);
                level.removeBlock(pos.below(), false);
                helper.succeed();
            });
        });
    }

    /** A Suit Rack lists the set on it, by its lower half. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSuitRackIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_731_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.SuitRackPeripheral();
            var rack = place(level, pos, ModBlocks.SUIT_RACK.get(), com.voidreclaimer.hull.SuitRackBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Suit Rack", "getSet");
            helper.assertTrue(lua.getSet(rack).isEmpty(), "an empty rack has " + lua.getSet(rack));
            rack.hang(java.util.List.of(new com.voidreclaimer.body.ModuleSet.Piece(new com.voidreclaimer.body.BodyData.Mount("core", com.voidreclaimer.api.body.ModuleKind.TOOL, 0),
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CLOCK))));
            helper.assertTrue(java.util.List.of(java.util.Map.of("name", "minecraft:clock", "displayName", "Clock", "socket", "core")).equals(lua.getSet(rack)), "a rack with a clock has " + lua.getSet(rack));
            rack.clearContent();
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A Wall Screen has a Video Screen's functions and its own: a script reads, sets and lists its pictures, and a name it does not have is an error. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theWallScreenIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_871_050, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.WallScreenPeripheral();
            var screen = place(level, pos, ModBlocks.WALL_SCREEN.get(), com.voidreclaimer.shipcam.WallScreenBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Wall Screen", "getPicture", "setPicture", "getPictures", "getFeed", "setFeed", "getCameras");
            try {
                for (String name : lua.getPictures(screen)) {
                    lua.setPicture(screen, name);
                    helper.assertTrue(name.equals(lua.getPicture(screen)), "set to " + name + " it shows " + lua.getPicture(screen));
                }
                lua.setPicture(screen, "chart");
                lua.setPicture(screen, "no such picture");
                helper.fail("a picture it does not have was taken");
            } catch (dan200.computercraft.api.lua.LuaException expected) {
                helper.assertTrue("chart".equals(lua.getPicture(screen)), "after an error it shows " + lua.getPicture(screen) + ": " + expected.getMessage());
            }
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theHelmIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HelmPeripheral lua = new HelmPeripheral();
            HelmBlockEntity helm = place(level, pos, ModBlocks.HELM.get(), HelmBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Helm", "isOnShip", "getPilot", "getCrew", "giveControls", "getThrusterCount", "getTranslation", "getRotation", "getSupplies",
                    "getVelocity", "getSpin", "getAttitude", "getVesselName", "isDocked", "getDockedTo", "getApproach", "isParked", "setParked", "getMatchedVessel", "matchNearestVessel", "clearMatchedVessel",
                    "setInput", "setDampener", "setRcsLock", "clearInput", "getInput", "hasControl", "faceDirection", "faceVelocity", "holdPosition", "getPosition", "getBlackHoles", "getOrbit", "matchVelocity", "approachDock", "getAutopilot", "clearAutopilot",
                    "setOnScriptLoss", "getOnScriptLoss", "isHoldingAfterScriptLoss", "getScriptTimeout", "getEnergy", "getEnergyCapacity", "getPilotCharge");
            helper.assertTrue(lua.getEnergy(helm) == 0 && lua.getPilotCharge(helm) == 0.0, "a new Helm holds " + lua.getEnergy(helm) + " FE");
            helper.assertTrue(lua.getEnergyCapacity(helm) == com.voidreclaimer.Config.HELM_FE_BUFFER.get(), "the Helm's buffer reads " + lua.getEnergyCapacity(helm));
            helm.power().receiveEnergy(400, false);
            helper.assertTrue(lua.getEnergy(helm) == 400, "the Helm's energy reads " + lua.getEnergy(helm));
            helper.assertTrue(!lua.isOnShip(helm) && lua.getPilot(helm) == null && lua.getCrew(helm).isEmpty() && lua.getThrusterCount(helm) == 0, "a Helm in the world reads as a ship");
            Object[] given = lua.giveControls(helm, "vrNobody").getResult();
            helper.assertTrue(java.util.Arrays.equals(given, new Object[] {false, "no_vessel"}), "a Helm in the world gave the controls: " + java.util.Arrays.toString(given));
            helper.assertTrue(lua.getApproach(helm) == null, "a Helm in the world sees a clamp");
            helper.assertTrue(lua.getVesselName(helm) == null && !lua.isDocked(helm) && lua.getDockedTo(helm) == null, "a Helm in the world names a vessel");
            helper.assertTrue(lua.getTranslation(helm).size() == 6 && lua.getRotation(helm).size() == 6, "six axes each way");
            helper.assertTrue(lua.getVelocity(helm).get("speed") == 0.0 && lua.getSpin(helm).size() == 3 && lua.getAttitude(helm).get("heading") == 0.0,
                    "a Helm in the world is still and level");
            helper.assertTrue(lua.getMatchedVessel(helm) == null && !lua.matchNearestVessel(helm), "a Helm in the world matches a vessel");
            helper.assertTrue(!lua.isParked(helm), "a new Helm is parked");
            lua.setParked(helm, true);
            net.minecraft.nbt.CompoundTag saved = helm.saveWithoutMetadata(level.registryAccess());
            lua.setParked(helm, false);
            helper.assertTrue(!lua.isParked(helm), "the parking hold did not go off");
            helm.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(lua.isParked(helm), "the parking hold was not saved with the Helm");
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * The reviewer's list of n1112l (2026-11-12): a Helm on no ship tells its command's end, naming no vessel, and a Helm that is
     * gone tells nothing more. A script gives a Helm in the world {@code faceDirection} (kept, and nothing flies), then ends it:
     * {@code cleared}, once, with no vessel. It gives {@code faceVelocity} and the Helm's block is broken: nothing is told of that
     * (a command goes with its Helm), and a call that still reaches the old block entity, as a computer's queued task could, tells
     * nothing either.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHelmOnNoShipTellsItsEndsAndAGoneOneNone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_600, 80, 600);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HelmPeripheral lua = new HelmPeripheral();
            TestComputer computer = new TestComputer("back");
            TestEventListeners.WATCHED_HELMS.add(pos);
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> pos.equals(event.getHelm()));
            try {
                HelmBlockEntity helm = place(level, pos, ModBlocks.HELM.get(), HelmBlockEntity.class);
                boolean kept = lua.faceDirection(helm, computer, 0, 0, -1);
                helper.assertTrue(kept && !lua.hasControl(helm, computer), "on no ship faceDirection was kept " + kept + ", and the script flies " + lua.hasControl(helm, computer));
                boolean cleared = lua.clearAutopilot(helm, computer);
                List<String> told = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> pos.equals(event.getHelm()))
                        .map(event -> event.getCommand() + " " + event.getReason() + " " + event.getShip() + " " + (event.getLevel() == level)).toList();
                helper.assertTrue(cleared && told.equals(List.of("faceDirection cleared null true")),
                        "a Helm on no ship, its command cleared (" + cleared + "): the game bus was told " + told);
                helper.assertTrue(lua.faceVelocity(helm, computer), "on no ship faceVelocity was not kept");
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(helm.isRemoved(), "the Helm's block was broken and its block entity stands");
                lua.clearAutopilot(helm, computer);
                List<String> after = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> pos.equals(event.getHelm()))
                        .map(event -> event.getCommand() + " " + event.getReason()).toList();
                helper.assertTrue(after.equals(List.of("faceDirection cleared")),
                        "the Helm broken under faceVelocity, then a call to the gone Helm: the game bus was told " + after);
                helper.succeed();
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("faceDirection was refused: " + e.getMessage());
            } finally {
                TestEventListeners.WATCHED_HELMS.remove(pos);
                TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> pos.equals(event.getHelm()));
            }
        });
    }

    /**
     * {@code debug helm at <pos>} (p1116-debug-helm-scripts): a Helm nobody sits at, named by where it stands, says who flies it. A new
     * one: nobody, coasting. A computer that set input and gave a command: its script, the computer by id and side, the command, its axes
     * and its dead man's switch. Let go: nobody again, with no script lines. A spot with no Helm says so.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theDebugHelmAtAPositionNamesTheScriptFlyingIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(60_600, 80, 1_200);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            net.minecraft.server.MinecraftServer server = level.getServer();
            HelmPeripheral lua = new HelmPeripheral();
            TestComputer computer = new TestComputer("back");
            HelmBlockEntity helm = place(level, pos, ModBlocks.HELM.get(), HelmBlockEntity.class);
            String at = "void_reclaimer debug helm at " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
            try {
                String fresh = String.join("\n", AeronauticsGameTests.command(server, level, pos, at));
                helper.assertTrue(fresh.contains("Flown by nobody: coasting") && fresh.contains("Nothing steered yet") && !fresh.contains("Script:"),
                        "a new Helm reads: " + fresh);
                lua.setInput(helm, computer, 0.5, 0, 0, 0, 0, -0.25);
                lua.faceDirection(helm, computer, 0, 0, -1);
                String flown = String.join("\n", AeronauticsGameTests.command(server, level, pos, at));
                helper.assertTrue(flown.contains("A computer's script, on no vessel") && flown.contains("Script: computer -1 (its back)")
                                && flown.contains("command faceDirection") && flown.contains("surge 0.50") && flown.contains("yaw -0.25")
                                && flown.matches("(?s).*Dead man's switch: \\d+ of \\d+ ticks left.*"),
                        "a Helm a computer flies reads: " + flown);
                lua.clearInput(helm, computer);
                String after = String.join("\n", AeronauticsGameTests.command(server, level, pos, at));
                helper.assertTrue(after.contains("Flown by nobody") && !after.contains("Script:"), "a Helm let go reads: " + after);
                BlockPos empty = pos.above(3);
                String none = String.join("\n", AeronauticsGameTests.command(server, level, pos,
                        "void_reclaimer debug helm at " + empty.getX() + " " + empty.getY() + " " + empty.getZ()));
                helper.assertTrue(none.contains("No Helm at"), "a spot with no Helm reads: " + none);
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            } catch (LuaException e) {
                helper.fail("the script was refused: " + e.getMessage());
            }
        });
    }

    /** A computer reads and sets where a Fabricator pays a job from and where what it makes goes; a word it does not know is an error. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aComputerSetsWhereAFabricatorPaysAndPutsItsOutput(GameTestHelper helper) {
        BlockPos pos = new BlockPos(285_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Fabricator", "getPayMode", "setPayMode", "getOutputMode", "setOutputMode");
            try {
                helper.assertTrue("both".equals(lua.getPayMode(fabricator)) && "slots".equals(lua.getOutputMode(fabricator)),
                        "a new Fabricator reads " + lua.getPayMode(fabricator) + " and " + lua.getOutputMode(fabricator));
                lua.setPayMode(fabricator, "storage");
                lua.setOutputMode(fabricator, "storage");
                helper.assertTrue("storage".equals(lua.getPayMode(fabricator)) && "storage".equals(lua.getOutputMode(fabricator)), "the modes did not change");
                lua.setPayMode(fabricator, "body");
                helper.assertTrue(fabricator.pay() == com.voidreclaimer.fabricator.PayFrom.BODY, "body was not set");
                boolean refused = false;
                try {
                    lua.setPayMode(fabricator, "nonsense");
                } catch (LuaException expected) {
                    refused = true;
                }
                boolean refusedOutput = false;
                try {
                    lua.setOutputMode(fabricator, "both");
                } catch (LuaException expected) {
                    refusedOutput = true;
                }
                helper.assertTrue(refused && refusedOutput && fabricator.pay() == com.voidreclaimer.fabricator.PayFrom.BODY, "a word it does not know was taken");
            } catch (LuaException e) {
                helper.fail("a valid mode was refused: " + e.getMessage());
                return;
            }
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** Any piece of a Strapped Fuel Tank answers for the whole of it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theStrappedTankIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_880_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.StrappedTankPeripheral();
            var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            level.setBlock(pos, air, 3);
            level.setBlock(pos.above(), air, 3);
            var tank = place(level, pos, ModBlocks.STRAPPED_FUEL_TANK.get(), com.voidreclaimer.hull.StrappedTankBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Strapped Fuel Tank", "getTank", "getFilled", "getPieces");
            helper.assertTrue(lua.getTank(tank).equals(java.util.Map.of("name", "minecraft:empty", "amount", 0, "capacity", 8000)) && lua.getPieces(tank) == 1,
                    "a new tank reads " + lua.getTank(tank));
            var upper = place(level, pos.above(), ModBlocks.STRAPPED_FUEL_TANK.get(), com.voidreclaimer.hull.StrappedTankBlockEntity.class);
            upper.handler().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(lua.getTank(tank).equals(java.util.Map.of("name", "minecraft:water", "amount", 4000, "capacity", 16_000)) && lua.getPieces(tank) == 2 && lua.getPieces(upper) == 2
                    && lua.getFilled(tank) == 0.25, "two pieces with four buckets read " + lua.getTank(tank) + ", " + lua.getFilled(tank));
            level.setBlock(pos, air, 3);
            level.setBlock(pos.above(), air, 3);
            helper.succeed();
        });
    }

    /** An Air Vent tells a computer its room's air, or where the hole is, and is set by one. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theAirVentIsAPeripheral(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_987_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.AirVentPeripheral();
            com.voidreclaimer.gametest.ships.AirlockRooms.shell(level, floor, 3, 2, 1);
            var vent = place(level, floor, ModBlocks.AIR_VENT.get(), com.voidreclaimer.hull.air.AirVentBlockEntity.class);
            requireMethods(helper, Lookup.of(level, floor), "Air Vent", "getAir", "getMode", "setMode");
            BlockPos hole = floor.east(3);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue("closed".equals(lua.getAir(vent).get("room")), "it reads " + lua.getAir(vent)))
                    .thenExecute(() -> {
                        vent.handler(null).fill(com.voidreclaimer.hull.air.RoomGas.OXYGEN.stack(250), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                        helper.assertTrue(lua.getAir(vent).equals(java.util.Map.of("room", "closed", "size", 6, "full", 600, "oxygen", 250L, "carbonDioxide", 0L, "vents", 1)),
                                "a closed room reads " + lua.getAir(vent));
                        helper.assertTrue(lua.getMode(vent).equals("fill"), "a new vent is set to " + lua.getMode(vent));
                        for (String mode : java.util.List.of("drain_oxygen", "drain_carbon_dioxide", "drain", "fill")) {
                            try {
                                lua.setMode(vent, mode);
                            } catch (dan200.computercraft.api.lua.LuaException e) {
                                helper.fail("setMode refused " + mode + ": " + e.getMessage());
                            }
                            helper.assertTrue(lua.getMode(vent).equals(mode), "set to " + mode + " it is " + lua.getMode(vent));
                        }
                        String error = "none";
                        try {
                            lua.setMode(vent, "blow");
                        } catch (dan200.computercraft.api.lua.LuaException e) {
                            error = e.getMessage();
                        }
                        helper.assertTrue(error.contains("unknown mode 'blow'"), "an unknown mode's error: " + error);
                        level.setBlock(hole, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue("open".equals(lua.getAir(vent).get("room")), "with a hole it reads " + lua.getAir(vent)))
                    .thenExecute(() -> {
                        var air = lua.getAir(vent);
                        com.voidreclaimer.gametest.ships.AirlockRooms.clear(level, floor);
                        helper.assertTrue(java.util.Map.of("x", hole.getX(), "y", hole.getY(), "z", hole.getZ()).equals(air.get("hole")) && air.get("oxygen").equals(250L)
                                && air.get("size").equals(0), "with a hole at " + hole.toShortString() + " it reads " + air);
                    })
                    .thenSucceed();
        });
    }

    /** The Dust Tank is a read-only peripheral: what it holds by kind id, its total, and the most it holds of a kind. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theDustTankIsAPeripheral(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_520, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.DustTankPeripheral();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            var tank = place(level, pos, ModBlocks.DUST_TANK.get(), com.voidreclaimer.dust.DustTankBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Dust Tank", "getDust", "getTotal", "getCapacity");
            helper.assertTrue(lua.getDust(tank).isEmpty() && lua.getTotal(tank) == 0.0, "a new tank reads empty: " + lua.getDust(tank));
            tank.dustSource().give(java.util.Map.of(com.voidreclaimer.dust.DustKinds.METALLIC, 12.5f, com.voidreclaimer.dust.DustKinds.ICE, 3f), false);
            var dust = lua.getDust(tank);
            helper.assertTrue(dust.size() == 2 && dust.get(com.voidreclaimer.dust.DustKinds.METALLIC.toString()) == 12.5
                    && dust.get(com.voidreclaimer.dust.DustKinds.ICE.toString()) == 3.0, "getDust: " + dust);
            helper.assertTrue(lua.getTotal(tank) == 15.5, "getTotal: " + lua.getTotal(tank));
            helper.assertTrue(lua.getCapacity(tank) == com.voidreclaimer.Config.DUST_TANK_CAPACITY.get(), "getCapacity: " + lua.getCapacity(tank));
            tank.clearContent();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A computer plans and queues a whole tree (step 3, trees): {@code planTree} says what it would take and make, {@code queueTree} queues
     * it as one job paid from the storage touching the Fabricator, with no owner and no body energy, and a cancel puts what the storage paid
     * back into it. What it can't plan answers {@code false}, why and a detail; a world that limits crafting to known recipes puts every
     * crafting pattern out of a computer's reach; a count below one raises an error.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "fabricator_tree_queue_full")
    public static void aComputerPlansAndQueuesATree(GameTestHelper helper) {
        BlockPos pos = new BlockPos(604_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            requireMethods(helper, Lookup.of(level, pos), "Fabricator", "planTree", "queueTree");
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(pos.east());
            chest.clearContent();
            chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_LOG, 2));
            var log = net.minecraft.world.item.Items.OAK_LOG;
            var gamerule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_LIMITED_CRAFTING);
            boolean limitedWas = gamerule.get();
            int queueWas = com.voidreclaimer.Config.FABRICATOR_QUEUE.get();
            try {
                lua.savePattern(fabricator, "oak_planks");
                lua.savePattern(fabricator, "chest");
                // The plan: three runs (two of planks, one chest), taking the two logs, making the chest.
                Object[] plan = lua.planTree(fabricator, "minecraft:chest", java.util.Optional.empty()).getResult();
                helper.assertTrue(plan.length == 2 && Boolean.TRUE.equals(plan[0]) && plan[1] instanceof Map<?, ?> table && ((Number) table.get("runs")).longValue() == 3
                                && ((List<?>) table.get("steps")).size() == 2 && ((Number) table.get("ticks")).intValue() == 3 * com.voidreclaimer.Config.FABRICATOR_CRAFT_TICKS.get()
                                && ((List<?>) table.get("takes")).toString().contains("minecraft:oak_log") && ((List<?>) table.get("makes")).toString().contains("minecraft:chest"),
                        "planTree: " + Arrays.toString(plan));
                helper.assertTrue(chest.countItem(log) == 2 && fabricator.jobs().isEmpty(), "planning took something");
                // The steps come ingredients first: the planks (a run makes four, two runs), then the chest.
                List<?> steps = (List<?>) ((Map<?, ?>) plan[1]).get("steps");
                helper.assertTrue(steps.get(0) instanceof Map<?, ?> first && "minecraft:oak_planks".equals(first.get("recipe")) && "minecraft:oak_planks".equals(first.get("name"))
                                && ((Number) first.get("made")).intValue() == 4 && ((Number) first.get("runs")).longValue() == 2
                                && steps.get(1) instanceof Map<?, ?> last && "minecraft:chest".equals(last.get("recipe")) && ((Number) last.get("runs")).longValue() == 1,
                        "the steps: " + steps);
                // What can't be planned says why.
                Object[] none = lua.planTree(fabricator, "minecraft:diamond", java.util.Optional.empty()).getResult();
                helper.assertTrue(none.length == 3 && Boolean.FALSE.equals(none[0]) && "no_pattern".equals(none[1]) && none[2] instanceof Map<?, ?> detail
                        && "minecraft:diamond".equals(detail.get("name")) && ((Number) detail.get("missing")).longValue() == 1, "a tree with no pattern: " + Arrays.toString(none));
                boolean threw = false;
                try {
                    lua.queueTree(fabricator, "minecraft:chest", java.util.Optional.of(0));
                } catch (LuaException e) {
                    threw = true;
                }
                helper.assertTrue(threw, "a count below one did not raise an error");
                // A world that limits crafting to known recipes: a computer has learned none, so it has no pattern to use.
                gamerule.set(true, level.getServer());
                Object[] limited = lua.planTree(fabricator, "minecraft:chest", java.util.Optional.empty()).getResult();
                gamerule.set(limitedWas, level.getServer());
                helper.assertTrue(limited.length == 3 && Boolean.FALSE.equals(limited[0]) && "no_pattern".equals(limited[1]), "limited crafting: " + Arrays.toString(limited));
                // Queued: one job with no owner, the logs out of the chest.
                Object[] queued = lua.queueTree(fabricator, "chest", java.util.Optional.empty()).getResult();
                helper.assertTrue(queued.length == 2 && Boolean.TRUE.equals(queued[0]) && ((Number) queued[1]).longValue() == 3, "queueTree: " + Arrays.toString(queued));
                helper.assertTrue(fabricator.jobs().size() == 1 && fabricator.jobs().get(0).owner().isEmpty() && fabricator.jobs().get(0).recipe().equals(net.minecraft.resources.ResourceLocation.withDefaultNamespace("chest"))
                                && chest.countItem(log) == 0, "one job with no owner, and the logs paid: jobs " + fabricator.jobs().size() + ", logs " + chest.countItem(log));
                // No logs left: refused, and nothing queued behind the one job.
                Object[] noLogs = lua.queueTree(fabricator, "chest", java.util.Optional.empty()).getResult();
                helper.assertTrue(noLogs.length == 3 && Boolean.FALSE.equals(noLogs[0]) && fabricator.jobs().size() == 1, "a second tree with no logs: " + Arrays.toString(noLogs));
                // A full queue refuses before anything is taken, though the chest has logs again: the queue holds one job and has room for one.
                chest.setItem(1, new net.minecraft.world.item.ItemStack(log, 2));
                com.voidreclaimer.Config.FABRICATOR_QUEUE.set(1);
                Object[] full = lua.queueTree(fabricator, "chest", java.util.Optional.empty()).getResult();
                com.voidreclaimer.Config.FABRICATOR_QUEUE.set(queueWas);
                helper.assertTrue(full.length == 2 && Boolean.FALSE.equals(full[0]) && "queue_full".equals(full[1]) && fabricator.jobs().size() == 1 && chest.countItem(log) == 2,
                        "a full queue: " + Arrays.toString(full) + ", jobs " + fabricator.jobs().size() + ", logs " + chest.countItem(log));
                chest.setItem(1, net.minecraft.world.item.ItemStack.EMPTY);
                // A computer's cancel puts what the storage paid back into it.
                helper.assertTrue(lua.cancel(fabricator, 1) && chest.countItem(log) == 2 && fabricator.jobs().isEmpty(), "cancel: logs " + chest.countItem(log));
                // An addon can stop a computer's tree too: it is asked with NeoForge's fake player, tagged here to be refused.
                var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
                fake.addTag(TestEventListeners.NO_FABRICATING);
                Object[] vetoed;
                try {
                    vetoed = lua.queueTree(fabricator, "chest", java.util.Optional.empty()).getResult();
                } finally {
                    fake.removeTag(TestEventListeners.NO_FABRICATING);
                }
                helper.assertTrue(vetoed.length == 2 && Boolean.FALSE.equals(vetoed[0]) && "refused".equals(vetoed[1]) && fabricator.jobs().isEmpty() && chest.countItem(log) == 2,
                        "an addon's veto: " + Arrays.toString(vetoed) + ", jobs " + fabricator.jobs().size() + ", logs " + chest.countItem(log));
            } catch (LuaException e) {
                helper.fail("a Lua error: " + e.getMessage());
            } finally {
                gamerule.set(limitedWas, level.getServer());
                com.voidreclaimer.Config.FABRICATOR_QUEUE.set(queueWas);
            }
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A computer's tree of one of the Fabricator's own recipes (step 3, trees): the dust of every run is paid from a Dust Tank touching the
     * Fabricator, nothing is taken while there is no tank, and a cancel puts the dust back into it and the items into the chest. A pattern
     * behind a milestone is no pattern to a computer, which has reached no milestone, though the items it takes are there.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aComputersTreeOfAnOwnRecipePaysItsDustFromATank(GameTestHelper helper) {
        BlockPos pos = new BlockPos(604_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            level.setBlock(pos.west(), air, 3);
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(pos.east());
            chest.clearContent();
            var iron = net.minecraft.world.item.Items.IRON_INGOT;
            var redstone = net.minecraft.world.item.Items.REDSTONE;
            var quartz = net.minecraft.world.item.Items.QUARTZ;
            chest.setItem(0, new net.minecraft.world.item.ItemStack(iron, 1));
            chest.setItem(1, new net.minecraft.world.item.ItemStack(redstone, 2));
            chest.setItem(2, new net.minecraft.world.item.ItemStack(quartz, 1));
            try {
                lua.savePattern(fabricator, "void_reclaimer:fabricator/electron_tube");
                lua.savePattern(fabricator, "void_reclaimer_test:fabricator/locked");
                String tube = "create:electron_tube";
                // One run makes the two tubes asked for: one iron ingot, two redstone and a quartz, and 4 Metallic and 4 Silicate dust.
                Object[] plan = lua.planTree(fabricator, tube, java.util.Optional.of(2)).getResult();
                helper.assertTrue(plan.length == 2 && Boolean.TRUE.equals(plan[0]) && plan[1] instanceof Map<?, ?> table && ((Number) table.get("runs")).longValue() == 1
                                && ((Number) table.get("dust")).floatValue() == 8f && ((List<?>) table.get("steps")).size() == 1,
                        "planTree for two tubes: " + Arrays.toString(plan));
                // No tank: refused for the dust, and nothing taken.
                Object[] noDust = lua.queueTree(fabricator, tube, java.util.Optional.of(2)).getResult();
                helper.assertTrue(noDust.length == 2 && Boolean.FALSE.equals(noDust[0]) && "missing_dust".equals(noDust[1]) && fabricator.jobs().isEmpty()
                                && chest.countItem(iron) == 1 && chest.countItem(redstone) == 2 && chest.countItem(quartz) == 1,
                        "with no tank: " + Arrays.toString(noDust) + ", jobs " + fabricator.jobs().size());
                // A tank touching the Fabricator pays the 8 dust of the one run.
                level.setBlock(pos.west(), ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
                var tank = (com.voidreclaimer.dust.DustTankBlockEntity) level.getBlockEntity(pos.west());
                tank.dustSource().give(Map.of(com.voidreclaimer.dust.DustKinds.METALLIC, 10f, com.voidreclaimer.dust.DustKinds.SILICATE, 10f), false);
                helper.assertTrue(tank.held().total() == 20f, "the tank holds " + tank.held().total());
                Object[] queued = lua.queueTree(fabricator, tube, java.util.Optional.of(2)).getResult();
                helper.assertTrue(queued.length == 2 && Boolean.TRUE.equals(queued[0]) && ((Number) queued[1]).longValue() == 1 && fabricator.jobs().size() == 1
                                && fabricator.jobs().get(0).owner().isEmpty() && tank.held().total() == 12f
                                && chest.countItem(iron) == 0 && chest.countItem(redstone) == 0 && chest.countItem(quartz) == 0,
                        "queueTree: " + Arrays.toString(queued) + ", the tank holds " + tank.held().total() + ", iron " + chest.countItem(iron));
                // A cancel gives the dust back to the tank and the items to the chest.
                helper.assertTrue(lua.cancel(fabricator, 1) && fabricator.jobs().isEmpty() && tank.held().total() == 20f
                                && chest.countItem(iron) == 1 && chest.countItem(redstone) == 2 && chest.countItem(quartz) == 1,
                        "cancel: the tank holds " + tank.held().total() + ", iron " + chest.countItem(iron) + ", redstone " + chest.countItem(redstone));
                // The saved pattern behind a milestone is no pattern to a computer, though the iron ingot it takes is in the chest.
                Object[] locked = lua.planTree(fabricator, "minecraft:iron_bars", java.util.Optional.empty()).getResult();
                helper.assertTrue(locked.length == 3 && Boolean.FALSE.equals(locked[0]) && "no_pattern".equals(locked[1]) && locked[2] instanceof Map<?, ?> detail
                        && "minecraft:iron_bars".equals(detail.get("name")), "a pattern behind a milestone: " + Arrays.toString(locked));
            } catch (LuaException e) {
                helper.fail("a Lua error: " + e.getMessage());
            }
            if (level.getBlockEntity(pos.west()) instanceof com.voidreclaimer.dust.DustTankBlockEntity left) {
                left.clearContent();
            }
            level.setBlock(pos.west(), air, 3);
            level.setBlock(pos.east(), air, 3);
            level.setBlock(pos, air, 3);
            helper.succeed();
        });
    }

    /**
     * A tree that makes more than the nine output slots hold (a thousand sticks are sixteen stacks) is refused for the room, by
     * {@code planTree} and by {@code queueTree}, before anything is paid.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aComputersTreeThatWouldNotFitTheOutputTakesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(604_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var lua = new com.voidreclaimer.compat.cc.FabricatorPeripheral();
            var fabricator = place(level, pos, ModBlocks.FABRICATOR.get(), com.voidreclaimer.fabricator.FabricatorBlockEntity.class);
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(pos.east());
            chest.clearContent();
            var log = net.minecraft.world.item.Items.OAK_LOG;
            // 125 logs make the 500 planks that 250 runs of sticks use.
            chest.setItem(0, new net.minecraft.world.item.ItemStack(log, 64));
            chest.setItem(1, new net.minecraft.world.item.ItemStack(log, 64));
            try {
                lua.savePattern(fabricator, "oak_planks");
                lua.savePattern(fabricator, "stick");
                Object[] plan = lua.planTree(fabricator, "minecraft:stick", java.util.Optional.of(1000)).getResult();
                helper.assertTrue(plan.length == 2 && Boolean.FALSE.equals(plan[0]) && "no_room".equals(plan[1]), "planTree for a thousand sticks: " + Arrays.toString(plan));
                Object[] queued = lua.queueTree(fabricator, "minecraft:stick", java.util.Optional.of(1000)).getResult();
                helper.assertTrue(queued.length == 2 && Boolean.FALSE.equals(queued[0]) && "no_room".equals(queued[1]) && fabricator.jobs().isEmpty() && chest.countItem(log) == 128,
                        "queueTree for a thousand sticks: " + Arrays.toString(queued) + ", jobs " + fabricator.jobs().size() + ", logs " + chest.countItem(log));
                // Sixty-four fit: the same patterns make a stack of sticks.
                Object[] small = lua.planTree(fabricator, "minecraft:stick", java.util.Optional.of(64)).getResult();
                helper.assertTrue(small.length == 2 && Boolean.TRUE.equals(small[0]), "planTree for a stack of sticks: " + Arrays.toString(small));
            } catch (LuaException e) {
                helper.fail("a Lua error: " + e.getMessage());
            }
            level.setBlock(pos.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }
}
