package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Holds;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A held body doesn't jump the vanilla way: that jump is along the world's up, which on a ship's wall throws it sideways. A mob held in a
 * frame stands where it is (the held-bodies plan: held mobs idle); a held player jumps along its frame's up ({@link Holds#jump}).
 */
@Mixin(LivingEntity.class)
abstract class HeldLivingEntityMixin {
    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$noWorldJumpWhenHeld(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Holds.isHeld(self)) {
            // A player jumps along its frame's up instead; a mob doesn't jump.
            Holds.jump(self);
            ci.cancel();
        }
    }
}
