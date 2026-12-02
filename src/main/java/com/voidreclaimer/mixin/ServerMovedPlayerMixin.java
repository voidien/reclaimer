package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Holds;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.RelativeMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every position the server tells a player it is at (a teleport, vanilla pulling a move back, a jump's or a portal's move) is a move the
 * server made itself ({@link Holds#serverMoved}): a hold it starts on that player within a tick or two marks its word as placed by the
 * server, so the player's client takes the word's feet. The server's side of {@code ClientServerMovedMixin}. A respawn's packet goes out
 * while {@code player} is still the body that died: {@code Holds.onRespawn} marks the new one.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerMovedPlayerMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"))
    private void void_reclaimer$serverMoved(double x, double y, double z, float yaw, float pitch, Set<RelativeMovement> relative, CallbackInfo info) {
        Holds.serverMoved(player);
    }
}
