package com.voidreclaimer.mixin;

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
 * The play-test recorder's {@code teleport} line (record-teleports, 2026-12-11): every server-side move of a player ends in this
 * {@code teleport} (a command's, a portal's, a respawn's, ours), so its head is where the recorder reads where the player stood and where
 * it goes. It only reads, before the move: what vanilla does is untouched, and with no recording running it returns at once.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class PlaytestTeleportMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"))
    private void void_reclaimer$recordTeleport(double x, double y, double z, float yaw, float pitch, Set<RelativeMovement> relative,
            CallbackInfo ci) {
        com.voidreclaimer.debug.PlaytestRecorder.teleport(player, x, y, z);
    }
}
