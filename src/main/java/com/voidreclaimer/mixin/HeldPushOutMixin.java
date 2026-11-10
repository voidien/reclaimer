package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Holds;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla pushes its own player out of blocks beside its feet, taking its box as upright: four columns a third of its width round its
 * position. A body held on a wall of world blocks (the world's own frame, held bodies plan step 3.3) has the wall itself there, so the
 * push kept it hovering off the wall, falling for ever. A held body's frame keeps it out of blocks ({@code Holds.sweep}), so it gets no
 * such push. Client only: only the local player is pushed so.
 */
@Mixin(LocalPlayer.class)
public abstract class HeldPushOutMixin {
    @Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$noPushOutWhenHeld(double x, double z, CallbackInfo info) {
        if (Holds.isHeld((LocalPlayer) (Object) this)) {
            info.cancel();
        }
    }
}
