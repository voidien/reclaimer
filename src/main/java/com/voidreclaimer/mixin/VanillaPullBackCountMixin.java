package com.voidreclaimer.mixin;

import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.hold.Holds;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Counts vanilla's own pull backs of a moving player for {@code debug speedcheck} ({@code flight/SpeedCheckStats}): the "moved too quickly"
 * one (the second {@code teleport} of {@code handleMovePlayer}; the first is a sleeper's) and the "moved wrongly" one (the third: a claim
 * the server's own move did not reach, or one into a block), each with its gap and whether the player was held or just let go
 * ({@code space/hold/ReleaseGrace}). It only reads, before the pull back runs: what vanilla does is untouched.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class VanillaPullBackCountMixin {
    @Shadow
    public ServerPlayer player;

    @Shadow
    private double firstGoodX;

    @Shadow
    private double firstGoodY;

    @Shadow
    private double firstGoodZ;

    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;teleport(DDDFF)V", ordinal = 1))
    private void void_reclaimer$countTooQuick(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        // Measured as vanilla measures it: from where the player stood as the tick began, to the packet's own place.
        double dx = packet.getX(player.getX()) - firstGoodX;
        double dy = packet.getY(player.getY()) - firstGoodY;
        double dz = packet.getZ(player.getZ()) - firstGoodZ;
        count(true, Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;teleport(DDDFF)V", ordinal = 2))
    private void void_reclaimer$countWrongly(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        // From where the server's own move of the player ended to where the packet says it is.
        double dx = packet.getX(player.getX()) - player.getX();
        double dy = packet.getY(player.getY()) - player.getY();
        double dz = packet.getZ(player.getZ()) - player.getZ();
        count(false, Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    private void count(boolean tooQuick, double gap) {
        boolean held = Holds.isHeld(player);
        long sinceLetGo = Holds.ticksSinceLetGo(player);
        player.getData(ModAttachments.FLIGHT_TRACKER).stats().recordVanilla(tooQuick, gap, held, sinceLetGo, player.level().getGameTime());
        // The play-test recorder's pullback line and column (debug-record); it returns at once with no recording running.
        com.voidreclaimer.debug.PlaytestRecorder.pullBack(player, tooQuick, gap, held, sinceLetGo);
    }
}
