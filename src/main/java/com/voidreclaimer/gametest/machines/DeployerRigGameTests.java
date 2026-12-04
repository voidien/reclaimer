package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Rig {@code deployer}: a Deployer over a Depot. It is handed what a recipe applies, as a funnel would, and works on what is on the Depot, in deep space. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DeployerRigGameTests {
    private static final BlockPos AREA = new BlockPos(224_400, 80, 0);
    private static final BlockPos MOTOR = new BlockPos(0, 3, 2);
    private static final BlockPos DEPLOYER = new BlockPos(2, 3, 2);
    private static final BlockPos DEPOT = new BlockPos(2, 1, 2);

    private DeployerRigGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void everyDeployingRecipeRunsOnARealDeployer(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, AREA, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, AREA, "deployer");
            Rigs.turn(level, AREA.offset(MOTOR), 256);
            DepotBlockEntity depot = (DepotBlockEntity) level.getBlockEntity(AREA.offset(DEPOT));
            Rigs.<RecipeHolder<?>>runAll(helper, Rigs.recipes(level, AllRecipeTypes.DEPLOYING.getType()), 200, holder -> holder.id().getPath(),
                    holder -> {
                        var ingredients = holder.value().getIngredients();
                        depot.setHeldItem(ingredients.get(0).getItems()[0].copy());
                        var hand = level.getCapability(Capabilities.ItemHandler.BLOCK, AREA.offset(DEPLOYER), null);
                        helper.assertTrue(hand != null, "no item handler on the Deployer");
                        ItemStack applied = ingredients.get(1).getItems()[0].copy();
                        helper.assertTrue(hand.insertItem(0, applied, false).isEmpty(), "the Deployer refused " + applied);
                    },
                    holder -> {
                        ItemStack held = depot.getHeldItem();
                        Recipe<?> recipe = holder.value();
                        if (recipe.getIngredients().get(0).test(held)) {
                            return null;
                        }
                        ItemStack made = recipe.getResultItem(level.registryAccess());
                        return ItemStack.isSameItem(held, made) ? "" : "made " + held + ", wanted " + made;
                    },
                    holder -> {
                        depot.setHeldItem(ItemStack.EMPTY);
                        var hand = level.getCapability(Capabilities.ItemHandler.BLOCK, AREA.offset(DEPLOYER), null);
                        hand.extractItem(0, 64, false);
                    });
        });
    }
}
