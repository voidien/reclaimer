package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.space.hold.Holds;
import net.minecraft.world.entity.monster.Slime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A held slime's hop goes along its frame's up ({@link Holds#hop}). Its own {@code jumpFromGround} sets the world's up speed and never
 * calls {@code LivingEntity}'s, which {@link HeldLivingEntityMixin} answers for, so on a turned deck it hopped along the world's up. A
 * magma cube has a hop of its own too ({@link HeldMagmaHopMixin}).
 */
@Mixin(Slime.class)
abstract class HeldSlimeHopMixin {
    @WrapOperation(method = "jumpFromGround", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/monster/Slime;setDeltaMovement(DDD)V"))
    private void void_reclaimer$hopAlongTheFrame(Slime self, double x, double y, double z, Operation<Void> original) {
        if (!Holds.hop(self, y)) {
            original.call(self, x, y, z);
        }
    }
}
