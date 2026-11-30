package com.voidreclaimer.mixin;

import com.voidreclaimer.client.input.ClientGForce;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The server moved the local player (a {@code /tp}, an Ender Pearl, a correction of a move it refused, a vessel's carry): no flight, so the
 * client's G-force track starts again from where they land ({@link ClientGForce#teleported}), as the server's own does for a teleport
 * ({@code GForceMeter.onTeleport}). A move shorter than {@code GForceTrack.JUMP} (16 blocks) read as one tick's acceleration on the client
 * before, 5 blocks about 200 g, which it reported and the server took as far as its flight could do (3 g in a client look, 2026-11-30).
 * Client only. At the tail, so only the main thread's pass runs it: the network thread's first call is sent on by
 * {@code PacketUtils.ensureRunningOnSameThread}.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientTeleportGForceMixin {
    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void void_reclaimer$teleportIsNoFlight(ClientboundPlayerPositionPacket packet, CallbackInfo info) {
        ClientGForce.teleported();
    }
}
