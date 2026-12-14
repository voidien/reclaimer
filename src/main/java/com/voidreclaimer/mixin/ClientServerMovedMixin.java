package com.voidreclaimer.mixin;

import com.voidreclaimer.flight.ThrusterFlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The server moved the local player (a teleport): noted till it flies again ({@link ThrusterFlight#serverMoved}), so a hold whose word
 * comes with the move is placed where the server stood it; a turn of the view the server told just before rolls a flyer's view with it
 * ({@code ClientFlightRoll.serverMoved}, a portal crossing's crew). Client only. At the tail, so only the main thread's pass runs it: the network
 * thread's first call is sent on by {@code PacketUtils.ensureRunningOnSameThread}. A body in a carried frame keeps the frame's speed
 * through it ({@code ShipFrame.serverMoved}).
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientServerMovedMixin {
    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void void_reclaimer$serverMoved(ClientboundPlayerPositionPacket packet, CallbackInfo info) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            ThrusterFlight.serverMoved(player);
            com.voidreclaimer.client.input.ClientFlightRoll.serverMoved(player);
            // A carried frame's body keeps the hull's speed through it (rejoin-drift-cause).
            var relative = packet.getRelativeArguments();
            com.voidreclaimer.flight.ShipFrame.serverMoved(player, relative.contains(net.minecraft.world.entity.RelativeMovement.X),
                    relative.contains(net.minecraft.world.entity.RelativeMovement.Y), relative.contains(net.minecraft.world.entity.RelativeMovement.Z));
        }
    }
}
