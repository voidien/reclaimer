package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.voidreclaimer.space.ZeroGDrops;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * A body's break in zero-G with its digging tool or the Salvage Tool runs inside a removal scope, so what the block held, dropped from its
 * {@code onRemove}, lies at rest where it stood as its loot does ({@link ZeroGDrops}). The scope closes when the break ends, also on a throw.
 */
@Mixin(ServerPlayerGameMode.class)
abstract class ZeroGBreakDropsMixin {
    @Shadow
    @Final
    protected ServerPlayer player;

    @Shadow
    protected ServerLevel level;

    @WrapMethod(method = "destroyBlock")
    private boolean void_reclaimer$contentsAtRest(BlockPos pos, Operation<Boolean> original) {
        if (!ZeroGDrops.bodyBreakPutsAtRest(player, level, pos)) {
            return original.call(pos);
        }
        return ZeroGDrops.removing(level, pos, () -> original.call(pos));
    }
}
