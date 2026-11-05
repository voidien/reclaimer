package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Holds;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A held body doesn't jump the vanilla way: that jump is along the world's up, which on a ship's wall throws it sideways. A mob held in a
 * frame stands where it is (the held-bodies plan: held mobs idle); a player's jump along the frame's up comes with walking in a frame.
 */
@Mixin(LivingEntity.class)
abstract class HeldLivingEntityMixin {
    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$noWorldJumpWhenHeld(CallbackInfo ci) {
        if (Holds.isHeld((LivingEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
