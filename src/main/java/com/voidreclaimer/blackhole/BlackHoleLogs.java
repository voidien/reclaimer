package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.api.event.RelicLogDecodedEvent;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.ModDimensions;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * A log tagged {@code #void_reclaimer:finds_black_hole}, decoded at a Data Monolith, finds the black hole of deep space nearest the
 * Monolith's x and z for good (black holes Phase 3 PR 5: "Watch", the third earlier mind's log, by default), told to addons as
 * {@link BlackHoleFoundEvent#DECODED} with no finder, and to every player on the server where it lies. The Monolith stands on Earth;
 * the same x and z is the rule the Signal Map uses. Last, so a decode another listener cancels finds nothing.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleLogs {
    /** How many rings of regions round the Monolith's x and z a log looks: far past the next black hole, which every region holds. */
    private static final int RINGS = 3;

    private BlackHoleLogs() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDecoded(RelicLogDecodedEvent event) {
        if (!findsBlackHole(event.level().getServer(), event.log())) {
            return;
        }
        BlackHoles.Hole hole = decoded(event.level().getServer(), event.monolith());
        if (hole == null) {
            return;
        }
        Component told = Component.translatable("message.void_reclaimer.black_hole_log", Math.round(hole.centre().x), Math.round(hole.centre().z))
                .withStyle(ChatFormatting.LIGHT_PURPLE);
        for (ServerPlayer player : event.level().getServer().getPlayerList().getPlayers()) {
            player.displayClientMessage(told, false);
        }
    }

    /** Whether decoding {@code log} finds a black hole: it is tagged {@code #void_reclaimer:finds_black_hole}. */
    public static boolean findsBlackHole(MinecraftServer server, ResourceKey<Milestone> log) {
        return server.registryAccess().registry(VoidReclaimerRegistries.MILESTONE).flatMap(registry -> registry.getHolder(log))
                .map(holder -> holder.is(ModTags.FINDS_BLACK_HOLE)).orElse(false);
    }

    /**
     * Finds the black hole of deep space nearest {@code monolith}'s x and z for good, and returns it; null when deep space has none
     * within {@link #RINGS} regions, or none at all. One found already stays as it was.
     */
    @Nullable
    public static BlackHoles.Hole decoded(MinecraftServer server, BlockPos monolith) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlackHoles.Hole hole = space == null ? null : BlackHoles.nearest(space, Vec3.atCenterOf(monolith), RINGS);
        if (hole != null) {
            BlackHoles.find(space, hole, BlackHoleFoundEvent.DECODED, null);
        }
        return hole;
    }
}
