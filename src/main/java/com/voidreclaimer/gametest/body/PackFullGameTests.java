package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.body.PackFull;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** "PACK FULL" (the owner's answer of 2026-11-25, row n1125b-full-pack-cue): said only for an item the pack has no room for. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class PackFullGameTests {
    /** A full pack of tools refuses cobblestone; room in a slot, or a stack of cobblestone with room, takes it; a drop not yet pickable is no refusal. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFullPackSaysSoOnlyForAnItemItCannotTake(GameTestHelper helper) {
        BlockPos pos = new BlockPos(298_500, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5);
            ItemEntity drop = null;
            try {
                int locked = 0;
                for (int i = 0; i < player.getInventory().items.size(); i++) {
                    // Only the slots the body opens are filled: the locked ones stay empty, and an empty locked slot is no room.
                    if (InventoryLock.isLocked(player, i)) {
                        locked++;
                    } else {
                        player.getInventory().items.set(i, new ItemStack(Items.DIAMOND_PICKAXE));
                    }
                }
                helper.assertTrue(locked > 0, "the test player's body has no locked slot, so the test would not look at them");
                player.getInventory().offhand.set(0, new ItemStack(Items.DIAMOND_PICKAXE));
                helper.assertFalse(PackFull.refusing(player), "nothing lies near the player, and it said the pack was full");
                drop = new ItemEntity(level, player.getX(), player.getY(), player.getZ(), new ItemStack(Items.COBBLESTONE, 5));
                level.addFreshEntity(drop);
                drop.setDefaultPickUpDelay();
                helper.assertFalse(PackFull.refusing(player), "an item that cannot be picked up yet was counted as refused");
                drop.setNoPickUpDelay();
                helper.assertTrue(PackFull.refusing(player), "a full pack of tools did not refuse the cobblestone at its feet");
                player.getInventory().items.set(7, ItemStack.EMPTY);
                helper.assertFalse(PackFull.refusing(player), "an empty slot is room for the cobblestone");
                player.getInventory().items.set(7, new ItemStack(Items.COBBLESTONE, 60));
                helper.assertFalse(PackFull.refusing(player), "a stack of cobblestone with room for the 5 more is room for them");
                player.getInventory().items.set(7, new ItemStack(Items.COBBLESTONE, 64));
                helper.assertTrue(PackFull.refusing(player), "a full stack of cobblestone and nothing else free is no room");
                drop.setItem(new ItemStack(Items.DIAMOND_PICKAXE));
                helper.assertTrue(PackFull.refusing(player), "a tool does not stack onto tools: no room");
                drop.discard();
                helper.assertFalse(PackFull.refusing(player), "the item is gone and it still said the pack was full");
            } finally {
                if (drop != null) {
                    drop.discard();
                }
                player.getInventory().clearContent();
            }
            helper.succeed();
        });
    }
}
