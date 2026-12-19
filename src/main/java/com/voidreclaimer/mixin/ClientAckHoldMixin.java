package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.debug.AckHold;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The one place this client confirms a server teleport: the end of {@code handleMovePlayer} sends the confirmation, then its own
 * position. {@code /vrclient holdack} ({@link AckHold}) holds the confirmation back; with the hold off (the default) it goes as it came.
 * The position after it goes at once either way (the server ignores it while it waits for the confirmation, as it would on a slow link).
 */
@Mixin(ClientPacketListener.class)
abstract class ClientAckHoldMixin {
    @WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/Connection;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void void_reclaimer$holdAck(Connection connection, Packet<?> packet, Operation<Void> original) {
        if (packet instanceof ServerboundAcceptTeleportationPacket ack && AckHold.hold(ack)) {
            return;
        }
        original.call(connection, packet);
    }
}
