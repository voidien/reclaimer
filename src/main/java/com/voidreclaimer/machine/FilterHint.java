package com.voidreclaimer.machine;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.PlayerCache;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Says when Create's filter slot took a click (the owner's answer of 2026-11-23, row n1123c-filter-slot-hint). A click with an item on
 * the middle of a Basin's side, or on a Deployer's or a Funnel's filter slot, sets Create's filter and leaves the item in the hand;
 * Create says nothing, so in the playtest of 2026-11-23 the click looked lost. When the filter of the block a player clicked with an
 * item changes to something, the player's action bar reads "Filter set: click it with an empty hand to clear".
 *
 * <p>Create is not changed. The click is noted before Create sees it (the filter as it was), and the player's next ticks read the
 * filter again: Create sets a plain filter in the click itself, and one with an amount a few ticks later, when the client lets the
 * button go. A filter that was cleared, or one nothing changed within {@link #TICKS}, says nothing.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class FilterHint {
    private FilterHint() {}

    /** How long after a click the filter is read for a change: the client sends a filter with an amount when the button is let go. */
    static final int TICKS = 20;

    /** The click a player's filter change is waited for: where, on which face, what the filter was and until which game tick. */
    private record Watch(ResourceKey<Level> level, BlockPos pos, Direction face, ItemStack before, long until) {}

    /** The click each player's filter change is waited for; empty once it is done with. Forgotten at logout and at the server's stop. */
    private static final PlayerCache<Optional<Watch>> WATCHED = PlayerCache.create("filter hint");

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide || event.getItemStack().isEmpty() || !(event.getEntity() instanceof ServerPlayer player)
                || player instanceof FakePlayer || player.isSpectator()) {
            return;
        }
        watch(player, event.getPos(), event.getFace() == null ? Direction.UP : event.getFace());
    }

    /** Notes the filter of the block at {@code pos} as it stands, if it has one, for {@link #told} to compare. */
    public static boolean watch(ServerPlayer player, BlockPos pos, Direction face) {
        FilteringBehaviour filter = BlockEntityBehaviour.get(player.level(), pos, FilteringBehaviour.TYPE);
        if (filter == null) {
            return false;
        }
        WATCHED.put(player.getUUID(), Optional.of(new Watch(player.level().dimension(), pos.immutable(), face, filter.getFilter(face).copy(),
                player.level().getGameTime() + TICKS)));
        return true;
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (WATCHED.size() > 0 && event.getEntity() instanceof ServerPlayer player) {
            told(player);
        }
    }

    /** Reads the filter a player's click is watched for and tells them when it was set; true when it told. */
    public static boolean told(ServerPlayer player) {
        Optional<Watch> noted = WATCHED.get(player.getUUID());
        if (noted == null || noted.isEmpty()) {
            return false;
        }
        Watch watch = noted.get();
        FilteringBehaviour filter = watch.level().equals(player.level().dimension()) && player.level().getGameTime() <= watch.until()
                ? BlockEntityBehaviour.get(player.level(), watch.pos(), FilteringBehaviour.TYPE) : null;
        if (filter == null) {
            WATCHED.put(player.getUUID(), Optional.empty());
            return false;
        }
        ItemStack now = filter.getFilter(watch.face());
        if (!wasSet(watch.before(), now)) {
            if (!ItemStack.matches(watch.before(), now)) {
                // Changed, to nothing: the player cleared it and knows.
                WATCHED.put(player.getUUID(), Optional.empty());
            }
            return false;
        }
        WATCHED.put(player.getUUID(), Optional.empty());
        player.displayClientMessage(Component.translatable("message.void_reclaimer.filter_set"), true);
        return true;
    }

    /** Whether a filter that read {@code before} and now reads {@code now} was set by the click: it changed, to something. */
    static boolean wasSet(ItemStack before, ItemStack now) {
        return !now.isEmpty() && !ItemStack.matches(before, now);
    }
}
