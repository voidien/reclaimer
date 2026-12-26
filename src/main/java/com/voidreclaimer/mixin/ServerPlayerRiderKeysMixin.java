package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.HelmSeat;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A seat of ours learns when its rider's client first told the server which keys it holds: a Bunk asks, to tell a key held since before from one pressed. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerRiderKeysMixin {
    @Inject(method = "setPlayerInput", at = @At("TAIL"))
    private void void_reclaimer$hearKeys(float strafe, float forward, boolean jumping, boolean sneaking, CallbackInfo info) {
        if (((ServerPlayer) (Object) this).getVehicle() instanceof HelmSeat seat) {
            seat.hearKeys();
        }
    }
}
