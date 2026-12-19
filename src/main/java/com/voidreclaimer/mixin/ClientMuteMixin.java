package com.voidreclaimer.mixin;

import com.voidreclaimer.client.debug.Mute;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every packet a connection sends goes through this overload of {@code send}; on this client's own connection (the one sending to the
 * server) {@code /vrclient mute} ({@link Mute}) drops what a quiet client would not send. With the mute off (the default) all goes as it came.
 */
@Mixin(Connection.class)
abstract class ClientMuteMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;Z)V", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$mute(Packet<?> packet, PacketSendListener listener, boolean flush, CallbackInfo info) {
        if (((Connection) (Object) this).getSending() == PacketFlow.SERVERBOUND && Mute.drops(packet)) {
            info.cancel();
        }
    }
}
