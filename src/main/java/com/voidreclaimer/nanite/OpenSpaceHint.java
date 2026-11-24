package com.voidreclaimer.nanite;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.ModDimensions;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A block used at nothing says why nothing happened (the owner's answer of 2026-11-24, Running page row n1124c-first-block-wall): a block
 * needs a face to go against, and in open space only the Nanite Swarm sets one. In the replay of 2026-11-24 the First Structure objective
 * read "0 / 10 blocks placed", the hand held Scaffold, and a use at open space did nothing with no word; First Structure came 24 minutes
 * later.
 *
 * <p>The game sends a use of the held item only when the click met no block and no entity that took it, so this is exactly the click
 * that set nothing down. Deep space only: on Earth there is ground to build from.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class OpenSpaceHint {
    public static final String KEY = "message.void_reclaimer.nanite.open_space";

    private OpenSpaceHint() {}

    @SubscribeEvent
    static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer) && !player.isSpectator()) {
            Component line = line(player.level(), event.getItemStack());
            if (line != null) {
                player.displayClientMessage(line, true);
            }
        }
    }

    /** The action bar line for {@code held} used at nothing in {@code level}, or null when there is nothing to say: not a block, or not deep space. */
    @Nullable
    public static Component line(Level level, ItemStack held) {
        if (!(held.getItem() instanceof BlockItem) || !ModDimensions.isDeepSpace(level)) {
            return null;
        }
        return Component.translatable(KEY).withStyle(ChatFormatting.GRAY);
    }
}
