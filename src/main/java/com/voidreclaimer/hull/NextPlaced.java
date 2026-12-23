package com.voidreclaimer.hull;

import com.voidreclaimer.VoidReclaimer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** What a click with a block in hand would set down, and where: what the outline of the next block shows (part-outline). */
public record NextPlaced(BlockPos pos, BlockState state) {
    /** Whether {@code stack} is a block of this mod: only those are outlined, other mods' blocks have their own ways of showing it. */
    public static boolean shows(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(VoidReclaimer.MOD_ID);
    }

    /** What the block in the hand of {@code asked} goes in as, by the rules the item itself places by; null when a click would place nothing. */
    @Nullable
    public static NextPlaced of(BlockPlaceContext asked) {
        if (!(asked.getItemInHand().getItem() instanceof BlockItem item) || !asked.canPlace()) {
            return null;
        }
        BlockPlaceContext context = item.updatePlacementContext(asked);
        BlockState state = context == null ? null : item.getBlock().getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        BlockPos pos = context.getClickedPos();
        CollisionContext body = context.getPlayer() == null ? CollisionContext.empty() : CollisionContext.of(context.getPlayer());
        return state.canSurvive(context.getLevel(), pos) && context.getLevel().isUnobstructed(state, pos, body) ? new NextPlaced(pos, state) : null;
    }
}
