package com.voidreclaimer.mixin;

import com.voidreclaimer.client.debug.PlaytestRecorder;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Read only, for the play-test recorder ({@link PlaytestRecorder}, {@code /vrclient record}): where the local player stood as the server's
 * position packet came in (the head, on the main thread's pass only: the network thread's first call is sent on by
 * {@code PacketUtils.ensureRunningOnSameThread}, and the recorder ignores it) and where the packet put them (the tail), so each correction
 * is counted with its gap in blocks. Client only; does nothing while not recording.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPlaytestCorrectionMixin {
    @Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void void_reclaimer$playtestBefore(ClientboundPlayerPositionPacket packet, CallbackInfo info) {
        PlaytestRecorder.beforeServerMove();
    }

    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void void_reclaimer$playtestAfter(ClientboundPlayerPositionPacket packet, CallbackInfo info) {
        PlaytestRecorder.afterServerMove();
    }
}
