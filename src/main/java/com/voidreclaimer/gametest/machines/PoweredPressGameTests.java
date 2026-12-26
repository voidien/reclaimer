package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.SequencedAssembly;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDroneItem;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.machine.press.PoweredPressBlock;
import com.voidreclaimer.machine.press.PoweredPressBlockEntity;
import com.voidreclaimer.machine.press.PressMotion;
import com.voidreclaimer.machine.press.PressRules;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorJob;
import com.voidreclaimer.replicator.ReplicatorLogic;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** The Powered Press ({@link PoweredPressBlockEntity}): what a stroke makes and costs, what stops it, and that nothing in it is lost or doubled. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PoweredPressGameTests {
    private PoweredPressGameTests() {}

    private interface Body {
        void run(ServerLevel level, BlockPos pos, PoweredPressBlockEntity press);
    }

    private static void at(GameTestHelper helper, BlockPos pos, Body body) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            body.run(level, pos, placed(level, pos));
        });
    }

    private static PoweredPressBlockEntity placed(ServerLevel level, BlockPos pos) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (level.getBlockEntity(near) instanceof net.minecraft.world.Clearable holder) {
                holder.clearContent();
            }
            level.setBlock(near, Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(pos, ModBlocks.POWERED_PRESS.get().defaultBlockState(), 3);
        return (PoweredPressBlockEntity) level.getBlockEntity(pos);
    }

    /** Power and dust as another block gives them, through the capabilities. */
    private static void power(ServerLevel level, BlockPos pos, int energy) {
        level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.NORTH).receiveEnergy(energy, false);
    }

    private static boolean dust(ServerLevel level, BlockPos pos, ResourceLocation kind, float amount) {
        FluidStack stack = DustFluid.stack(kind, amount);
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.NORTH).fill(stack, IFluidHandler.FluidAction.EXECUTE) == stack.getAmount();
    }

    private static IItemHandler items(ServerLevel level, BlockPos pos) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
    }

    private static int stroke() {
        return Config.PRESS_TICKS.get();
    }

    private static int count(PoweredPressBlockEntity press, int first, int end, Item item) {
        int count = 0;
        for (int slot = first; slot < end; slot++) {
            ItemStack stack = press.inventory().getStackInSlot(slot);
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    private static int made(PoweredPressBlockEntity press, Item item) {
        return count(press, PressRules.PADS, press.inventory().getSlots(), item);
    }

    private static String first(PoweredPressBlockEntity press) {
        List<Component> lines = new ArrayList<>();
        press.addMachineLines(lines);
        return ((TranslatableContents) lines.get(0).getContents()).getKey();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPoweredPressPressesFourSheetsInOneStroke(GameTestHelper helper) {
        at(helper, new BlockPos(1_916_000, 80, 0), (level, pos, press) -> {
            power(level, pos, 1_000_000);
            helper.assertTrue(press.storedEnergy() == PoweredPressBlockEntity.energyCapacity(), "it took " + press.storedEnergy() + " FE");
            helper.assertTrue(dust(level, pos, DustKinds.METALLIC, 2f), "it refused Metallic dust");
            IItemHandler items = items(level, pos);
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.COBBLESTONE), false).getCount() == 1, "a pad took cobblestone");
            helper.assertTrue(items.insertItem(4, new ItemStack(Items.IRON_INGOT), false).getCount() == 1, "the output took an ingot");
            for (int pad = 0; pad < 4; pad++) {
                ItemStack left = items.insertItem(pad, new ItemStack(Items.IRON_INGOT, 5), false);
                helper.assertTrue(left.getCount() == 4, "pad " + pad + " left " + left);
            }
            helper.assertTrue(items.extractItem(0, 1, false).isEmpty(), "a pipe took an ingot off a pad");
            helper.startSequence().thenIdle(stroke() - 5)
                    .thenExecute(() -> helper.assertTrue(made(press, AllItems.IRON_SHEET.get()) == 0 && press.status().equals(PressRules.PRESSING), "after 35 ticks it is " + press.status()))
                    .thenIdle(10).thenExecute(() -> {
                        helper.assertTrue(made(press, AllItems.IRON_SHEET.get()) == 4, "one stroke made " + made(press, AllItems.IRON_SHEET.get()) + " sheets");
                        helper.assertTrue(count(press, 0, 4, Items.IRON_INGOT) == 0, "ingots are left on its pads");
                        int spent = PoweredPressBlockEntity.energyCapacity() - press.storedEnergy();
                        helper.assertTrue(spent == stroke() * Config.PRESS_ENERGY.get(), "a stroke, and idling after it, took " + spent + " FE");
                        helper.assertTrue(press.dust().get(DustKinds.METALLIC) == 1f && press.paid() == 0, "four sheets left " + press.dust().amounts() + " dust and " + press.paid() + " paid for");
                        helper.assertTrue(items.extractItem(4, 64, false).is(AllItems.IRON_SHEET.get()), "a pipe can't take the sheets");
                    }).thenSucceed();
        });
    }

    /** Create's Sturdy Sheet is lava, then the press twice: one stroke takes it one step on, and a second one ends it. */
    /** Its lights (the lit state) are on while it works and go out after, and the change of state leaves what it holds alone. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPoweredPressIsLitWhileItWorks(GameTestHelper helper) {
        at(helper, new BlockPos(1_916_520, 80, 0), (level, pos, press) -> {
            power(level, pos, 1_000_000);
            dust(level, pos, DustKinds.METALLIC, 4f);
            helper.startSequence().thenIdle(3).thenExecute(() -> {
                helper.assertTrue(!level.getBlockState(pos).getValue(PoweredPressBlock.LIT), "it is lit with nothing to do");
                items(level, pos).insertItem(0, new ItemStack(Items.IRON_INGOT), false);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(level.getBlockState(pos).getValue(PoweredPressBlock.LIT), "it is dark at work");
                helper.assertTrue(level.getBlockEntity(pos) == press && count(press, 0, PressRules.PADS, Items.IRON_INGOT) == 1, "lit, it lost its ingot");
            }).thenIdle(stroke() + PressMotion.LIGHT_TICKS + 3).thenExecute(() -> {
                helper.assertTrue(!level.getBlockState(pos).getValue(PoweredPressBlock.LIT), "it stays lit after its work");
                helper.assertTrue(made(press, AllItems.IRON_SHEET.get()) == 1, "it made " + made(press, AllItems.IRON_SHEET.get()) + " sheets");
                int[] lying = press.lying();
                helper.assertTrue(lying[0] == PressRules.PADS && lying[1] == -1, "the sheet does not lie on its first empty pad: " + java.util.Arrays.toString(lying));
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPoweredPressTakesAnAssemblyLineOneStepOn(GameTestHelper helper) {
        at(helper, new BlockPos(1_916_040, 80, 0), (level, pos, press) -> {
            power(level, pos, 1_000_000);
            dust(level, pos, DustKinds.METALLIC, 4f);
            ItemStack part = new ItemStack(AllItems.INCOMPLETE_REINFORCED_SHEET.get());
            part.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssembly(ResourceLocation.parse("create:sequenced_assembly/sturdy_sheet"), 1, 1 / 3f));
            IItemHandler items = items(level, pos);
            helper.assertTrue(items.insertItem(0, part.copy(), false).isEmpty(), "a pad refused the unfinished sheet");
            // The press that ends it lies beside one with a press still to go.
            helper.startSequence().thenIdle(stroke() + 5).thenExecute(() -> {
                ItemStack out = items.extractItem(4, 1, false);
                SequencedAssembly step = out.get(AllDataComponents.SEQUENCED_ASSEMBLY);
                helper.assertTrue(out.is(part.getItem()) && step != null && step.step() == 2, "one press made " + out + " at " + step);
                helper.assertTrue(items.insertItem(0, out, false).isEmpty() && items.insertItem(1, part.copy(), false).isEmpty(), "a pad refused the unfinished sheets");
            }).thenIdle(stroke() + 5).thenExecute(() -> {
                helper.assertTrue(made(press, AllItems.STURDY_SHEET.get()) == 1 && made(press, part.getItem()) == 1,
                        "the second stroke made " + made(press, AllItems.STURDY_SHEET.get()) + " done and " + made(press, part.getItem()) + " unfinished");
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPoweredPressWithAFullOutputLosesNothing(GameTestHelper helper) {
        at(helper, new BlockPos(1_916_080, 80, 0), (level, pos, press) -> {
            power(level, pos, 1_000_000);
            dust(level, pos, DustKinds.METALLIC, 4f);
            for (int slot = 4; slot < 12; slot++) {
                press.inventory().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            press.inventory().setStackInSlot(11, new ItemStack(AllItems.IRON_SHEET.get(), 63)); // room for one of the four
            IItemHandler items = items(level, pos);
            for (int pad = 0; pad < 4; pad++) {
                items.insertItem(pad, new ItemStack(Items.IRON_INGOT), false);
            }
            helper.startSequence().thenIdle(stroke() + 5).thenExecute(() -> {
                helper.assertTrue(made(press, AllItems.IRON_SHEET.get()) == 67 && count(press, 4, 12, AllItems.IRON_SHEET.get()) == 64, "it holds " + made(press, AllItems.IRON_SHEET.get()) + " sheets");
                helper.assertTrue(press.status().equals(PressRules.FULL) && first(press).endsWith(".full"), "with its output full it is " + press.status());
                items.insertItem(0, new ItemStack(Items.IRON_INGOT), false);
            }).thenIdle(stroke() + 5).thenExecute(() -> {
                helper.assertTrue(count(press, 0, 4, Items.IRON_INGOT) == 1 && made(press, AllItems.IRON_SHEET.get()) == 67, "it pressed on with its output full");
                items.extractItem(4, 64, false);
            }).thenIdle(3).thenExecute(() -> helper.assertTrue(count(press, 4, 12, AllItems.IRON_SHEET.get()) == 67, "what it held did not go out into the room made"))
                    .thenIdle(stroke() + 5).thenExecute(() -> helper.assertTrue(made(press, AllItems.IRON_SHEET.get()) == 68, "it made " + made(press, AllItems.IRON_SHEET.get()) + " in all"))
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPoweredPressWaitsForPowerDustAndRedstoneAndSaysSo(GameTestHelper helper) {
        at(helper, new BlockPos(1_916_120, 80, 0), (level, pos, press) -> {
            helper.assertTrue(!dust(level, pos, DustKinds.ICE, 1f), "it took Ice dust");
            IItemHandler items = items(level, pos);
            helper.startSequence().thenIdle(2).thenExecute(() -> {
                helper.assertTrue(first(press).endsWith("press.empty"), "with nothing on it, it says " + first(press));
                items.insertItem(0, new ItemStack(Items.IRON_INGOT), false);
                power(level, pos, 5 * Config.PRESS_ENERGY.get());
            }).thenIdle(2).thenExecute(() -> {
                helper.assertTrue(first(press).endsWith("press.no_dust") && press.storedEnergy() == 5 * Config.PRESS_ENERGY.get(), "without dust it says " + first(press) + " with " + press.storedEnergy() + " FE");
                dust(level, pos, DustKinds.METALLIC, 1f);
            }).thenIdle(stroke() + 10).thenExecute(() -> {
                helper.assertTrue(first(press).endsWith("press.no_power") && press.progress() == 5f / stroke(), "out of power it says " + first(press) + " at " + press.progress());
                helper.assertTrue(count(press, 0, 4, Items.IRON_INGOT) == 1 && press.dust().get(DustKinds.METALLIC) == 1f, "waiting cost it its ingot or its dust");
                level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                power(level, pos, 1_000_000);
            }).thenIdle(stroke() + 5).thenExecute(() -> {
                helper.assertTrue(first(press).endsWith("press.redstone") && press.progress() == 5f / stroke(), "under a signal it says " + first(press));
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            }).thenIdle(stroke()).thenExecute(() -> {
                helper.assertTrue(made(press, AllItems.IRON_SHEET.get()) == 1, "once it could, it made no sheet");
                helper.assertTrue(press.dust().get(DustKinds.METALLIC) == 0f && press.paid() == 3, "one sheet left " + press.paid() + " paid for");
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPoweredPressLoadsAsItWasSaved(GameTestHelper helper) {
        at(helper, new BlockPos(1_919_000, 80, 0), (level, pos, press) -> {
            power(level, pos, 1_000_000);
            dust(level, pos, DustKinds.METALLIC, 3f);
            items(level, pos).insertItem(0, new ItemStack(Items.IRON_INGOT), false);
            helper.startSequence().thenIdle(stroke() + 2).thenExecute(() -> items(level, pos).insertItem(1, new ItemStack(Items.IRON_INGOT), false)).thenIdle(stroke() / 2).thenExecute(() -> {
                press.setEnabled(false);
                CompoundTag saved = press.saveWithoutMetadata(level.registryAccess());
                float progress = press.progress();
                int energy = press.storedEnergy();
                helper.assertTrue(progress > 0.3f && press.paid() == 3, "the stroke to save is at " + progress);
                PoweredPressBlockEntity loaded = placed(level, pos);
                helper.assertTrue(loaded != press && loaded.storedEnergy() == 0, "the new press is the old one");
                loaded.loadWithComponents(saved, level.registryAccess());
                helper.assertTrue(loaded.progress() == progress && loaded.storedEnergy() == energy && !loaded.enabled(), "it came back at " + loaded.progress() + " with " + loaded.storedEnergy() + " FE");
                helper.assertTrue(loaded.paid() == 3 && loaded.dust().get(DustKinds.METALLIC) == 2f, "it came back with " + loaded.dust().amounts() + " dust and " + loaded.paid() + " paid for");
                loaded.setEnabled(true);
            }).thenIdle(stroke() / 2 + 3).thenExecute(() -> {
                PoweredPressBlockEntity loaded = (PoweredPressBlockEntity) level.getBlockEntity(pos);
                helper.assertTrue(made(loaded, AllItems.IRON_SHEET.get()) == 2, "the stroke did not go on from where it was: " + loaded.status() + " at " + loaded.progress());
                helper.assertTrue(loaded.paid() == 2 && loaded.dust().get(DustKinds.METALLIC) == 2f, "the second sheet took dust again");
            }).thenSucceed();
        });
    }

    /** Vanilla hoppers, through the item capability: one feeds it, one empties it, and what it can't press stays behind. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void hoppersFeedAndEmptyAPoweredPress(GameTestHelper helper) {
        at(helper, new BlockPos(1_919_040, 80, 0), (level, pos, press) -> {
            power(level, pos, 1_000_000);
            dust(level, pos, DustKinds.METALLIC, 4f);
            level.setBlock(pos.below(), Blocks.HOPPER.defaultBlockState(), 3);
            level.setBlock(pos.above(), Blocks.HOPPER.defaultBlockState(), 3);
            HopperBlockEntity in = (HopperBlockEntity) level.getBlockEntity(pos.above()), out = (HopperBlockEntity) level.getBlockEntity(pos.below());
            in.setItem(0, new ItemStack(Items.COBBLESTONE, 2));
            in.setItem(1, new ItemStack(Items.IRON_INGOT, 6));
            helper.succeedWhen(() -> {
                helper.assertTrue(out.countItem(AllItems.IRON_SHEET.get()) == 6, "the hopper below has " + out.countItem(AllItems.IRON_SHEET.get()) + " sheets");
                helper.assertTrue(in.countItem(Items.COBBLESTONE) == 2 && out.countItem(Items.IRON_INGOT) == 0 && in.countItem(Items.IRON_INGOT) == 0, "the hoppers moved what they should not");
            });
        });
    }

    private static void click(ServerPlayer player, ServerLevel level, BlockPos pos) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPoweredPressIsWorkedByHand(GameTestHelper helper) {
        at(helper, new BlockPos(1_919_080, 80, 0), (level, pos, press) -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.setData(ModAttachments.DUST, new DustData(Map.of(DustKinds.METALLIC, 20f)));
            power(level, pos, 1_000_000);
            click(player, level, pos);
            helper.assertTrue(press.dust().get(DustKinds.METALLIC) == 16f && player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 4f,
                    "an empty hand gave it " + press.dust().amounts() + " and kept " + player.getData(ModAttachments.DUST).amounts());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 6));
            click(player, level, pos);
            helper.assertTrue(count(press, 0, 4, Items.IRON_INGOT) == 4 && player.getMainHandItem().getCount() == 2, "a click left " + player.getMainHandItem() + " in the hand");
            helper.runAfterDelay(stroke() + 5, () -> {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                click(player, level, pos);
                helper.assertTrue(player.getMainHandItem().is(AllItems.IRON_SHEET.get()) && player.getMainHandItem().getCount() == 4 && made(press, AllItems.IRON_SHEET.get()) == 0,
                        "an empty hand took " + player.getMainHandItem());
                level.getServer().getPlayerList().remove(player);
                helper.succeed();
            });
        });
    }

    /** Told by hand to fetch from a press and bring to a chest: the press is where it fetches, not a Dust Tank it brings dust to. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDroneSetByHandFetchesFromAPoweredPress(GameTestHelper helper) {
        at(helper, new BlockPos(1_935_000, 80, 0), (level, pos, press) -> {
            BlockPos chest = pos.east();
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.setShiftKeyDown(true);
            ItemStack drone = new ItemStack(ModItems.HELPER_DRONE.get());
            for (BlockPos on : List.of(pos, chest)) {
                drone.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, drone, new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false)));
            }
            HelperLinks links = HelperDroneItem.links(drone);
            level.getServer().getPlayerList().remove(player);
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(links.source().equals(Optional.of(pos)) && links.destination().equals(Optional.of(chest)), "set on the press, then on the chest, it fetches from "
                    + links.source() + " and brings to " + links.destination());
            helper.succeed();
        });
    }

    /** The test pack's two recipes: one gives two things, the other a diamond half the time. With no room in the output all of it is held, as it was rolled. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPoweredPressRollsARecipeOnceAndKeepsEveryResult(GameTestHelper helper) {
        at(helper, new BlockPos(1_935_040, 80, 0), (level, pos, press) -> {
            power(level, pos, 1_000_000);
            dust(level, pos, DustKinds.METALLIC, 4f);
            for (int slot = 4; slot < 12; slot++) {
                press.inventory().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            for (int pad = 0; pad < 4; pad++) {
                helper.assertTrue(items(level, pos).insertItem(pad, new ItemStack(pad < 2 ? Items.QUARTZ_BLOCK : Items.BONE_BLOCK), false).isEmpty(), "pad " + pad + " refused its block");
            }
            int[] rolled = new int[1];
            helper.startSequence().thenIdle(stroke() + 5).thenExecute(() -> {
                helper.assertTrue(made(press, Items.AMETHYST_SHARD) == 4 && made(press, Items.EMERALD) == 2,
                        "two blocks of two results made " + made(press, Items.AMETHYST_SHARD) + " shards and " + made(press, Items.EMERALD) + " emeralds");
                helper.assertTrue(count(press, 0, 4, Items.BONE_BLOCK) == 0 && press.paid() == 0, "the blocks with a chance were not pressed and paid for");
                rolled[0] = made(press, Items.DIAMOND);
                helper.assertTrue(rolled[0] <= 2, "two blocks made " + rolled[0] + " diamonds");
            }).thenIdle(stroke() + 5).thenExecute(() -> helper.assertTrue(made(press, Items.DIAMOND) == rolled[0] && made(press, Items.EMERALD) == 2, "what it holds was made again")).thenSucceed();
        });
    }

    /** The recipes the server had before {@link #aPoweredPressNoticesAReload} gave it others, or null. */
    private static RecipeManager loaded;

    static {
        com.voidreclaimer.gametest.WarmRuns.onBegin(() -> loaded = null);
    }

    /** Gives the server another recipe manager, as a {@code /reload} does. */
    private static void recipes(ServerLevel level, RecipeManager manager) {
        try {
            Field field = ReloadableServerResources.class.getDeclaredField("recipes");
            field.setAccessible(true);
            field.set(level.getServer().getServerResources().managers(), manager);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterBatch(batch = "powered_press_reload")
    public static void recipesBack(ServerLevel level) {
        if (loaded != null) {
            recipes(level, loaded);
            loaded = null;
        }
    }

    /** What it said of a thing is forgotten as the recipes are loaded anew, both on its pads and at its door. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "powered_press_reload")
    public static void aPoweredPressNoticesAReload(GameTestHelper helper) {
        at(helper, new BlockPos(1_935_080, 80, 0), (level, pos, press) -> {
            RecipeManager full = level.getRecipeManager();
            RecipeManager without = new RecipeManager(level.registryAccess());
            without.replaceRecipes(full.getRecipes().stream().filter(recipe -> !recipe.id().equals(ResourceLocation.parse("create:pressing/iron_ingot"))).toList());
            loaded = full;
            recipes(level, without);
            helper.assertTrue(level.getRecipeManager() == without, "the server kept its recipes");
            power(level, pos, 1_000_000);
            dust(level, pos, DustKinds.METALLIC, 1f);
            press.inventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
            helper.startSequence().thenIdle(5).thenExecute(() -> {
                helper.assertTrue(press.status().equals(PressRules.EMPTY) && items(level, pos).insertItem(1, new ItemStack(Items.IRON_INGOT), false).getCount() == 1,
                        "with no recipe for it an ingot is taken, or pressed: " + press.status());
                recipesBack(level);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(press.status().equals(PressRules.PRESSING), "after the reload the ingot on its pad leaves it " + press.status());
                helper.assertTrue(items(level, pos).insertItem(1, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "after the reload it still refuses an ingot");
            }).thenSucceed();
        });
    }

    /** A bearing that finds no room for it: its things fall beside it, and its dust goes with its item. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPoweredPressABearingHasNoRoomForDropsWhole(GameTestHelper helper) {
        at(helper, new BlockPos(1_919_120, 80, 0), (level, pos, press) -> {
            dust(level, pos, DustKinds.METALLIC, 7f);
            press.inventory().setStackInSlot(0, new ItemStack(Items.DIAMOND));
            press.inventory().setStackInSlot(5, new ItemStack(Items.EMERALD, 9));
            press.inventory().setStackInSlot(12, new ItemStack(Items.QUARTZ, 2));
            AABB round = new AABB(pos).inflate(4);
            level.getEntitiesOfClass(ItemEntity.class, round).forEach(Entity::discard);
            BlockPos bearing = pos.below();
            level.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
            BearingContraption contraption = new BearingContraption(false, Direction.UP);
            try {
                helper.assertTrue(contraption.assemble(level, bearing), "the bearing took nothing up");
            } catch (AssemblyException e) {
                helper.fail("the bearing could not take it up: " + e.getMessage());
            }
            contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
            contraption.getStorage().initialize();
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, round).isEmpty(), "it dropped something as it was taken up");
            level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 3);
            contraption.addBlocksToWorld(level, new StructureTransform(contraption.anchor, Direction.Axis.Y, Rotation.NONE, Mirror.NONE));
            List<ItemStack> fell = level.getEntitiesOfClass(ItemEntity.class, round).stream().map(ItemEntity::getItem).toList();
            for (ItemStack want : List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.EMERALD, 9), new ItemStack(Items.QUARTZ, 2))) {
                helper.assertTrue(fell.stream().filter(stack -> ItemStack.matches(stack, want)).count() == 1, want + " is not once in " + fell);
            }
            List<ItemStack> blocks = fell.stream().filter(stack -> stack.is(ModBlocks.POWERED_PRESS.get().asItem())).toList();
            DustData carried = blocks.isEmpty() ? null : blocks.get(0).get(ModDataComponents.HELD_DUST.get());
            helper.assertTrue(fell.size() == 4 && carried != null && carried.get(DustKinds.METALLIC) == 7f, "it dropped as " + fell + " with " + carried);
            level.getEntitiesOfClass(ItemEntity.class, round).forEach(Entity::discard);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * It is made in the Replicator (row n1225w-press-price): shut until Expansion, refused one Power Cell short with nothing taken, and then
     * one press for the Mechanical Press, the components and the 60 dust, all of them used.
     */
    @GameTest(template = "empty")
    public static void theReplicatorMakesAPressFromExpansionOn(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_938_000.5, 80, 0.5);
        try {
            ResourceLocation recipe = VoidReclaimer.id("replicator/powered_press");
            player.getInventory().clearContent();
            List.of(new ItemStack(AllBlocks.MECHANICAL_PRESS.get()), new ItemStack(ModMaterials.POWER_CELL.get()), new ItemStack(ModMaterials.CIRCUIT.get(), 2),
                    new ItemStack(ModMaterials.PLATE.get(), 4)).forEach(player.getInventory()::add);
            player.setData(ModAttachments.DUST, DustData.of(30, 15, 0, 15));
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING).withUnlocked(Milestones.FIRST_DUST)
                    .withUnlocked(Milestones.FIRST_STRUCTURE).withUnlocked(Milestones.DIVERSIFIED));
            ReplicatorLogic.QueueResult early = Replicator.queue(player, recipe);
            helper.assertTrue(early == ReplicatorLogic.QueueResult.LOCKED, "before Expansion: " + early);
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.EXPANSION));
            ReplicatorLogic.QueueResult oneCell = Replicator.queue(player, recipe);
            helper.assertTrue(oneCell == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS && player.getInventory().countItem(ModMaterials.PLATE.get()) == 4,
                    "with one Power Cell: " + oneCell + ", plates left " + player.getInventory().countItem(ModMaterials.PLATE.get()));
            player.getInventory().add(new ItemStack(ModMaterials.POWER_CELL.get()));
            ReplicatorLogic.QueueResult whole = Replicator.queue(player, recipe);
            helper.assertTrue(whole == ReplicatorLogic.QueueResult.QUEUED, "with all of it: " + whole);
            // Skip to the last tick of the 90 s job.
            ReplicatorData data = Replicator.data(player);
            ReplicatorJob job = data.jobs().get(0);
            Replicator.store(player, data.withJobs(List.of(job.withProgress(job.total() - 1))));
            player.doTick();
            player.doTick();
            helper.assertTrue(player.getInventory().countItem(ModItems.POWERED_PRESS.get()) == 1, "no press was delivered");
            for (Item used : List.of(AllBlocks.MECHANICAL_PRESS.get().asItem(), ModMaterials.POWER_CELL.get(), ModMaterials.CIRCUIT.get(), ModMaterials.PLATE.get())) {
                helper.assertTrue(player.getInventory().countItem(used) == 0, used + " was not used");
            }
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
