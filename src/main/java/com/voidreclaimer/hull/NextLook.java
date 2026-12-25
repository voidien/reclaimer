package com.voidreclaimer.hull;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** An empty hand that turns a piece through its looks, for the pieces of a cabin that have some. */
final class NextLook {
    private NextLook() {}

    /** The next {@code look} for an empty hand; anything in hand does what it does. */
    static InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, Property<?> look) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state.cycle(look));
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.6f, 1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
