package com.voidreclaimer.mixin;

import com.voidreclaimer.space.StormInSpace;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.WindTurbineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A wind turbine of Create: Advanced Electricity finds no wind in deep space ({@link StormInSpace#wind}; the owner's answer of
 * 2026-11-27, row n1127a-wind-turbines-in-space). The turbine works its wind out once a second from the game time, its height, the weather
 * and the free air round its rotor, and what it makes follows from that wind alone: here the wind is set to none before that sum, and a
 * turbine that had some (one carried in from another dimension, or placed before this rule) tells its clients once, as the addon does.
 */
@Mixin(value = WindTurbineBlockEntity.class, remap = false)
abstract class WindInSpaceMixin {
    @Shadow
    private float wind;
    @Shadow
    private float lastSentWind;

    @Inject(method = "updateWind", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$noWindInSpace(Level level, BlockPos pos, CallbackInfo ci) {
        if (StormInSpace.wind(level)) {
            return;
        }
        if (wind != 0f || lastSentWind != 0f) {
            wind = 0f;
            lastSentWind = 0f;
            BlockEntity self = (BlockEntity) (Object) this;
            self.setChanged();
            level.sendBlockUpdated(pos, self.getBlockState(), self.getBlockState(), 2);
        }
        ci.cancel();
    }
}
