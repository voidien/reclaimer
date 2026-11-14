package com.voidreclaimer.asteroid;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The rocks Asteroid Tugs hold now, by their ships' ids: no block of one is mined while it is towed (the owner's answers on the tug,
 * 2026-11-02), by a body's drill, a turtle or a Create drill. A tug tells this list as it loads holding a rock, takes one, lets one go and
 * unloads, so a rock whose tug is not loaded is not held here and can be mined. Kept by nothing: tugs fill it again as they load.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class TowedRocks {
    /** Each held rock's ship, with the tugs holding it (their blocks, as longs, in their own ships' plots). */
    private static final Map<UUID, Set<Long>> HELD = new HashMap<>();

    private TowedRocks() {}

    static void hold(UUID rock, BlockPos tug) {
        HELD.computeIfAbsent(rock, id -> new HashSet<>()).add(tug.asLong());
    }

    static void letGo(UUID rock, BlockPos tug) {
        Set<Long> tugs = HELD.get(rock);
        if (tugs != null && tugs.remove(tug.asLong()) && tugs.isEmpty()) {
            HELD.remove(rock);
        }
    }

    /** Whether a tug holds the ship with this id now. */
    public static boolean isTowed(UUID ship) {
        return HELD.containsKey(ship);
    }

    /** Whether the block at {@code pos} is part of a rock a tug holds now (so it can't be mined). */
    public static boolean isTowed(ServerLevel level, BlockPos pos) {
        if (HELD.isEmpty()) {
            return false;
        }
        ServerSubLevel ship = Ships.shipAt(level, pos);
        return ship != null && isTowed(ship.getUniqueId());
    }

    /** Before the drill's own rules ({@code Drilling}): a towed rock is not mined at all, by a body or a turtle. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isTowed(level, event.getPos())) {
            return;
        }
        event.setCanceled(true);
        if (event.getPlayer() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.tug.no_mining").withStyle(ChatFormatting.GRAY), true);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        HELD.clear();
    }
}
