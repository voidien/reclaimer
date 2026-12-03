package com.voidreclaimer.salvage;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.Comparator;
import com.voidreclaimer.api.relic.SalvagedWhole;
import com.voidreclaimer.registry.ModDataMaps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Breaking a salvageable block with the Salvage Tool module active (empty hand) removes it without its own item and refunds a fraction of the
 * dust its Replicator recipe cost (per block, so a recipe making 8 Scaffold refunds 1/8 of its cost per block). What it kept lets go as a hand
 * break lets go of it ({@link #letsGoOf}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Salvage {
    private Salvage() {}

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        BlockState state = event.getState();
        if (!state.is(ModBlocks.SALVAGEABLE) || Modules.activeType(player) != ToolModules.SALVAGE.get()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = event.getPos();
        if (com.voidreclaimer.registry.KeepsUnread.keepsAny(level.getBlockEntity(pos))) {
            // It keeps what no mod can read now: it breaks as any block, its item carrying them, never into dust.
            return;
        }
        event.setCanceled(true);
        ItemStack whole = state.getBlock() instanceof SalvagedWhole salvaged ? salvaged.salvaged(level.getBlockEntity(pos)) : ItemStack.EMPTY;
        java.util.List<ItemStack> kept = letsGoOf(level, pos, state, player);
        level.destroyBlock(pos, false, player);
        kept.forEach(stack -> net.minecraft.world.level.block.Block.popResource(level, pos, stack));
        com.voidreclaimer.body.Wear.onToolUse(player);
        // Inventory.add, which keeps out of the empty hand holding this very tool while another slot is free, and out of locked slots.
        if (!whole.isEmpty() && !player.getInventory().add(whole)) {
            player.drop(whole, false);
        }

        DustCost refund = refundOf(level, state);
        if (!refund.isFree()) {
            DustData dust = player.getData(ModAttachments.DUST);
            player.setData(ModAttachments.DUST, refund.giveTo(dust, DustData.capacity(player)));
        }
    }

    /**
     * What the block at {@code pos} lets go of as it is taken apart: what its own loot gives beside its own item, rolled as a player's break
     * with an empty hand rolls it, so a block that drops what it kept through its loot (an Uplink Seat's or a Relay's ion shields,
     * {@code IonShields.withUpgrade}) loses none of it to the Salvage Tool or the Salvage Turtle (saves-1, the 12-03 audit). What drops as it
     * is removed ({@code onRemove}: a container's contents, {@code SavedStacks.dropKept}) drops there as before. Nothing for a block whose loot
     * does not hold its own item (a Relic Core's shard, an ore's raw ore): that loot is the block itself, which salvage takes as dust or whole.
     * Read before the block goes, while its block entity is there. What it keeps that no mod can read never comes here: such a block is not
     * salvaged ({@link com.voidreclaimer.registry.KeepsUnread#keepsAny}).
     */
    public static java.util.List<ItemStack> letsGoOf(ServerLevel level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.Entity breaker) {
        Item own = state.getBlock().asItem();
        java.util.List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(state, level, pos, level.getBlockEntity(pos), breaker, ItemStack.EMPTY);
        if (drops.stream().noneMatch(stack -> !stack.isEmpty() && stack.is(own))) {
            return java.util.List.of();
        }
        return drops.stream().filter(stack -> !stack.isEmpty() && !stack.is(own)).toList();
    }

    /** The dust a salvaged {@code state} gives back: its value in the data map if it has one, otherwise the share of the cheapest Replicator recipe that makes its item. */
    public static DustCost refundOf(ServerLevel level, BlockState state) {
        DustCost value = valueOf(state.getBlock().asItem());
        return value != null ? value : refundFor(level.getRecipeManager(), state.getBlock().asItem(), Config.SALVAGE_REFUND.get().floatValue());
    }

    /** What {@code item} breaks down into by the data map {@code void_reclaimer:salvage_value}, for what no recipe makes; null if it isn't listed. */
    @Nullable
    public static DustCost valueOf(Item item) {
        return BuiltInRegistries.ITEM.wrapAsHolder(item).getData(ModDataMaps.SALVAGE_VALUE);
    }

    /**
     * Per-item refund: the cheapest Replicator recipe that makes only {@code item}, its cost divided by the output count.
     * Kits (several different items) count only when no such recipe exists; their cost is then shared evenly over every
     * part, so a kit never prices one part by the whole kit.
     */
    public static DustCost refundFor(RecipeManager recipes, Item item, float fraction) {
        Optional<ReplicatorRecipe> recipe = recipes.getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                .map(holder -> holder.value())
                .filter(r -> r.count(item) > 0)
                .min(Comparator.comparing((ReplicatorRecipe r) -> r.count(item) < r.totalCount())
                        .thenComparingDouble(Salvage::totalPerItem));
        return recipe.map(r -> r.cost().scale(fraction / r.totalCount())).orElse(DustCost.NONE);
    }

    private static float totalPerItem(ReplicatorRecipe recipe) {
        return recipe.cost().total() / recipe.totalCount();
    }
}
