package com.voidreclaimer.body.runner;

import com.voidreclaimer.earth.FormerShips;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.flight.FlightSneakUse;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** A Runner's pack as an item, off the body: linking it to its home, and handing back what its bot still carries. */
public final class RunnerPacks {
    /** Ticks between tries to hand a stack back to whoever holds the pack. */
    private static final int UNLOAD_TICKS = 10;

    private RunnerPacks() {}

    /**
     * A sneak-use on a Fabricator makes it the home, as a Helper Drone's links are made: with the dimension, and the ship when it is aboard
     * one, so that another ship given the same plot later is not taken for it.
     */
    public static InteractionResult link(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null || !FlightSneakUse.sneaking(player)) {
            return InteractionResult.PASS;
        }
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof FabricatorBlockEntity)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.runner.not_a_home"), true);
            }
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server) {
            HelperLinks links = HelperLinks.EMPTY.withDestination(pos).madeIn(level.dimension());
            var ship = Ships.shipAt(server, pos);
            HelperLinks aboard = ship == null ? links : links.withShips(Map.of(pos.immutable(), ship.getUniqueId()));
            // On a docked ship the link says so at once: the ship may be let go before the pack is next at work.
            context.getItemInHand().set(ModDataComponents.HELPER_LINKS.get(), FormerShips.follow(server, aboard).orElse(aboard));
            player.displayClientMessage(Component.translatable("message.void_reclaimer.runner.home_set", pos.getX(), pos.getY(), pos.getZ()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Puts what the bot of the pack {@code stack} carries in the inventory of the player who holds it, as far as there is room. */
    public static void unload(ServerPlayer player, ItemStack stack) {
        RunnerTrip trip = Runners.trip(stack);
        if (trip == null || player.tickCount % UNLOAD_TICKS != 0 || !player.isAlive()) {
            return;
        }
        ItemStack left = RunnerPockets.put(player.getInventory(), trip.carried());
        if (left.isEmpty()) {
            stack.remove(ModDataComponents.RUNNER_TRIP.get());
        } else {
            stack.set(ModDataComponents.RUNNER_TRIP.get(), trip.held(left));
        }
    }

    /** Spills what a destroyed pack held. */
    public static void spill(ItemEntity entity) {
        List<ItemStack> held = empty(entity.getItem());
        if (!held.isEmpty()) {
            ItemUtils.onContainerDestroyed(entity, held);
        }
    }

    /** Takes what is in a pack out of it, for one that is about to go: the stack on its bot's hooks, and the filter items in its slots. */
    public static List<ItemStack> empty(ItemStack pack) {
        RunnerTrip trip = Runners.trip(pack);
        RunnerFilters filters = Runners.filters(pack);
        List<ItemStack> held = Stream.of(trip == null ? ItemStack.EMPTY : trip.carried(), realFilter(filters.bring()), realFilter(filters.sendHome()))
                .filter(stack -> !stack.isEmpty()).toList();
        pack.remove(ModDataComponents.RUNNER_TRIP.get());
        pack.remove(ModDataComponents.RUNNER_FILTERS.get());
        return held;
    }

    private static ItemStack realFilter(ItemStack filter) {
        return RunnerFilters.isFilterItem(filter) ? filter.copy() : ItemStack.EMPTY;
    }

    /** The tooltip's lines: its home, its filters, and what its bot still carries. */
    public static void describe(ItemStack stack, List<Component> tooltip) {
        if (!stack.has(ModDataComponents.RUNNER.get())) {
            return;
        }
        BlockPos home = Runners.links(stack).destination().orElse(null);
        tooltip.add((home == null ? Component.translatable("tooltip.void_reclaimer.runner.no_home")
                : Component.translatable("tooltip.void_reclaimer.runner.home", home.getX(), home.getY(), home.getZ())).withStyle(ChatFormatting.DARK_AQUA));
        RunnerFilters filters = Runners.filters(stack);
        filter(tooltip, "bring", filters.bring());
        filter(tooltip, "send_home", filters.sendHome());
        RunnerTrip trip = Runners.trip(stack);
        if (trip != null && trip.loaded()) {
            ItemStack carried = trip.carried();
            tooltip.add(Component.translatable("tooltip.void_reclaimer.runner.carries", carried.getCount(), carried.getHoverName()).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void filter(List<Component> tooltip, String key, ItemStack filter) {
        if (!filter.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.void_reclaimer.runner." + key, filter.getHoverName()).withStyle(ChatFormatting.GRAY));
        }
    }
}
