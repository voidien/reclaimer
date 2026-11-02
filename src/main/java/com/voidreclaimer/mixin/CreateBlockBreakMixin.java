package com.voidreclaimer.mixin;

import com.simibubi.create.foundation.utility.BlockHelper;
import com.voidreclaimer.asteroid.MachineDrops;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Create's drills break blocks here with no player, so no {@code BreakEvent} fires, and its {@code BlockDropsEvent} carries an empty list while the
 * real drops go straight to the machine, so neither event can change what comes out.
 */
@Mixin(BlockHelper.class)
abstract class CreateBlockBreakMixin {
    @Redirect(method = "destroyBlockAs", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private static List<ItemStack> void_reclaimer$machineShare(BlockState state, ServerLevel level, BlockPos pos, BlockEntity entity, Entity breaker, ItemStack tool) {
        List<ItemStack> drops = Block.getDrops(state, level, pos, entity, breaker, tool);
        return breaker == null ? MachineDrops.of(state, drops, level.random) : drops;
    }
}
