package com.voidreclaimer.gametest.ui;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import com.voidreclaimer.blackhole.MatterExtractorMenu;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.gametest.MenuFuzz;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.replicator.MatterExtractorPassGameTests;
import com.voidreclaimer.registry.ModBlocks;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * The menu fuzzer ({@link MenuFuzz}, which checked only the Station Anchor's chest, {@code AnchorChestGameTests}) run on the other menus
 * that hold a block's items (row n1116z-fuzz-every-menu): the Fabricator's output and the Matter Extractor's. Random clicks of every kind
 * a survival player can make, three seeds of 400 each on a block whose every slot is filled afresh, may neither make nor lose an item. The Dust Tank and the Replicator have no item
 * menu (the tank is used by hand and by pipes; the Replicator is a screen of its own over payloads), so there is nothing there to fuzz.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MenuFuzzGameTests {
    private MenuFuzzGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void randomClicksOnTheFabricatorsOutputMakeAndLoseNoItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(713_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(pos);
            fuzz(helper, level, pos, fabricator.output(), "the Fabricator's output",
                    player -> new FabricatorMenu(1, player.getInventory(), fabricator));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void randomClicksOnTheMatterExtractorsOutputMakeAndLoseNoItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(714_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, pos);
            fuzz(helper, level, pos, extractor.inventory(), "the Matter Extractor's output", player -> {
                level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                helper.assertTrue(player.containerMenu instanceof MatterExtractorMenu, "a right-click did not open the extractor: " + player.containerMenu);
                return player.containerMenu;
            });
        });
    }

    /** Fuzzes the menu {@code open} gives, three seeds, a fresh menu and a fresh {@link #fill} each. */
    private static void fuzz(GameTestHelper helper, ServerLevel level, BlockPos pos, IItemHandlerModifiable block, String what,
            Function<ServerPlayer, AbstractContainerMenu> open) {
        AABB around = new AABB(pos).inflate(24);
        level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
        String failed = null;
        try {
            for (long seed = 1210L; seed < 1213L && failed == null; seed++) {
                fill(level, around, player, block);
                AbstractContainerMenu menu = open.apply(player);
                player.containerMenu = menu;
                failed = MenuFuzz.fuzz(player, menu, block, 400, seed, 0);
                player.closeContainer();
            }
        } finally {
            TestPlayers.remove(player);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
        }
        helper.assertTrue(failed == null, what + " made or lost items: " + failed);
        helper.succeed();
    }

    /**
     * Every one of the block's slots filled and the player's inventory set afresh, before each seed: an output slot can only be emptied by
     * the clicks, so a seed run on what the one before left would find the outputs empty and test nothing of them.
     */
    private static void fill(ServerLevel level, AABB around, ServerPlayer player, IItemHandlerModifiable block) {
        level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
        ItemStack[] kinds = {new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 17), new ItemStack(Items.DIAMOND, 5),
                new ItemStack(Items.GOLD_INGOT, 9)};
        for (int slot = 0; slot < block.getSlots(); slot++) {
            block.setStackInSlot(slot, kinds[slot % kinds.length].copy());
        }
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 40));
        player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        player.getInventory().offhand.set(0, new ItemStack(Items.EMERALD, 2));
    }
}
