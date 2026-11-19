package com.voidreclaimer.mixin;

import com.voidreclaimer.space.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No snow and no ice from the weather in deep space. Deep space has skylight, so its level follows the overworld's rain, and vanilla's
 * {@code ServerLevel.tickPrecipitation} then laid snow layers on the top of every high column, rocks and stations alike, and froze open
 * water there, rain or not: {@code Biome.shouldSnow} and {@code shouldFreeze} ignore the biome's {@code has_precipitation: false}, and
 * {@code deep_space}'s temperature of 0.5 falls below freezing with height, above about y 360 (found by {@code debug drift why},
 * 2026-11-19). Deep space has no weather of vanilla's (its weather is the mod's own, {@code weather/}), so the tick does nothing there.
 * Snow already laid stays, and drifts along with its rock ({@code #void_reclaimer:drifts_along}).
 */
@Mixin(ServerLevel.class)
abstract class DeepSpaceFrostMixin {
    @Inject(method = "tickPrecipitation", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$noSnowOrIceInDeepSpace(BlockPos pos, CallbackInfo ci) {
        if (ModDimensions.isDeepSpace((ServerLevel) (Object) this)) {
            ci.cancel();
        }
    }
}
