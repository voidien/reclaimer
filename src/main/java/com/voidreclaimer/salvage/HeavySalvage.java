package com.voidreclaimer.salvage;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ToolModuleType;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Heavy parts ({@code #void_reclaimer:heavy_salvage}): only a tool that {@link ToolModuleType#cutsHeavyParts() cuts heavy parts} breaks one,
 * the Heavy Salvage Tool, Mech and up (the owner's answers, rows n1207c-heavy-cutter and n1207c-heavy-name). Anything else in a survival hand
 * makes no headway on it, and a break that gets through anyway (another mod's) is refused. Creative breaks it as anything.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HeavySalvage {
    private HeavySalvage() {}

    /** Whether {@code player}'s active tool cuts heavy parts free. */
    public static boolean cuts(Player player) {
        ToolModuleType type = Modules.activeType(player);
        return type != null && type.cutsHeavyParts();
    }

    /** Whether {@code player} may break {@code state}: anything but a heavy part, and a heavy part with a heavy cutter or in creative. */
    public static boolean mayBreak(Player player, BlockState state) {
        return !state.is(ModBlocks.HEAVY_SALVAGE) || player.isCreative() || cuts(player);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onBreakSpeedTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.HEAVY_SALVAGE_BREAK_SPEED_ON_CLIENT, framed);
    }

    private static void onBreakSpeedTimed(PlayerEvent.BreakSpeed event) {
        if (!mayBreak(event.getEntity(), event.getState())) {
            event.setNewSpeed(0f);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !mayBreak(player, event.getState())) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("message.void_reclaimer.heavy_salvage.needs_cutter").withStyle(ChatFormatting.GRAY), true);
        }
    }
}
