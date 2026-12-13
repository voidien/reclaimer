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
        if (!salvages(player, state)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = event.getPos();
        if (com.voidreclaimer.registry.KeepsUnread.keepsAny(level.getBlockEntity(pos))) {
            // It keeps what no mod can read now: it breaks as any block, its item carrying them, never into dust.
            return;
        }
        java.util.List<ItemStack> kept = letsGoOf(level, pos, state, player);
        if (kept == null) {
            // Its own item carries what it keeps (a filled shulker box): it breaks as any block, its item carrying them, never into dust.
            return;
        }
        event.setCanceled(true);
        ItemStack whole = state.getBlock() instanceof SalvagedWhole salvaged ? salvaged.salvaged(level.getBlockEntity(pos)) : ItemStack.EMPTY;
        level.destroyBlock(pos, false, player);
        kept.forEach(stack -> putDown(level, pos, stack));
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
     * Whether {@code player} breaking {@code state} takes it apart: a survival body with the Salvage Tool active (hand empty) and the block
     * salvageable. One that keeps what no mod can read, or whose own item carries what it keeps, still breaks as any block ({@link #onBreak}).
     */
    public static boolean salvages(ServerPlayer player, BlockState state) {
        return !player.isCreative() && state.is(ModBlocks.SALVAGEABLE) && Modules.activeType(player) == ToolModules.SALVAGE.get();
    }

    /**
     * What the block at {@code pos} lets go of as it is taken apart: what its own loot gives beside the block itself, rolled as a player's break
     * with an empty hand rolls it, so a block that drops what it kept through its loot loses none of it to the Salvage Tool or the Salvage
     * Turtle (saves-1, the 12-03 audit). What drops as it is removed ({@code onRemove}: a container's contents, {@code SavedStacks.dropKept},
     * an Uplink Seat's or a Relay's ion shields since salvage-keeps-kept, {@code IonShields.dropAsItGoes}) drops there as before. Nothing for a block whose loot
     * does not hold its own item (a Relic Core's shard, an ore's raw ore): that loot is the block itself, which salvage takes as dust or whole.
     * "The block itself" is as many of its own item as its loot gives with no block entity to read, so a kept stack that happens to be the
     * same item still lets go. Null when that own item comes out carrying something (a filled shulker box, a machine whose item keeps its
     * tanks): taken apart, what it keeps would go with the item into dust, so such a block is not salvaged but breaks as any block, as one
     * keeping what no mod can read does ({@link com.voidreclaimer.registry.KeepsUnread#keepsAny}, which is asked first and never comes here).
     * Read before the block goes, while its block entity is there.
     */
    @Nullable
    public static java.util.List<ItemStack> letsGoOf(ServerLevel level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.Entity breaker) {
        Item own = state.getBlock().asItem();
        java.util.List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(state, level, pos, level.getBlockEntity(pos), breaker, ItemStack.EMPTY);
        if (drops.stream().noneMatch(stack -> !stack.isEmpty() && stack.is(own))) {
            return java.util.List.of();
        }
        int itself = net.minecraft.world.level.block.Block.getDrops(state, level, pos, null, breaker, ItemStack.EMPTY).stream()
                .filter(stack -> stack.is(own)).mapToInt(ItemStack::getCount).sum();
        ItemStack plain = new ItemStack(own);
        java.util.List<ItemStack> kept = new java.util.ArrayList<>();
        for (ItemStack stack : drops) {
            if (stack.isEmpty()) {
                continue;
            }
            if (itself > 0 && stack.is(own)) {
                if (!ItemStack.isSameItemSameComponents(stack, plain)) {
                    return null;
                }
                int taken = Math.min(itself, stack.getCount());
                itself -= taken;
                if (stack.getCount() > taken) {
                    kept.add(stack.copyWithCount(stack.getCount() - taken));
                }
            } else {
                kept.add(stack);
            }
        }
        return kept;
    }

    /**
     * Puts down {@code stack}, which a block taken apart at {@code pos} let go of: in zero-G at rest in the middle of where it stood, as a body's
     * digging tool's drops are (the owner's row {@code n1125d-drops-fly-ten-blocks}: the game's toss of 0.2 blocks a tick carries a drop about
     * 10 blocks out of the Tractor Beam's reach with no gravity); under gravity tossed as any block's drop. A Relay's and an Uplink Seat's ion
     * shields go down this way as the block goes ({@code IonShields.dropAsItGoes}).
     */
    public static void putDown(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (!com.voidreclaimer.space.ZeroGravity.isZeroG(level, pos)) {
            net.minecraft.world.level.block.Block.popResource(level, pos, stack);
            return;
        }
        if (stack.isEmpty() || !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS) || level.restoringBlockSnapshots) {
            return;
        }
        net.minecraft.world.phys.Vec3 middle = net.minecraft.world.phys.Vec3.atCenterOf(pos);
        net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(level, middle.x, middle.y, middle.z, stack, 0.0, 0.0, 0.0);
        com.voidreclaimer.space.ZeroGDrops.putAtRest(drop, pos);
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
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
     * Per-item refund: the cheapest Replicator recipe that makes only {@code item}, its cost divided by the output count. A recipe that
     * takes the item it gives (an upgrade, {@link ReplicatorRecipe#makes}) is not a way to make it, and never counts.
     * Kits (several different items) count only when no such recipe exists; their cost is then shared evenly over every
     * part, so a kit never prices one part by the whole kit.
     */
    public static DustCost refundFor(RecipeManager recipes, Item item, float fraction) {
        Optional<ReplicatorRecipe> recipe = recipes.getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                .map(holder -> holder.value())
                .filter(r -> r.makes(item))
                .min(Comparator.comparing((ReplicatorRecipe r) -> r.count(item) < r.totalCount())
                        .thenComparingDouble(Salvage::totalPerItem));
        return recipe.map(r -> r.cost().scale(fraction / r.totalCount())).orElse(DustCost.NONE);
    }

    private static float totalPerItem(ReplicatorRecipe recipe) {
        return recipe.cost().total() / recipe.totalCount();
    }
}
