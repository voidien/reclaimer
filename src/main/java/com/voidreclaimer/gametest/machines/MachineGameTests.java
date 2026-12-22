package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.spouting.BlockSpoutingBehaviour;
import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingTypeRegistry;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.ElectrolyzerBlockEntity;
import com.voidreclaimer.machine.MachineSetup;
import com.voidreclaimer.machine.SpinnerBlockEntity;
import com.voidreclaimer.machine.SpoutCasting;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModMaterials;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Phase 7 part 2: the Electrolyzer, the Spinner, fan freezing and spout casting. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MachineGameTests {
    private MachineGameTests() {}

    private static final BlockPos AREA = new BlockPos(86_000, 80, 0);
    /** Create's own tick eats a tick or two around a speed change, so a cycle test runs a few ticks over (exact timing is in MachineMathTest). */
    private static final int SLACK = 4;

    private interface Test {
        void run(ServerLevel level, BlockPos pos);
    }

    private static void inArea(GameTestHelper helper, int offset, Test test) {
        BlockPos pos = AREA.offset(offset * 20, 0, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> test.run(TestPlayers.deepSpace(helper), pos));
    }

    /** Create's first tick attaches the block to the kinetic network, which (with no source) resets its speed: settle it first. */
    private static void settle(com.simibubi.create.content.kinetics.base.KineticBlockEntity machine) {
        machine.tick();
    }

    /**
     * Ticks a machine turning at {@code rpm}. A real source keeps the speed up; here the test does, because Create's periodic
     * validation resets the speed of a block that has no source.
     */
    private static void tick(com.simibubi.create.content.kinetics.base.KineticBlockEntity machine, float rpm, int ticks) {
        for (int i = 0; i < ticks; i++) {
            machine.setSpeed(rpm);
            machine.tick();
        }
    }

    // ---- Electrolyzer ------------------------------------------------------------------------------------

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void electrolyzerSplitsWaterIntoGases(GameTestHelper helper) {
        inArea(helper, 0, (level, pos) -> {
            level.setBlock(pos, ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
            ElectrolyzerBlockEntity machine = (ElectrolyzerBlockEntity) level.getBlockEntity(pos);
            settle(machine);
            IFluidHandler pipes = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            helper.assertTrue(pipes != null, "no fluid handler for pipes");
            int water = Config.ELECTROLYZER_WATER.get();
            helper.assertTrue(pipes.fill(new FluidStack(Fluids.WATER, 2 * water), IFluidHandler.FluidAction.EXECUTE) == 2 * water, "water refused");
            helper.assertTrue(pipes.fill(new FluidStack(Fluids.LAVA, 100), IFluidHandler.FluidAction.EXECUTE) == 0, "lava accepted");

            // Too slow: nothing happens, and the goggles say so.
            tick(machine, Config.MACHINE_MIN_RPM.get() - 1, 200);
            helper.assertTrue(machine.waterTank().getFluidAmount() == 2 * water, "ran below the minimum speed");
            assertStopped(helper, machine, "machine.slow");

            tick(machine, 64f, Config.MACHINE_CYCLE_TICKS.get() + SLACK);
            assertStopped(helper, machine, null);
            helper.assertTrue(machine.waterTank().getFluidAmount() == water, "one cycle should use " + water + " water, left " + machine.waterTank().getFluidAmount());
            helper.assertTrue(machine.oxygenTank().getFluidAmount() == Config.ELECTROLYZER_OXYGEN.get(), "oxygen " + machine.oxygenTank().getFluidAmount());
            helper.assertTrue(machine.hydrogenTank().getFluidAmount() == Config.ELECTROLYZER_HYDROGEN.get(), "hydrogen " + machine.hydrogenTank().getFluidAmount());
            helper.assertTrue(machine.oxygenTank().getFluid().is(ModFluids.OXYGEN_GAS.source().get()), "wrong gas in the oxygen tank");

            // Twice as fast: a cycle in half the time.
            tick(machine, 128f, Config.MACHINE_CYCLE_TICKS.get() / 2 + SLACK);
            helper.assertTrue(machine.waterTank().getFluidAmount() == 0, "double speed should finish a cycle in half the ticks");
            assertStopped(helper, machine, "electrolyzer.dry");

            // Pipes can't take water back out, only gas.
            helper.assertTrue(pipes.drain(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE).isEmpty(), "water drained");
            FluidStack gas = pipes.drain(10_000, IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(gas.is(ModFluids.HYDROGEN_GAS.source().get()) && gas.getAmount() == 2 * Config.ELECTROLYZER_HYDROGEN.get(), "drained " + gas);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void electrolyzerStopsWhenOutputsAreFullOrSwitchedOff(GameTestHelper helper) {
        inArea(helper, 1, (level, pos) -> {
            level.setBlock(pos, ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
            ElectrolyzerBlockEntity machine = (ElectrolyzerBlockEntity) level.getBlockEntity(pos);
            settle(machine);
            machine.waterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            machine.hydrogenTank().fill(new FluidStack(ModFluids.HYDROGEN_GAS.source().get(), machine.hydrogenTank().getCapacity()),
                    IFluidHandler.FluidAction.EXECUTE);
            tick(machine, 64f, 300);
            helper.assertTrue(machine.waterTank().getFluidAmount() == 1000, "ran with a full hydrogen tank");
            assertStopped(helper, machine, "electrolyzer.hydrogen_full");
            machine.oxygenTank().fill(new FluidStack(ModFluids.OXYGEN_GAS.source().get(), machine.oxygenTank().getCapacity()), IFluidHandler.FluidAction.EXECUTE);
            assertStopped(helper, machine, "electrolyzer.oxygen_full");
            machine.oxygenTank().drain(10_000, IFluidHandler.FluidAction.EXECUTE);

            machine.hydrogenTank().drain(10_000, IFluidHandler.FluidAction.EXECUTE);
            var toggle = Config.TOGGLES.get("electrolyzer");
            try {
                toggle.set(false);
                tick(machine, 64f, 300);
                helper.assertTrue(machine.waterTank().getFluidAmount() == 1000, "ran while switched off");
                assertStopped(helper, machine, "thruster.off");
            } finally {
                toggle.set(true);
            }
            tick(machine, 64f, Config.MACHINE_CYCLE_TICKS.get() + SLACK);
            helper.assertTrue(machine.waterTank().getFluidAmount() < 1000, "did not resume when switched back on");
            helper.succeed();
        });
    }

    /** The goggles' line under the progress says why the machine stands still ({@code key}), or, for null, no line in gold is there. */
    private static void assertStopped(GameTestHelper helper, com.voidreclaimer.machine.MachineGoggles.Readout machine, @javax.annotation.Nullable String key) {
        java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
        machine.addMachineLines(lines);
        java.util.List<String> gold = lines.stream()
                .filter(line -> net.minecraft.network.chat.TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.GOLD).equals(line.getStyle().getColor()))
                .map(line -> ((net.minecraft.network.chat.contents.TranslatableContents) line.getContents()).getKey()).toList();
        helper.assertTrue(gold.equals(key == null ? java.util.List.of() : java.util.List.of("goggles.void_reclaimer." + key)),
                "the goggles should say " + key + ", but say " + gold);
    }

    // ---- Spinner -----------------------------------------------------------------------------------------

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void spinnerSpinsGraphiteIntoThread(GameTestHelper helper) {
        inArea(helper, 2, (level, pos) -> {
            level.setBlock(pos, ModBlocks.SPINNER.get().defaultBlockState(), 3);
            SpinnerBlockEntity machine = (SpinnerBlockEntity) level.getBlockEntity(pos);
            settle(machine);
            IItemHandler automation = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            helper.assertTrue(automation != null, "no item handler");
            helper.assertTrue(!automation.insertItem(0, new ItemStack(Items.STONE), false).isEmpty(), "stone accepted");
            helper.assertTrue(!automation.insertItem(1, new ItemStack(ModMaterials.HIGH_PURITY_GRAPHITE.get()), false).isEmpty(), "graphite accepted into the output");
            helper.assertTrue(automation.insertItem(0, new ItemStack(ModMaterials.HIGH_PURITY_GRAPHITE.get(), 3), false).isEmpty(), "graphite refused");
            helper.assertTrue(automation.extractItem(0, 1, false).isEmpty(), "input slot gave items out");

            tick(machine, 8f, 300);
            helper.assertTrue(machine.inventory().getStackInSlot(1).isEmpty(), "spun below the minimum speed");
            assertStopped(helper, machine, "machine.slow");

            tick(machine, 64f, Config.MACHINE_CYCLE_TICKS.get() + SLACK);
            ItemStack out = automation.getStackInSlot(1);
            helper.assertTrue(out.is(ModMaterials.CARBON_THREAD.get()) && out.getCount() == Config.SPINNER_THREADS.get(), "output " + out);
            helper.assertTrue(automation.getStackInSlot(0).getCount() == 2, "one graphite should be used per cycle");
            assertStopped(helper, machine, null);
            helper.assertTrue(automation.extractItem(1, 64, false).getCount() == Config.SPINNER_THREADS.get(), "thread not extractable");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void spinnerWaitsWhenItsOutputIsFull(GameTestHelper helper) {
        inArea(helper, 3, (level, pos) -> {
            level.setBlock(pos, ModBlocks.SPINNER.get().defaultBlockState(), 3);
            SpinnerBlockEntity machine = (SpinnerBlockEntity) level.getBlockEntity(pos);
            settle(machine);
            machine.inventory().setStackInSlot(0, new ItemStack(ModMaterials.HIGH_PURITY_GRAPHITE.get(), 5));
            machine.inventory().setStackInSlot(1, new ItemStack(ModMaterials.CARBON_THREAD.get(), 64));
            tick(machine, 64f, 300);
            helper.assertTrue(machine.inventory().getStackInSlot(0).getCount() == 5, "used graphite with a full output");
            assertStopped(helper, machine, "spinner.full");
            machine.inventory().setStackInSlot(0, ItemStack.EMPTY);
            assertStopped(helper, machine, "spinner.no_graphite");
            helper.succeed();
        });
    }

    /** A hand feeds and empties the Spinner by the rules a hopper has, and a full hand takes nothing out (n1122b-spinner-by-hand). */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void aHandFeedsAndEmptiesTheSpinner(GameTestHelper helper) {
        inArea(helper, 8, (level, pos) -> {
            level.setBlock(pos, ModBlocks.SPINNER.get().defaultBlockState(), 3);
            SpinnerBlockEntity machine = (SpinnerBlockEntity) level.getBlockEntity(pos);
            settle(machine);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            ItemStack graphite = new ItemStack(ModMaterials.HIGH_PURITY_GRAPHITE.get(), 3);

            click(player, level, pos, new ItemStack(Items.STICK));
            helper.assertTrue(player.getMainHandItem().is(Items.STICK) && machine.inventory().getStackInSlot(0).isEmpty(), "the Spinner took a stick from a hand");
            click(player, level, pos, graphite);
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the hand kept " + player.getMainHandItem() + " of its graphite");
            helper.assertTrue(machine.inventory().getStackInSlot(0).getCount() == 3, "the Spinner holds " + machine.inventory().getStackInSlot(0) + ", not 3 graphite");
            click(player, level, pos, ItemStack.EMPTY);
            helper.assertTrue(player.getMainHandItem().isEmpty() && machine.inventory().getStackInSlot(0).getCount() == 3,
                    "an empty hand took the graphite back out: " + player.getMainHandItem());

            machine.inventory().setStackInSlot(1, new ItemStack(ModMaterials.CARBON_THREAD.get(), 4));
            click(player, level, pos, new ItemStack(Items.STICK));
            helper.assertTrue(machine.inventory().getStackInSlot(1).getCount() == 4, "a full hand took thread out");
            click(player, level, pos, ItemStack.EMPTY);
            ItemStack held = player.getMainHandItem();
            helper.assertTrue(held.is(ModMaterials.CARBON_THREAD.get()) && held.getCount() == 4, "the empty hand holds " + held + ", not 4 thread");
            helper.assertTrue(machine.inventory().getStackInSlot(1).isEmpty(), "the thread stayed in the Spinner too");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A click on the block's north face with {@code stack} in the main hand, through the server's own path for a player's click. */
    private static void click(net.minecraft.server.level.ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
        net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, -0.5), net.minecraft.core.Direction.NORTH, pos, false);
        player.gameMode.useItemOn(player, level, stack, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
    }

    // ---- Stress ------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void machinesRegisterTheirStressImpact(GameTestHelper helper) {
        helper.assertTrue(BlockStressValues.getImpact(ModBlocks.ELECTROLYZER.get()) == Config.ELECTROLYZER_STRESS.get(),
                "electrolyzer impact " + BlockStressValues.getImpact(ModBlocks.ELECTROLYZER.get()));
        helper.assertTrue(BlockStressValues.getImpact(ModBlocks.SPINNER.get()) == Config.SPINNER_STRESS.get(),
                "spinner impact " + BlockStressValues.getImpact(ModBlocks.SPINNER.get()));
        helper.succeed();
    }

    /** Goggles read what the machine holds, and a client is sent what a tooltip needs. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void gogglesReadAMachinesState(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerLevel level = helper.getLevel();
        level.setBlock(pos, com.voidreclaimer.registry.ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
        var electrolyzer = (com.voidreclaimer.machine.ElectrolyzerBlockEntity) level.getBlockEntity(pos);
        electrolyzer.waterTank().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1234), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        electrolyzer.addMachineLines(tooltip);
        String lines = tooltip.stream().map(net.minecraft.network.chat.Component::getString).collect(java.util.stream.Collectors.joining("|"));
        helper.assertTrue(lines.contains("1234"), "no water in " + lines);

        // A machine sends only when this changes, so an idle one must read the same each time and a change must show.
        int idle = com.voidreclaimer.machine.MachineGoggles.shown(electrolyzer::addMachineLines);
        helper.assertTrue(idle == com.voidreclaimer.machine.MachineGoggles.shown(electrolyzer::addMachineLines), "an idle machine read differently, so it would never stop sending");
        electrolyzer.waterTank().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(idle != com.voidreclaimer.machine.MachineGoggles.shown(electrolyzer::addMachineLines), "a change didn't show, so a client wouldn't hear it");

        BlockPos below = pos.above(2);
        level.setBlock(below, com.voidreclaimer.registry.ModBlocks.CLOUD_SIPHON.get().defaultBlockState(), 3);
        var siphon = (com.voidreclaimer.machine.CloudSiphonBlockEntity) level.getBlockEntity(below);
        helper.assertTrue(siphon.getUpdateTag(level.registryAccess()).contains("density"), "a client is not sent the cloud's density");
        helper.assertFalse(siphon.saveWithoutMetadata(level.registryAccess()).contains("density"), "the density went to disk: it is sampled again");
        helper.succeed();
    }

    // ---- Fan freezing ------------------------------------------------------------------------------------

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void freezingFanTypeIsRegisteredAndFreezesWaterBuckets(GameTestHelper helper) {
        inArea(helper, 4, (level, pos) -> {
            FanProcessingType freezing = MachineSetup.FREEZING.get();
            helper.assertTrue(CreateBuiltInRegistries.FAN_PROCESSING_TYPE.containsKey(VoidReclaimer.id("freezing")), "not in Create's registry");
            helper.assertTrue(FanProcessingTypeRegistry.SORTED_TYPES_VIEW.contains(freezing), "not in the fan's sorted types");

            helper.assertFalse(freezing.isValidAt(level, pos), "valid in air");
            level.setBlock(pos, Blocks.POWDER_SNOW.defaultBlockState(), 3);
            helper.assertTrue(freezing.isValidAt(level, pos), "not valid at powder snow");
            helper.assertTrue(FanProcessingType.getAt(level, pos) == freezing, "the fan would pick " + FanProcessingType.getAt(level, pos));

            helper.assertTrue(freezing.canProcess(new ItemStack(Items.WATER_BUCKET), level), "water bucket not processable");
            helper.assertFalse(freezing.canProcess(new ItemStack(Items.STONE), level), "stone processable");
            List<ItemStack> out = freezing.process(new ItemStack(Items.WATER_BUCKET), level);
            helper.assertTrue(out != null && out.size() == 2 && out.get(0).is(Items.PACKED_ICE) && out.get(1).is(Items.BUCKET), "results " + out);

            var toggle = Config.TOGGLES.get("fanFreezing");
            try {
                toggle.set(false);
                helper.assertFalse(freezing.isValidAt(level, pos), "valid while switched off");
                helper.assertFalse(freezing.canProcess(new ItemStack(Items.WATER_BUCKET), level), "processable while switched off");
            } finally {
                toggle.set(true);
            }
            helper.succeed();
        });
    }

    /** A frozen stack's results come in stacks no bigger than each result's own: the test pack's recipe makes 2 Snowballs of a Clay Ball. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void frozenResultsComeInWholeStacks(GameTestHelper helper) {
        List<ItemStack> out = MachineSetup.FREEZING.get().process(new ItemStack(Items.CLAY_BALL, 64), helper.getLevel());
        helper.assertTrue(out != null && !out.isEmpty(), "the test pack's freezing recipe did not load");
        int total = out.stream().mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(total == 128, "64 Clay Balls froze to " + total + " Snowballs, not 128: " + out);
        helper.assertTrue(out.stream().allMatch(stack -> stack.is(Items.SNOWBALL) && stack.getCount() <= stack.getMaxStackSize()),
                "a result is over its stack size: " + out);
        helper.assertTrue(out.size() == 8, "128 Snowballs came in " + out.size() + " stacks, not 8: " + out);
        helper.succeed();
    }

    // ---- Spout casting -----------------------------------------------------------------------------------

    /** How many of {@code item} a Depot holds, held or waiting as a result, as a funnel or a hand sees it. */
    private static int on(DepotBlockEntity depot, net.minecraft.world.item.Item item) {
        var items = depot.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, depot.getBlockPos(), null);
        int count = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (items.getStackInSlot(slot).is(item)) {
                count += items.getStackInSlot(slot).getCount();
            }
        }
        return count;
    }

    /** Takes every {@code item} off a Depot through its item handler, as a funnel does. */
    private static int takeOff(DepotBlockEntity depot, net.minecraft.world.item.Item item) {
        var items = depot.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, depot.getBlockPos(), null);
        int taken = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (items.getStackInSlot(slot).is(item)) {
                taken += items.extractItem(slot, 64, false).getCount();
            }
        }
        return taken;
    }

    /**
     * A Spout of Liquid Silicon casts a Quartz Wafer only into a Wafer Mould lying on a Depot (the owner's answer of 2026-11-26,
     * n1126a-spout-casts-on-empty). An empty Depot casts nothing, and so does one with any other item. The mould stays held, never used
     * up, and the wafer comes out of the Depot for a funnel or a hand; the next cast waits until it is taken.
     */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void spoutCastsAWaferOnlyIntoAMouldOnADepot(GameTestHelper helper) {
        inArea(helper, 5, (level, pos) -> {
            level.setBlock(pos, AllBlocks.DEPOT.get().defaultBlockState(), 3);
            BlockSpoutingBehaviour behaviour = BlockSpoutingBehaviour.get(level, pos);
            helper.assertTrue(behaviour instanceof SpoutCasting, "depot has " + behaviour);
            DepotBlockEntity depot = (DepotBlockEntity) level.getBlockEntity(pos);
            int amount = Config.CASTING_AMOUNT.get();
            FluidStack silicon = new FluidStack(ModFluids.LIQUID_SILICON.source().get(), amount);
            var wafer = ModMaterials.QUARTZ_WAFER.get();
            var mould = ModMaterials.WAFER_MOULD.get();

            helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon, true) == 0, "an empty Depot would cast");
            helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon, false) == 0, "cast onto an empty depot");
            helper.assertTrue(depot.getHeldItem().isEmpty() && on(depot, wafer) == 0, "an empty depot was given something");
            depot.setHeldItem(new ItemStack(Items.STICK));
            helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon, false) == 0, "cast onto a stick");
            helper.assertTrue(on(depot, wafer) == 0 && depot.getHeldItem().is(Items.STICK), "a stick on the depot was changed");

            depot.setHeldItem(new ItemStack(mould));
            helper.assertTrue(behaviour.fillBlock(level, pos, null, new FluidStack(Fluids.WATER, 1000), false) == 0, "cast from water");
            helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon.copyWithAmount(amount - 1), false) == 0, "cast with too little silicon");
            helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon, true) == amount, "simulation should report the amount");
            helper.assertTrue(on(depot, wafer) == 0 && depot.getHeldItem().is(mould), "simulation changed the depot");
            helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon, false) == amount, "cast failed");
            helper.assertTrue(depot.getHeldItem().is(mould), "the mould did not stay: depot holds " + depot.getHeldItem());
            helper.assertTrue(on(depot, mould) == 1, "the mould was used up or doubled: " + on(depot, mould));
            helper.assertTrue(on(depot, wafer) == 1, "no wafer came out: " + on(depot, wafer));

            helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon, false) == 0, "cast a second wafer before the first was taken");
            helper.assertTrue(takeOff(depot, wafer) == 1, "the wafer could not be taken off");
            helper.assertTrue(depot.getHeldItem().is(mould) && on(depot, wafer) == 0, "taking the wafer took more");
            helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon, false) == amount, "no second cast once the wafer was taken");
            takeOff(depot, wafer);

            var toggle = Config.TOGGLES.get("spoutCasting");
            try {
                toggle.set(false);
                helper.assertTrue(behaviour.fillBlock(level, pos, null, silicon, false) == 0, "cast while switched off");
            } finally {
                toggle.set(true);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void machineRecipesLoad(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getRecipeManager();
        for (String name : List.of("replicator/electrolyzer", "replicator/spinner", "freezing/water_bucket")) {
            helper.assertTrue(manager.byKey(VoidReclaimer.id(name)).isPresent(), "recipe " + name + " did not load");
        }
        ResourceLocation id = VoidReclaimer.id("freezing/water_bucket");
        helper.assertTrue(BuiltInRegistriesRecipeType.is(manager.byKey(id).orElseThrow().value().getType()), "wrong recipe type");
        helper.succeed();
    }

    /** Small helper so the test reads clearly. */
    private static final class BuiltInRegistriesRecipeType {
        static boolean is(net.minecraft.world.item.crafting.RecipeType<?> type) {
            return net.minecraft.core.registries.BuiltInRegistries.RECIPE_TYPE.getKey(type).equals(VoidReclaimer.id("freezing"));
        }
    }

    /** A Spinner and a Cloud Siphon broken drop what they hold, as the Payload Chamber does, rather than losing it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void machinesThatHoldItemsDropThemWhenBroken(GameTestHelper helper) {
        BlockPos pos = AREA.offset(6 * 20, 0, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 1, () -> {
            BlockPos spinner = pos;
            BlockPos siphon = pos.east(3);
            level.setBlock(spinner, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(siphon, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(spinner, com.voidreclaimer.registry.ModBlocks.SPINNER.get().defaultBlockState(), 3);
            level.setBlock(siphon, com.voidreclaimer.registry.ModBlocks.CLOUD_SIPHON.get().defaultBlockState(), 3);
            ((com.voidreclaimer.machine.HoldsItems) level.getBlockEntity(spinner)).inventory()
                    .setStackInSlot(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_NUGGET, 5));
            ((com.voidreclaimer.machine.HoldsItems) level.getBlockEntity(siphon)).inventory()
                    .setStackInSlot(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET, 7));
            level.destroyBlock(spinner, false);
            level.destroyBlock(siphon, false);
            var box = new net.minecraft.world.phys.AABB(pos).inflate(6);
            int iron = 0, gold = 0;
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
                if (item.getItem().is(net.minecraft.world.item.Items.IRON_NUGGET)) {
                    iron += item.getItem().getCount();
                } else if (item.getItem().is(net.minecraft.world.item.Items.GOLD_NUGGET)) {
                    gold += item.getItem().getCount();
                }
                item.discard();
            }
            helper.assertTrue(iron == 5, "the Spinner dropped " + iron + " of its 5 iron nuggets");
            helper.assertTrue(gold == 7, "the Cloud Siphon dropped " + gold + " of its 7 gold nuggets");
            helper.succeed();
        });
    }

    /** A broken Electrolyzer keeps its tanks on its item, and placed again from it, has them back (the owner's yes of 2026-11-06). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenElectrolyzerKeepsItsFluids(GameTestHelper helper) {
        BlockPos pos = AREA.offset(7 * 20, 0, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 1, () -> {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, com.voidreclaimer.registry.ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
            var machine = (com.voidreclaimer.machine.ElectrolyzerBlockEntity) level.getBlockEntity(pos);
            machine.waterTank().setFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 700));
            machine.oxygenTank().setFluid(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.OXYGEN_GAS.source().get(), 300));
            level.destroyBlock(pos, true);
            net.minecraft.world.item.ItemStack dropped = net.minecraft.world.item.ItemStack.EMPTY;
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4))) {
                if (item.getItem().is(com.voidreclaimer.registry.ModItems.ELECTROLYZER.get())) {
                    dropped = item.getItem().copy();
                }
                item.discard();
            }
            var tanks = dropped.get(com.voidreclaimer.registry.ModDataComponents.TANKS.get());
            helper.assertTrue(!dropped.isEmpty(), "no Electrolyzer dropped");
            helper.assertTrue(tanks != null && tanks.size() == 3 && tanks.get(0).getAmount() == 700 && tanks.get(1).getAmount() == 300,
                    "the dropped Electrolyzer's tanks: " + tanks);
            level.setBlock(pos, com.voidreclaimer.registry.ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
            var again = (com.voidreclaimer.machine.ElectrolyzerBlockEntity) level.getBlockEntity(pos);
            again.applyComponentsFromItemStack(dropped);
            int water = again.waterTank().getFluidAmount();
            int oxygen = again.oxygenTank().getFluidAmount();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(water == 700 && oxygen == 300, "placed again it holds " + water + " water and " + oxygen + " oxygen");
            helper.succeed();
        });
    }

    /** An item that kept a machine's tanks shows a line per fluid it holds, in the machine's order, and none for an empty tank. */
    @GameTest(template = "empty")
    public static void keptTanksShowOnTheItem(GameTestHelper helper) {
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.ELECTROLYZER.get());
        helper.assertTrue(com.voidreclaimer.machine.TankLines.of(stack).isEmpty(), "an Electrolyzer that kept nothing shows tank lines");
        net.neoforged.neoforge.fluids.FluidStack water = new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 700);
        net.neoforged.neoforge.fluids.FluidStack oxygen = new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.OXYGEN_GAS.source().get(), 300);
        stack.set(com.voidreclaimer.registry.ModDataComponents.TANKS.get(), java.util.List.of(water, net.neoforged.neoforge.fluids.FluidStack.EMPTY, oxygen));
        java.util.List<net.minecraft.network.chat.Component> lines = com.voidreclaimer.machine.TankLines.of(stack);
        helper.assertTrue(lines.size() == 2, "lines for two kept fluids: " + lines);
        helper.assertTrue(lines.get(0).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents first
                        && first.getKey().equals(com.voidreclaimer.machine.TankLines.KEY)
                        && first.getArgs()[0].equals(700) && first.getArgs()[1].equals(water.getHoverName()),
                "the water line: " + lines.get(0));
        helper.assertTrue(lines.get(1).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents second
                        && second.getArgs()[0].equals(300) && second.getArgs()[1].equals(oxygen.getHoverName()),
                "the oxygen line: " + lines.get(1));
        helper.succeed();
    }
}
