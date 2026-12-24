package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.SeatBack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A player saved while they ride something that stays aboard its vessel has their place beside it written down, for a login after a crash. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerRodeAboardMixin {
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void void_reclaimer$placeAboard(CompoundTag saved, CallbackInfo info) {
        SeatBack.saveRiding((ServerPlayer) (Object) this, saved);
    }
}
