package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import com.voidreclaimer.blackhole.MatterExtractorMenu;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ui.MenuRoundTripGameTests;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Matter Extractor's screen (black holes Phase 6, step 9b): a right-click opens its output, which a hand takes from and puts nothing in. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MatterExtractorMenuGameTests {
    private MatterExtractorMenuGameTests() {}

    /**
     * A right-click on a formed extractor opens its menu, which the client reads back as it was sent: its nine output slots and the
     * inventory. A shift-click takes an output stack into the inventory, and one from the inventory goes nowhere; a click takes a stack and
     * cannot put it back. A sneak-use still sets its casing down rather than open it, and once the block is gone the menu closes.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMatterExtractorsMenuTakesFromItsOutputAndPutsNothingIn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_200, 80, 2_800);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            try {
                MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, pos);
                extractor.inventory().setStackInSlot(0, new ItemStack(Items.DIAMOND, 10));
                extractor.inventory().setStackInSlot(4, new ItemStack(Items.COBBLESTONE, 5));
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);

                level.getBlockState(pos).useWithoutItem(level, player, hit);
                helper.assertTrue(player.containerMenu instanceof MatterExtractorMenu opened && opened.stillValid(player),
                        "a right-click did not open the extractor's menu: " + player.containerMenu);
                MatterExtractorMenu menu = (MatterExtractorMenu) player.containerMenu;
                MenuRoundTripGameTests.roundTrip(helper, level, player, "the Matter Extractor by hand", extractor, menu, false);
                helper.assertTrue(menu.slots.size() == MatterExtractorBlockEntity.OUTPUT_SLOTS + 36 && menu.pos().equals(pos),
                        "the menu has " + menu.slots.size() + " slots at " + menu.pos());
                helper.assertTrue(!menu.getSlot(1).mayPlace(new ItemStack(Items.DIRT)), "an output slot takes an item put in by hand");

                ItemStack moved = menu.quickMoveStack(player, 0);
                int diamonds = player.getInventory().countItem(Items.DIAMOND);
                helper.assertTrue(moved.is(Items.DIAMOND) && diamonds == 10 && extractor.inventory().getStackInSlot(0).isEmpty(),
                        "a shift-click on the diamonds moved " + moved + ": the inventory holds " + diamonds + ", the output's slot "
                                + extractor.inventory().getStackInSlot(0));
                // The order a shift-click fills the inventory in, kept as the menu moved its grid into the OUTPUT pane (the UI redo's
                // machine standard, row n1202k-ui-machine-menus): the hotbar from its right end first, as a chest's.
                helper.assertTrue(player.getInventory().getItem(8).is(Items.DIAMOND),
                        "a shift-click from the output did not fill the hotbar's right end first: slot 8 holds " + player.getInventory().getItem(8));

                int from = MatterExtractorBlockEntity.OUTPUT_SLOTS;
                for (; from < menu.slots.size() && !menu.getSlot(from).getItem().is(Items.DIAMOND); from++) {
                }
                ItemStack back = from < menu.slots.size() ? menu.quickMoveStack(player, from) : ItemStack.EMPTY;
                helper.assertTrue(back.isEmpty() && player.getInventory().countItem(Items.DIAMOND) == 10 && extractor.inventory().getStackInSlot(0).isEmpty(),
                        "a shift-click on the diamonds in the inventory (menu slot " + from + ") moved " + back + " back to the output: "
                                + extractor.inventory().getStackInSlot(0));

                menu.clicked(4, 0, ClickType.PICKUP, player);
                ItemStack carried = menu.getCarried().copy();
                helper.assertTrue(carried.is(Items.COBBLESTONE) && carried.getCount() == 5 && extractor.inventory().getStackInSlot(4).isEmpty(),
                        "a click on the cobblestone carries " + carried + " and leaves " + extractor.inventory().getStackInSlot(4));
                menu.clicked(5, 0, ClickType.PICKUP, player);
                helper.assertTrue(menu.getCarried().getCount() == 5 && extractor.inventory().getStackInSlot(5).isEmpty(),
                        "a click on an empty output slot put " + extractor.inventory().getStackInSlot(5) + " in it");
                menu.setCarried(ItemStack.EMPTY);
                player.closeContainer();

                player.setShiftKeyDown(true);
                level.getBlockState(pos).useWithoutItem(level, player, hit);
                player.setShiftKeyDown(false);
                helper.assertTrue(!extractor.formed() && !(player.containerMenu instanceof MatterExtractorMenu),
                        "a sneak-use left it formed " + extractor.formed() + " with the menu " + player.containerMenu);

                MatterExtractorMenu byHand = new MatterExtractorMenu(2, player.getInventory(), extractor);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(!byHand.stillValid(player), "the menu stays open on an extractor that is gone");
                helper.succeed();
            } finally {
                player.closeContainer();
                MatterExtractorPassGameTests.clear(level, List.of(pos));
                TestPlayers.remove(player);
            }
        });
    }
}
