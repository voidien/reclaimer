package com.voidreclaimer.fabricator;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The Fabricator: crafting in space, where there is no crafting table (the owner's answers of 2026-11-04). It runs vanilla crafting
 * recipes from what the body carries, on body energy, one timed job at a time. See {@link Fabricator} and {@link FabricatorBlockEntity}.
 */
public class FabricatorBlock extends BaseEntityBlock {
    public static final MapCodec<FabricatorBlock> CODEC = simpleCodec(FabricatorBlock::new);

    public FabricatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<FabricatorBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FabricatorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.FABRICATOR.get(), FabricatorBlockEntity::serverTick);
    }

    /** Opens its screen: what the body can make, the queue and the output. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FabricatorBlockEntity fabricator) {
            player.openMenu(fabricator);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /**
     * Placed by a player, it remembers them: a computer's job uses the recipes they have learned when the world limits crafting. A fake
     * player (a deployer's, a machine's) is no one's recipe book, so what it places has no owner.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player && !(player instanceof FakePlayer) && level.getBlockEntity(pos) instanceof FabricatorBlockEntity fabricator) {
            fabricator.setOwner(player.getUUID());
        }
    }

    /** Broken, it drops what it made and gives back what its jobs took: the work is lost, never the items. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock()) && level.getBlockEntity(pos) instanceof FabricatorBlockEntity fabricator) {
            for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), fabricator.output().getStackInSlot(slot).copy());
            }
            for (FabricatorJob job : fabricator.jobs()) {
                for (ItemStack paid : job.paid()) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), paid.copy());
                }
                // Dust is a mind's own and never drops: it goes back to whoever paid it, now or at their next login.
                if (level.getServer() != null && job.owner().isPresent()) {
                    DustOwed.owe(level.getServer(), job.owner().get(), job.dust());
                } else if (level instanceof ServerLevel server && !job.dust().isFree() && !JobDust.refund(server, pos, job)) {
                    // A job no body paid for (a computer's or a standing order's) was paid from a Dust Tank and from the reserves of players standing
                    // near: each of them has their share back; with no tank left to take the rest back, that is lost.
                    com.mojang.logging.LogUtils.getLogger().warn("A Fabricator broken at {} loses the dust {} of a job its tanks paid for: none has room", pos,
                            JobDust.blocksPart(job).amounts());
                }
            }
            if (fabricator.unreadHeld() > 0) {
                // Saved things from a mod that has gone can't drop as items: a break loses them, and says so.
                com.mojang.logging.LogUtils.getLogger().warn("A Fabricator broken at {} loses {} saved things that can't be read (their mod gone)",
                        pos, fabricator.unreadHeld());
            }
        }
        super.onRemove(state, level, pos, replacement, moved);
    }
}
