package com.voidreclaimer.mixin;

import com.voidreclaimer.earth.EarthAir;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.world.level.Level;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Puts {@link EarthAir} under Sable's air pressure. Sable, Aeronautics, Simulated and Create Propulsion all read pressure through
 * this one method and nothing reads the data behind it, so changing the answer here reaches them all. Changing the data instead
 * would need a packet to each client and a repair after every datapack reload, and it would lose what the file says full air is.
 */
@Mixin(DimensionPhysicsData.class)
abstract class SablePressureMixin {
    @Inject(method = "getAirPressure", at = @At("RETURN"), cancellable = true)
    private static void void_reclaimer$thinAir(Level level, Vector3dc position, CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(cir.getReturnValue() * EarthAir.share(level));
    }
}
