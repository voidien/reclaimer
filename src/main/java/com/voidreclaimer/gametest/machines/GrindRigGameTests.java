package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Rigs {@code millstone} and {@code crusher}. Items don't fall in deep space, so the wheels are fed from above through their own
 * handler, as a funnel or chute does, and hand on to a Depot below.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GrindRigGameTests {
    private GrindRigGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void everyMillingRecipeRunsOnARealMillstone(GameTestHelper helper) {
        BlockPos area = new BlockPos(202_000, 80, 0);
        BlockPos at = area.offset(2, 2, 2);
        TestAreas.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "millstone");
            Rigs.turn(level, area.offset(2, 1, 2), 256);
            Rigs.<RecipeHolder<?>>runAll(helper, Rigs.recipes(level, AllRecipeTypes.MILLING.getType()), 200, holder -> holder.id().getPath(),
                    holder -> {
                        ItemStack input = holder.value().getIngredients().get(0).getItems()[0].copy();
                        IItemHandler millstone = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP);
                        helper.assertTrue(millstone.insertItem(0, input, false).isEmpty(), "the millstone refused " + input);
                    },
                    holder -> {
                        ItemStack made = ((MillstoneBlockEntity) level.getBlockEntity(at)).outputInv.getStackInSlot(0);
                        return made.isEmpty() ? null : ItemStack.isSameItem(made, holder.value().getResultItem(level.registryAccess())) ? "" : "made " + made;
                    },
                    holder -> ((MillstoneBlockEntity) level.getBlockEntity(at)).clearContent());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void everyCrushingRecipeRunsOnRealWheels(GameTestHelper helper) {
        BlockPos area = new BlockPos(203_000, 80, 0);
        BlockPos gap = area.offset(2, 2, 2);
        BlockPos depot = area.offset(2, 1, 2);
        TestAreas.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "crusher");
            Rigs.turn(level, area.offset(1, 2, 3), 256);
            Rigs.turn(level, area.offset(3, 2, 3), -256);
            // The wheels need a moment to turn and set up the controller between them.
            helper.runAfterDelay(40, () -> Rigs.<RecipeHolder<?>>runAll(helper, Rigs.recipes(level, AllRecipeTypes.CRUSHING.getType()), 200, holder -> holder.id().getPath(),
                    holder -> {
                        ItemStack input = holder.value().getIngredients().get(0).getItems()[0].copy();
                        IItemHandler wheels = level.getCapability(Capabilities.ItemHandler.BLOCK, gap, Direction.UP);
                        helper.assertTrue(wheels != null, "no controller between the wheels: " + level.getBlockState(gap));
                        helper.assertTrue(wheels.insertItem(0, input, false).isEmpty(), "the wheels refused " + input);
                    },
                    holder -> {
                        ItemStack made = ((DepotBlockEntity) level.getBlockEntity(depot)).getHeldItem();
                        return made.isEmpty() ? null : ItemStack.isSameItem(made, holder.value().getResultItem(level.registryAccess())) ? "" : "made " + made;
                    },
                    holder -> ((DepotBlockEntity) level.getBlockEntity(depot)).setHeldItem(ItemStack.EMPTY)));
        });
    }
}
