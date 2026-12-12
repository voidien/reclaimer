package com.voidreclaimer.mixin;

import net.minecraft.network.DisconnectionDetails;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The play-test recorder's leave reason (record-kicks-grace, 2026-12-11): every way a player's connection ends (a quit, a time out, a kick
 * such as vanilla's "Flying is not enabled on this server", the server's stop) reaches this {@code onDisconnect} with the reason the player
 * reads, just before the player is taken off the list and NeoForge's logout event fires. Its head hands the reason to the recorder, which
 * puts it in that player's {@code leave} line. It only reads: what vanilla does is untouched, and with no recording running it returns at once.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class PlaytestDisconnectMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "onDisconnect(Lnet/minecraft/network/DisconnectionDetails;)V", at = @At("HEAD"))
    private void void_reclaimer$recordLeaveReason(DisconnectionDetails details, CallbackInfo ci) {
        com.voidreclaimer.debug.PlaytestRecorder.disconnect(player, details.reason());
    }
}
