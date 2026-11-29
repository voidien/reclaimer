package com.voidreclaimer.space;

import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.voidreclaimer.VoidReclaimer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The vanilla dimensions are unreachable. Endgame travel goes to {@code void_reclaimer:ruined_earth} instead.
 * Players in creative or spectator mode may bypass the lock for debugging.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DimensionLock {
    private DimensionLock() {}

    public static boolean isLocked(ResourceKey<Level> dimension) {
        return dimension == Level.OVERWORLD || dimension == Level.NETHER || dimension == Level.END;
    }

    public static boolean canBypass(Player player) {
        return player.isCreative() || player.isSpectator();
    }

    /** A cross-dimension {@code /tp} the lock refuses fails with this, the line a portal shows, instead of vanilla's "Teleported". */
    public static final SimpleCommandExceptionType LOCKED = new SimpleCommandExceptionType(Component.translatable("message.void_reclaimer.dimension_locked"));

    /** Whether the lock keeps {@code entity} out of {@code to}: a locked dimension, for anything but a player in creative or spectator. */
    public static boolean refuses(Entity entity, ResourceKey<Level> to) {
        return isLocked(to) && !(entity instanceof Player player && canBypass(player));
    }

    /**
     * Covers portals and anything else that goes through changeDimension. A cross-dimension {@code /tp} or {@code /execute in ... run tp}
     * is refused before it gets here, by {@code TeleportCommandLockMixin}, so the command fails instead of saying "Teleported".
     */
    @SubscribeEvent
    static void onTravelToDimension(EntityTravelToDimensionEvent event) {
        Entity entity = event.getEntity();
        if (!refuses(entity, event.getDimension())) {
            return;
        }
        event.setCanceled(true);
        if (entity instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.dimension_locked"), true);
        }
    }

    /** Nether portals can't be lit in deep space; otherwise the destination portal would still generate. */
    @SubscribeEvent
    static void onPortalSpawn(BlockEvent.PortalSpawnEvent event) {
        LevelAccessor level = event.getLevel();
        if (level instanceof Level l && ModDimensions.isDeepSpace(l)) {
            event.setCanceled(true);
        }
    }
}
