package com.voidreclaimer.gametest;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Rig {@code press}: a Mechanical Press over a Depot. Every pressing recipe we ship runs on it, item fed in from the side as a funnel would. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PressRigGameTests {
    private static final BlockPos AREA = new BlockPos(196_000, 80, 0);
    private static final BlockPos MOTOR = new BlockPos(0, 3, 2);
    private static final BlockPos DEPOT = new BlockPos(2, 1, 2);

    private PressRigGameTests() {}

    private static List<RecipeHolder<?>> recipes(ServerLevel level, RecipeType<?> type) {
        return level.getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.value().getType() == type && holder.id().getNamespace().equals(VoidReclaimer.MOD_ID))
                .sorted(Comparator.comparing(holder -> holder.id().toString()))
                .toList();
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void everyPressingRecipeRunsOnARealPress(GameTestHelper helper) {
        NaniteGameTests.inLoadedArea(helper, AREA, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, AREA, "press");
            Rigs.turn(level, AREA.offset(MOTOR), 256);
            BlockPos at = AREA.offset(DEPOT);
            RecipeType<?> pressing = AllRecipeTypes.PRESSING.getType();
            Rigs.<RecipeHolder<?>>runAll(helper, recipes(level, pressing), 100, holder -> holder.id().getPath(),
                    holder -> {
                        ItemStack input = holder.value().getIngredients().get(0).getItems()[0].copy();
                        IItemHandler depot = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
                        helper.assertTrue(depot != null, "no item handler on the depot");
                        helper.assertTrue(depot.insertItem(0, input, false).isEmpty(), "the depot refused " + input);
                    },
                    holder -> {
                        ItemStack held = ((DepotBlockEntity) level.getBlockEntity(at)).getHeldItem();
                        Recipe<?> recipe = holder.value();
                        if (recipe.getIngredients().get(0).test(held)) {
                            return null;
                        }
                        ItemStack made = recipe.getResultItem(level.registryAccess());
                        return ItemStack.isSameItem(held, made) ? "" : "made " + held + ", wanted " + made;
                    },
                    holder -> ((DepotBlockEntity) level.getBlockEntity(at)).setHeldItem(ItemStack.EMPTY));
        });
    }
}
