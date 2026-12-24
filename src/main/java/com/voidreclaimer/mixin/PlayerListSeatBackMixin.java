package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.SeatBack;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A login does not make a Create seat again in the plot of a vessel that is not loaded yet, which left its rider there, millions of blocks
 * out: {@link SeatBack} seats them once the vessel is there.
 */
@Mixin(PlayerList.class)
abstract class PlayerListSeatBackMixin {
    @Inject(method = "load", at = @At("RETURN"), cancellable = true)
    private void void_reclaimer$seatLater(ServerPlayer player, CallbackInfoReturnable<Optional<CompoundTag>> info) {
        info.setReturnValue(info.getReturnValue().map(saved -> SeatBack.atLoad(player, saved)));
    }
}
