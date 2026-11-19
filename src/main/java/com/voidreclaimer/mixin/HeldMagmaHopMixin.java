package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.space.hold.Holds;
import net.minecraft.world.entity.monster.MagmaCube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A held magma cube's hop goes along its frame's up, at its own power with its size's share ({@link Holds#hop}, {@link HeldSlimeHopMixin}). */
@Mixin(MagmaCube.class)
abstract class HeldMagmaHopMixin {
    @WrapOperation(method = "jumpFromGround", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/monster/MagmaCube;setDeltaMovement(DDD)V"))
    private void void_reclaimer$hopAlongTheFrame(MagmaCube self, double x, double y, double z, Operation<Void> original) {
        if (!Holds.hop(self, y)) {
            original.call(self, x, y, z);
        }
    }
}
