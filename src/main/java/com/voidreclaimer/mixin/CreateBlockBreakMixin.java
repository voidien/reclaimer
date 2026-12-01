package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.voidreclaimer.asteroid.MachineDrops;
import com.voidreclaimer.asteroid.TowedRocks;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create's drills break blocks here with no player, so no {@code BreakEvent} fires, and its {@code BlockDropsEvent} carries an empty list while the
 * real drops go straight to the machine, so neither event can change what comes out. For the same reason a rock an Asteroid Tug holds is
 * kept from Create's drills here ({@link TowedRocks}). The drops hook wraps the call rather than redirecting it, so another addon's hook on the
 * same call chains with ours instead of stopping the game at start.
 */
@Mixin(BlockHelper.class)
abstract class CreateBlockBreakMixin {
    @Inject(method = "destroyBlockAs", at = @At("HEAD"), cancellable = true)
    private static void void_reclaimer$notATowedRock(Level level, BlockPos pos, Player player, ItemStack tool, float effectChance,
            Consumer<ItemStack> dropped, CallbackInfo info) {
        if (level instanceof ServerLevel server && TowedRocks.isTowed(server, pos)) {
            info.cancel();
        }
    }

    @WrapOperation(method = "destroyBlockAs", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private static List<ItemStack> void_reclaimer$machineShare(BlockState state, ServerLevel level, BlockPos pos, BlockEntity entity, Entity breaker, ItemStack tool,
            Operation<List<ItemStack>> original) {
        List<ItemStack> drops = original.call(state, level, pos, entity, breaker, tool);
        return breaker == null ? MachineDrops.of(state, drops, level.random) : drops;
    }
}
