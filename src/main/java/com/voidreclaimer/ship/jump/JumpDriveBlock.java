package com.voidreclaimer.ship.jump;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Jump Drive (jump drive PR 3; the Jump Drive page, rows {@code n1119l-jump-*}): a ship block any vessel carries, stations too, that
 * charges with Forge Energy for a jump. The drives aboard one vessel pool their charge. Right-click reads it. The jump itself, its riders and
 * its safety come in PR 4. See {@link JumpDriveBlockEntity}.
 */
public class JumpDriveBlock extends BaseEntityBlock {
    public static final MapCodec<JumpDriveBlock> CODEC = simpleCodec(JumpDriveBlock::new);

    public JumpDriveBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<JumpDriveBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new JumpDriveBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.JUMP_DRIVE.get(), JumpDriveBlockEntity::serverTick);
    }

    /** The player who places it owns it: a computer at it jumps to their places (jump drive PR 4b). */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer)
                && level.getBlockEntity(pos) instanceof JumpDriveBlockEntity drive) {
            drive.setOwner(player.getUUID());
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof JumpDriveBlockEntity drive) {
            if (drive.owner().isEmpty() && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer)) {
                drive.setOwner(player.getUUID());
            }
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                // The jump list (jump drive PR 5b), read from the vessel the player is aboard, or else this drive's; its top line is the
                // readout's pooled charge. Goggles and Jade still show the drive's own.
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(server, JumpList.payloadFor(server, pos));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
