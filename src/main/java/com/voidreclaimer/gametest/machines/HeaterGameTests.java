package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.HeaterPeripheral;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.HeaterBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** The Heater: Create's Basin reads it as a Burner. The recipes themselves run on it in BasinRigGameTests. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class HeaterGameTests {
    private static HeatLevel basinSees(ServerLevel level, BlockPos heater) {
        return BasinBlockEntity.getHeatLevelOf(level.getBlockState(heater));
    }

    /**
     * Create's goggles read the Heater and the Charging Pad. The lines carry the values, and the update tag the client is sent holds
     * what the Heater's lines need, so the client copy can show them.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheHeaterAndThePad(GameTestHelper helper) {
        BlockPos pos = new BlockPos(218_000, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 3);
            level.setBlock(pos.east(), ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            // Heat is asked for by a Basin with something in it (n1125b-heater-idle-burn): the fuel waits for one.
            level.setBlock(pos.above(), AllBlocks.BASIN.getDefaultState(), 3);
            ((BasinBlockEntity) level.getBlockEntity(pos.above())).getInputInventory().insertItem(0, new ItemStack(Items.COBBLESTONE), false);
            HeaterBlockEntity heater = (HeaterBlockEntity) level.getBlockEntity(pos);
            var pad = (com.voidreclaimer.helper.ChargingPadBlockEntity) level.getBlockEntity(pos.east());
            level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null).insertItem(0, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 3), false);
            level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.east(), null).receiveEnergy(1234, false);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(heater.heat() == HeatLevel.KINDLED, "never heated"))
                    .thenExecute(() -> {
                        String lines = heater.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
                        helper.assertTrue(lines.contains("heated") && lines.contains("Fuel: 2 waiting"), "the Heater's goggle lines: " + lines);
                        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
                        helper.assertTrue(heater.addToGoggleTooltip(tooltip, false) && tooltip.size() == heater.goggleLines().size(), "the goggle tooltip is empty");
                        var tag = heater.getUpdateTag(level.registryAccess());
                        helper.assertTrue(tag.contains("fuel") && tag.contains("burning") && tag.contains("energy"), "the client is not sent the fuel and power: " + tag);
                        String padLines = pad.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
                        helper.assertTrue(padLines.contains("Energy: 1,234 / "), "the pad's goggle lines: " + padLines);
                        helper.assertTrue(pad.getUpdateTag(level.registryAccess()).contains("charging"), "the client is not sent the drones charging");
                    })
                    .thenExecute(() -> {
                        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    /** Cold, heated on Carbon Flakes taken one at a time, superheated on Forge Energy while the fuel waits; only fuel goes in. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBasinReadsTheHeaterAsABurner(GameTestHelper helper) {
        BlockPos pos = new BlockPos(217_000, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 3);
            level.setBlock(pos.above(), AllBlocks.BASIN.getDefaultState(), 3);
            // Heat is asked for by a Basin with something in it (n1125b-heater-idle-burn): fuel waits for one.
            ((BasinBlockEntity) level.getBlockEntity(pos.above())).getInputInventory().insertItem(0, new ItemStack(Items.COBBLESTONE), false);
            HeaterBlockEntity heater = (HeaterBlockEntity) level.getBlockEntity(pos);
            HeaterPeripheral lua = new HeaterPeripheral();
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(basinSees(level, pos) == HeatLevel.NONE, "cold with nothing in it, but a Basin sees " + basinSees(level, pos));
                        helper.assertTrue(items.insertItem(0, new ItemStack(Items.COAL), false).getCount() == 1, "it took coal, which isn't in #void_reclaimer:heater_fuel");
                        helper.assertTrue(items.insertItem(0, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 3), false).isEmpty(), "it refused Carbon Flakes");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(HeatCondition.HEATED.testBlazeBurner(basinSees(level, pos)), "not heated on its fuel: " + basinSees(level, pos)))
                    .thenExecute(() -> {
                        helper.assertTrue(lua.getHeat(heater).equals("heated"), "the peripheral says " + lua.getHeat(heater));
                        helper.assertTrue(lua.getFuel(heater) == 2, "it should burn one piece at a time, and has " + lua.getFuel(heater) + " left");
                        helper.assertFalse(HeatCondition.SUPERHEATED.testBlazeBurner(basinSees(level, pos)), "superheated on fuel alone");
                        level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null).receiveEnergy(heater.energyCapacity(), false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(HeatCondition.SUPERHEATED.testBlazeBurner(basinSees(level, pos)), "not superheated on power: " + basinSees(level, pos)))
                    .thenExecute(() -> {
                        int burning = heater.burningTicks();
                        helper.runAfterDelay(10, () -> helper.assertTrue(heater.burningTicks() == burning, "its fuel burned while power superheated it"));
                        helper.assertTrue(lua.getHeat(heater).equals("superheated"), "the peripheral says " + lua.getHeat(heater));
                        helper.assertTrue(heater.storedEnergy() < heater.energyCapacity(), "superheating cost no power");
                    })
                    .thenExecuteAfter(12, () -> {
                        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    private static String goggles(HeaterBlockEntity heater) {
        return heater.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
    }

    /**
     * The next piece of fuel is lit only when heat is asked for, a Basin with something in it standing on the Heater (the owner's answer of
     * 2026-11-25, n1125b-heater-idle-burn): five flakes went in for one ten-second melt and all burnt. An empty Basin takes none; a piece
     * already lit burns out when the Basin is emptied.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeaterLightsItsFuelOnlyWhenHeatIsAskedFor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(217_000, 300, 128);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 3);
            level.setBlock(pos.above(), AllBlocks.BASIN.getDefaultState(), 3);
            HeaterBlockEntity heater = (HeaterBlockEntity) level.getBlockEntity(pos);
            BasinBlockEntity basin = (BasinBlockEntity) level.getBlockEntity(pos.above());
            helper.assertTrue(heater.fuel().insertItem(0, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 3), false).isEmpty(), "it refused Carbon Flakes");
            helper.startSequence()
                    .thenExecuteAfter(40, () -> {
                        helper.assertTrue(heater.fuel().getStackInSlot(0).getCount() == 3 && heater.burningTicks() == 0,
                                "an empty Basin above and it lit a piece: " + heater.fuel().getStackInSlot(0).getCount() + " left, " + heater.burningTicks() + " ticks burning");
                        helper.assertTrue(basinSees(level, pos) == HeatLevel.NONE, "idle, but a Basin sees " + basinSees(level, pos));
                        // Its goggles and a right-click say what the fuel waits for.
                        String idle = goggles(heater);
                        String said = heater.readout().getString();
                        helper.assertTrue(idle.contains("Unlit: waits for a filled Basin") && said.contains("3 fuel waiting for a filled Basin"),
                                "unlit, its goggles say " + idle + " and a right-click " + said);
                        basin.getInputInventory().insertItem(0, new ItemStack(Items.COBBLESTONE), false);
                        // In the same tick, before it lights, a right-click must not say that it waits for what is there.
                        helper.assertTrue(!heater.readout().getString().contains("filled Basin"), "with a filled Basin on it a right-click says " + heater.readout().getString());
                    })
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(!goggles(heater).contains("Unlit") && !heater.readout().getString().contains("filled Basin"),
                                "lit, its goggles say " + goggles(heater) + " and a right-click " + heater.readout().getString());
                        helper.assertTrue(heater.fuel().getStackInSlot(0).getCount() == 2 && heater.burningTicks() > 0,
                                "a Basin with something in it asked for heat and no piece was lit: " + heater.fuel().getStackInSlot(0).getCount() + " left, " + heater.burningTicks() + " ticks burning");
                        basin.getInputInventory().extractItem(0, 64, false);
                    })
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(heater.fuel().getStackInSlot(0).getCount() == 2 && heater.burningTicks() > 0,
                                "the lit piece should burn out, and no new one be lit: " + heater.fuel().getStackInSlot(0).getCount() + " left, " + heater.burningTicks() + " ticks burning");
                        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A broken Heater drops the fuel waiting in it, all of it and once. A change of its own state (the heat level a Basin reads)
     * is not a break and drops nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBrokenHeaterDropsItsFuel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(217_000, 300, 48);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AABB around = new AABB(pos).inflate(3.0);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 3);
            HeaterBlockEntity heater = (HeaterBlockEntity) level.getBlockEntity(pos);
            helper.assertTrue(heater.fuel().insertItem(0, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 7), false).isEmpty(), "it refused Carbon Flakes");
            level.setBlock(pos, level.getBlockState(pos).setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.KINDLED), 3);
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, around).isEmpty(), "a change of heat dropped the fuel");
            helper.assertTrue(level.getBlockEntity(pos) instanceof HeaterBlockEntity still && still.fuel().getStackInSlot(0).getCount() == 7,
                    "a change of heat lost the fuel");
            level.destroyBlock(pos, false);
            List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, around);
            int flakes = dropped.stream().filter(item -> item.getItem().is(ModMaterials.CARBON_FLAKES.get())).mapToInt(item -> item.getItem().getCount()).sum();
            dropped.forEach(ItemEntity::discard);
            helper.assertTrue(flakes == 7, "a broken Heater with 7 Carbon Flakes waiting dropped " + flakes);
            helper.succeed();
        });
    }

    /**
     * A Heater given a quarter of the power a superheated tick takes (one Solar Panel's 10 FE for 40) never superheats, not for a tick,
     * keeps none of it, and its goggles say what it needs and gets; on its full 40 it superheats every tick and the line is gone (the
     * owner's answer of 2026-11-23, n1123f-heater-steady-choices). Before, the 10s added up to one superheated tick in four.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeaterOnTooLittlePowerHoldsSteadyAndSaysWhatItNeeds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(218_500, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 3);
            HeaterBlockEntity heater = (HeaterBlockEntity) level.getBlockEntity(pos);
            int need = com.voidreclaimer.Config.HEATER_FE_PER_TICK.get();
            int[] seething = new int[1];
            feed(helper, level, pos, need / 4, 60, () -> seething[0] += heater.heat() == HeatLevel.SEETHING ? 1 : 0, () -> {
                helper.assertTrue(seething[0] == 0, "on a quarter of its power it superheated for " + seething[0] + " of 60 ticks");
                helper.assertTrue(heater.storedEnergy() < need, "it kept power it cannot use: " + heater.storedEnergy());
                String lines = heater.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
                helper.assertTrue(lines.contains("Needs " + need + " FE a tick, gets " + need / 4), "the goggles do not say what it needs: " + lines);
                helper.assertTrue(heater.getUpdateTag(level.registryAccess()).getInt("income") == need / 4, "the client is not sent what it gets: "
                        + heater.getUpdateTag(level.registryAccess()));
                int[] cold = new int[1];
                int[] ticks = new int[1];
                feed(helper, level, pos, need, 40, () -> cold[0] += ticks[0]++ >= 3 && heater.heat() != HeatLevel.SEETHING ? 1 : 0, () -> {
                    helper.assertTrue(cold[0] == 0, "on its full power it was not superheated for " + cold[0] + " ticks");
                    String after = heater.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
                    helper.assertFalse(after.contains("Needs "), "a superheated Heater still says it needs power: " + after);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    helper.succeed();
                });
            });
        });
    }

    /** Gives the Heater {@code fe} each tick for {@code ticks} ticks, looking at it after each, then runs {@code done}. A new task each tick. */
    private static void feed(GameTestHelper helper, ServerLevel level, BlockPos pos, int fe, int ticks, Runnable look, Runnable done) {
        if (ticks <= 0) {
            done.run();
            return;
        }
        look.run();
        level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null).receiveEnergy(fe, false);
        helper.runAfterDelay(1, () -> feed(helper, level, pos, fe, ticks - 1, look, done));
    }

    /**
     * A block in hand is set against a Heater by a plain use, as against any plain block; a use with an empty hand sets nothing (it
     * reads the Heater), and fuel in hand still goes in (the owner's answer of 2026-11-25, n1124f-heater-place-against). Before, every
     * use read the Heater, and a flying player has no sneaking use: Shift is the down thruster.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBlockInHandIsSetAgainstAHeater(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_500, 300, 8);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 3);
            HeaterBlockEntity heater = (HeaterBlockEntity) level.getBlockEntity(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5);
            BlockHitResult north = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -0.5), Direction.NORTH, pos, false);
            try {
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, north);
                helper.assertTrue(level.getBlockState(pos.north()).isAir(), "an empty hand set " + level.getBlockState(pos.north()));

                ItemStack flakes = new ItemStack(ModMaterials.CARBON_FLAKES.get(), 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, flakes);
                player.gameMode.useItemOn(player, level, flakes, InteractionHand.MAIN_HAND, north);
                helper.assertTrue(heater.fuel().getStackInSlot(0).getCount() == 3, "fuel in hand did not go in: " + heater.fuel().getStackInSlot(0));

                ItemStack stone = new ItemStack(Items.STONE, 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, stone);
                player.gameMode.useItemOn(player, level, stone, InteractionHand.MAIN_HAND, north);
                helper.assertTrue(level.getBlockState(pos.north()).is(Blocks.STONE), "a stone in hand was not set against the Heater: "
                        + level.getBlockState(pos.north()));
                helper.assertTrue(stone.getCount() == 1, "the stone set was not taken from the hand: " + stone.getCount());
            } finally {
                heater.fuel().extractItem(0, Integer.MAX_VALUE, false);
                level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * An empty hand takes the fuel waiting in a Heater back, all of it, and the piece burning stays (the owner's answer of 2026-11-26,
     * n1126a-heater-fuel-back): twelve flakes went in with one use and nothing took four of them out. A hand with a plain item, and
     * an empty hand on a Heater with nothing waiting, only read it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anEmptyHandTakesTheWaitingFuelBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(299_500, 300, 8);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AABB around = new AABB(pos).inflate(4.0);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 3);
            level.setBlock(pos.above(), AllBlocks.BASIN.getDefaultState(), 3);
            HeaterBlockEntity heater = (HeaterBlockEntity) level.getBlockEntity(pos);
            BasinBlockEntity basin = (BasinBlockEntity) level.getBlockEntity(pos.above());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            BlockHitResult east = new BlockHitResult(Vec3.atCenterOf(pos).add(0.5, 0, 0), Direction.EAST, pos, false);
            helper.assertTrue(heater.fuel().insertItem(0, new ItemStack(ModMaterials.CARBON_FLAKES.get(), 6), false).isEmpty(), "it refused Carbon Flakes");
            basin.getInputInventory().insertItem(0, new ItemStack(Items.COBBLESTONE), false);
            helper.startSequence()
                    .thenExecuteAfter(10, () -> {
                        helper.assertTrue(heater.fuel().getStackInSlot(0).getCount() == 5 && heater.burningTicks() > 0,
                                "no piece was lit for the test: " + heater.fuel().getStackInSlot(0).getCount() + " left, " + heater.burningTicks() + " burning");
                        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, east);
                        helper.assertTrue(heater.fuel().getStackInSlot(0).getCount() == 5, "a stick in hand took fuel out: " + heater.fuel().getStackInSlot(0));
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, east);
                        helper.assertTrue(heater.fuel().getStackInSlot(0).isEmpty(), "an empty hand left fuel waiting: " + heater.fuel().getStackInSlot(0));
                        helper.assertTrue(heater.burningTicks() > 0, "the piece burning was taken: " + heater.burningTicks() + " ticks");
                        int held = 0;
                        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                            ItemStack stack = player.getInventory().getItem(i);
                            if (stack.is(ModMaterials.CARBON_FLAKES.get())) {
                                held += stack.getCount();
                            }
                        }
                        for (ItemEntity dropped : level.getEntitiesOfClass(ItemEntity.class, around)) {
                            if (dropped.getItem().is(ModMaterials.CARBON_FLAKES.get())) {
                                held += dropped.getItem().getCount();
                            }
                        }
                        helper.assertTrue(held == 5, "the player got " + held + " flakes back, not 5");
                        // The flakes land in the hotbar, in the hand: a use with them in hand would put them back in (fuel in hand goes in).
                        player.getInventory().clearContent();
                        level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
                        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, east);
                        helper.assertTrue(heater.fuel().getStackInSlot(0).isEmpty() && heater.burningTicks() > 0, "a second use with nothing waiting changed the Heater");
                        level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
                        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }
}
