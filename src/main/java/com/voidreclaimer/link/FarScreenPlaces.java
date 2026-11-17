package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Fills a player's {@link FarScreens}: a {@code #void_reclaimer:far_screens} machine joins when the player places it or opens it by
 * hand. A row leaves only when a loaded chunk shows its block gone ({@link #checked}): a break event misses explosions, ships and other
 * breakers, and a chunk that is not loaded says nothing, as with the relay list.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class FarScreenPlaces {
    private FarScreenPlaces() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level
                && event.getPlacedBlock().is(ModBlocks.FAR_SCREENS)) {
            note(player, GlobalPos.of(level.dimension(), event.getPos().immutable()));
        }
    }

    /** A right-click that reaches the block itself: a sneaking player with something in hand uses the item instead, as vanilla does. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onUsed(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.level().getBlockState(event.getPos()).is(ModBlocks.FAR_SCREENS)) {
            return;
        }
        if (player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) {
            return;
        }
        note(player, GlobalPos.of(player.level().dimension(), event.getPos().immutable()));
    }

    /** Adds {@code place} to the player's list. A new row goes to disk at once, so a crash right after keeps it; it happens once a machine. */
    public static void note(ServerPlayer player, GlobalPos place) {
        FarScreens list = player.getData(ModAttachments.FAR_SCREENS);
        if (list.has(place)) {
            return;
        }
        player.setData(ModAttachments.FAR_SCREENS, list.with(place));
        Links.saveNow(player.server);
    }

    /** The player's list with every row a loaded chunk shows gone dropped; an unloaded chunk, or a dimension not loaded, keeps its row. */
    public static FarScreens checked(ServerPlayer player) {
        FarScreens list = player.getData(ModAttachments.FAR_SCREENS);
        FarScreens next = list;
        for (GlobalPos place : list.places()) {
            ServerLevel level = player.server.getLevel(place.dimension());
            if (level != null && level.isLoaded(place.pos()) && !level.getBlockState(place.pos()).is(ModBlocks.FAR_SCREENS)) {
                next = next.without(place);
            }
        }
        if (next != list) {
            player.setData(ModAttachments.FAR_SCREENS, next);
        }
        return next;
    }
}
