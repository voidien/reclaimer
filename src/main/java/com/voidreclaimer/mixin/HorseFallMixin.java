package com.voidreclaimer.mixin;

import com.voidreclaimer.flight.GForceEntityHarm;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A horse's landing is vanilla's fall to charge, as any mob's is ({@link GForceEntityHarm#landed}). Horses, donkeys, mules and camels
 * (through {@code AbstractHorse}) and llamas (their own) have a {@code causeFallDamage} that never reaches {@code LivingEntity}'s, so
 * NeoForge's {@code LivingFallEvent} is never fired for them and the G-force of the stop would be charged on top of the fall.
 */
@Mixin({AbstractHorse.class, Llama.class})
abstract class HorseFallMixin {
    @Inject(method = "causeFallDamage", at = @At("HEAD"))
    private void void_reclaimer$landingIsTheFalls(float fallDistance, float multiplier, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        GForceEntityHarm.landed((LivingEntity) (Object) this);
    }
}
