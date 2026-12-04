package com.voidreclaimer.gametest.body;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Rig {@code assembly}: a belt under a Deployer, a Press and a Spout. Every Sequenced Assembly recipe we ship runs on it in deep space, real machines doing
 * each step. The test stands in for what a player builds round it: it fills the Deployer and the Spout with what the next step wants, and takes an item
 * at the end of the belt back to the start, as a return belt would.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AssemblyRigGameTests {
    private static final BlockPos AREA = new BlockPos(224_800, 80, 0);
    private static final BlockPos BELT_MOTOR = new BlockPos(0, 1, 3);
    private static final BlockPos BELT = new BlockPos(0, 1, 2);
    private static final BlockPos MACHINE_MOTOR = new BlockPos(0, 3, 2);
    private static final BlockPos DEPLOYER = new BlockPos(1, 3, 2);
    private static final BlockPos SPOUT = new BlockPos(3, 3, 2);
    private static final int LIMIT = 4_000;
    private static final int RPM = 64;
    /** Where an item comes to rest at the block at the belt's end, under the Spout. */
    private static final float END = 3.4f;
    private static final float START = 0.2f;

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    /** The last thing seen on the rig, for the log: "nothing happened" says little about a line with three machines on it. */
    private static String lastSeen = "nothing";

    private AssemblyRigGameTests() {}

    private static IItemHandler hand(ServerLevel level) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, AREA.offset(DEPLOYER), null);
    }

    private static IFluidHandler spout(ServerLevel level) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, AREA.offset(SPOUT), Direction.UP);
    }

    private static BeltBlockEntity belt(ServerLevel level) {
        return ((BeltBlockEntity) level.getBlockEntity(AREA.offset(BELT))).getControllerBE();
    }

    /**
     * Gets each machine ready for step {@code number}. The Deployer holds what the next deploying step wants even when this step isn't its own, because an
     * empty Deployer stops everything on the belt under it, as it does on a real line.
     */
    private static void prepare(ServerLevel level, List<SequencedRecipe<?>> sequence, int number) {
        for (int ahead = 0; ahead < sequence.size(); ahead++) {
            if (sequence.get((number + ahead) % sequence.size()).getRecipe() instanceof DeployerApplicationRecipe deploying) {
                IItemHandler hand = hand(level);
                if (!deploying.getRequiredHeldItem().test(hand.getStackInSlot(0))) {
                    hand.extractItem(0, 64, false);
                    hand.insertItem(0, deploying.getRequiredHeldItem().getItems()[0].copyWithCount(1), false);
                }
                break;
            }
        }
        if (sequence.get(number).getRecipe() instanceof FillingRecipe filling) {
            IFluidHandler tank = spout(level);
            FluidStack wanted = filling.getRequiredFluid().getFluids()[0];
            if (!filling.getRequiredFluid().test(tank.getFluidInTank(0))) {
                tank.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                tank.fill(wanted.copyWithAmount(Math.min(tank.getTankCapacity(0), wanted.getAmount() * 4)), IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    /** What the rig is doing with {@code recipe} this tick: null while it works, and then an empty text, or what went wrong. */
    private static String watch(ServerLevel level, RecipeHolder<?> holder) {
        var recipe = (SequencedAssemblyRecipe) holder.value();
        var items = belt(level).getInventory().getTransportedItems();
        if (items.isEmpty()) {
            return null;
        }
        TransportedItemStack item = items.get(0);
        ItemStack stack = item.stack;
        // A machine empties the stack it takes in the tick before its result goes on the belt.
        if (stack.isEmpty()) {
            return null;
        }
        ItemStack made = recipe.getResultItem(level.registryAccess());
        var assembly = stack.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        if (assembly == null && ItemStack.isSameItem(stack, made)) {
            return "";
        }
        if (assembly == null && !recipe.getIngredient().test(stack)) {
            return "it turned into " + stack + " on the way";
        }
        var sequence = recipe.getSequence();
        int number = (assembly == null ? 0 : assembly.step()) % sequence.size();
        Recipe<?> step = sequence.get(number).getRecipe();
        prepare(level, sequence, number);
        lastSeen = stack + " at " + item.beltPosition + ", step " + number + " of " + sequence.size() + " (" + step.getClass().getSimpleName() + "), hand " + hand(level).getStackInSlot(0)
                + ", tank " + spout(level).getFluidInTank(0).getAmount() + " " + spout(level).getFluidInTank(0).getHoverName().getString();
        if (item.beltPosition >= END && !(step instanceof FillingRecipe)) {
            item.beltPosition = START;
            item.prevBeltPosition = START;
        }
        return null;
    }

    /** What a recipe starts with: its input and its first step. */
    private static String start(SequencedAssemblyRecipe recipe) {
        Recipe<?> first = recipe.getSequence().get(0).getRecipe();
        String step = first instanceof DeployerApplicationRecipe deploying ? "deploy " + deploying.getRequiredHeldItem().getItems()[0].getItem()
                : first instanceof FillingRecipe filling ? "fill " + filling.getRequiredFluid().getFluids()[0].getFluid() : first.getClass().getSimpleName();
        return recipe.getIngredient().getItems()[0].getItem() + ", " + step;
    }

    /** Create takes the first assembly that fits an item and a step, so of two that start the same the second can never be made, and nothing else would say so. */
    @GameTest(template = "empty")
    public static void noTwoAssembliesStartTheSame(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        java.util.Map<String, String> starts = new java.util.HashMap<>();
        List<String> clashes = new java.util.ArrayList<>();
        for (RecipeHolder<?> holder : Rigs.recipes(level, AllRecipeTypes.SEQUENCED_ASSEMBLY.getType())) {
            String start = start((SequencedAssemblyRecipe) holder.value());
            String other = starts.put(start, holder.id().getPath());
            if (other != null) {
                clashes.add(other + " and " + holder.id().getPath() + " both start with " + start);
            }
        }
        helper.assertTrue(clashes.isEmpty(), String.join("; ", clashes));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 36_000)
    public static void everySequencedRecipeRunsOnARealLine(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, AREA, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, AREA, "assembly");
            Rigs.turn(level, AREA.offset(MACHINE_MOTOR), RPM);
            Rigs.turn(level, AREA.offset(BELT_MOTOR), RPM);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(belt(level) != null, "the belt didn't set itself up");
                // As a player who copies the rig scrolls its motor up: the belt must run under the machines, not away from them.
                helper.assertTrue(belt(level).getMovementFacing() == Direction.EAST,
                        "at " + RPM + " RPM the rig's belt runs " + belt(level).getMovementFacing() + ", away from its machines");
                Rigs.<RecipeHolder<?>>runAll(helper, Rigs.recipes(level, AllRecipeTypes.SEQUENCED_ASSEMBLY.getType()), LIMIT, holder -> holder.id().getPath(),
                        holder -> {
                            var recipe = (SequencedAssemblyRecipe) holder.value();
                            var item = new TransportedItemStack(recipe.getIngredient().getItems()[0].copyWithCount(1));
                            item.beltPosition = START;
                            item.prevBeltPosition = START;
                            belt(level).getInventory().addItem(item);
                        },
                        holder -> watch(level, holder),
                        holder -> {
                            LOGGER.info("Rig assembly left {} with {}", holder.id().getPath(), lastSeen);
                            belt(level).getInventory().getTransportedItems().clear();
                            hand(level).extractItem(0, 64, false);
                            spout(level).drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                        });
            });
        });
    }
}
