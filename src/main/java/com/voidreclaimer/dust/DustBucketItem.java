package com.voidreclaimer.dust;

import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

/**
 * A bucket of dust, 10 of one kind (the owner's answer of 2026-12-22): one item for every kind, the kind on the stack
 * ({@code void_reclaimer:dust_kind}, an unknown one kept), shown in its name and its colour. An empty bucket takes a pool up into one
 * ({@link DustPoolBlock#pickupBlock}), and it pours a pool of its kind ({@link DustPour}); a tank, Create's Spout and its Item Drain fill and
 * empty it as any fluid bucket. It has no recipe. One with no kind (a {@code /give}) holds nothing and pours nothing.
 */
public class DustBucketItem extends BucketItem {
    public DustBucketItem(Properties properties) {
        super(DustFluid.SOURCE.get(), properties);
    }

    /** A bucket of {@code kind}. */
    public static ItemStack of(ResourceLocation kind) {
        ItemStack bucket = new ItemStack(ModItems.DUST_BUCKET.get());
        bucket.set(ModDataComponents.DUST_KIND.get(), kind);
        return bucket;
    }

    /** What {@code bucket} holds: a bucket of dust of its kind, or nothing when it has none. */
    public static FluidStack contents(ItemStack bucket) {
        ResourceLocation kind = bucket.get(ModDataComponents.DUST_KIND.get());
        return kind == null ? FluidStack.EMPTY : DustFluid.stack(kind, DustFluid.dust(DustPour.POOL_MB));
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation kind = stack.get(ModDataComponents.DUST_KIND.get());
        return kind == null ? super.getName(stack) : Component.translatable(getDescriptionId() + ".of", DustFluid.kindName(kind));
    }

    /**
     * Pours a pool of the bucket's kind at {@code pos}, or, when something stands there, against the face that was clicked. Never into a pool or
     * another fluid, whose own would be lost.
     */
    @Override
    public boolean emptyContents(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult result, @Nullable ItemStack container) {
        FluidStack dust = container == null ? FluidStack.EMPTY : contents(container);
        if (dust.isEmpty()) {
            return false;
        }
        if (!DustPour.pour(level, pos, dust, true)) {
            return result != null && emptyContents(player, level, result.getBlockPos().relative(result.getDirection()), null, container);
        }
        if (!level.isClientSide && !level.getBlockState(pos).isAir()) {
            level.destroyBlock(pos, true);
        }
        if (!DustPour.pour(level, pos, dust, false)) {
            return false;
        }
        playEmptySound(player, level, pos);
        return true;
    }

    /** The bucket as a fluid container: NeoForge's own bucket, which knows a bucket's fluid by its item, told the kind on the stack. */
    public static final class Container extends FluidBucketWrapper {
        public Container(ItemStack bucket) {
            super(bucket);
        }

        @Override
        public FluidStack getFluid() {
            // Filled or emptied, the container becomes another item, which NeoForge's own reading knows (an empty bucket holds nothing).
            return container.is(ModItems.DUST_BUCKET.get()) ? contents(container) : super.getFluid();
        }
    }
}
