package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Holds;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A held rabbit or sniffer doesn't jump, nor take the nudge its own {@code jumpFromGround} adds after vanilla's jump (0.1 along its world
 * facing when it means to move and stands nearly still): {@link HeldLivingEntityMixin} cancels only the jump it calls, and the frame
 * would take the nudge in as a push and slide it across its deck. A held mob doesn't jump (a slime's hop aside, {@link HeldSlimeHopMixin}).
 */
@Mixin({Rabbit.class, Sniffer.class})
abstract class HeldJumpNudgeMixin {
    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$noNudgeWhenHeld(CallbackInfo ci) {
        if (Holds.isHeld((LivingEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
