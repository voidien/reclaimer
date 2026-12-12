package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.voidreclaimer.space.hold.Holds;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A held player's world position never comes from its client ({@code space/hold/CLAUDE.md}): its moves come in the ship's coordinates
 * ({@code HeldMovePayload}, swept by {@code Holds.acceptMove}) and the server places it by its own copy of the ship's pose. Vanilla's move
 * packet still carries the client's world position, placed by the client's copy of the pose, which lags the server's by the network's
 * delay: at a ship's speed that gap passed vanilla's "moved too quickly" (10 blocks) and "moved wrongly" (a quarter block) checks, which
 * pulled the player back on a dedicated server or for a LAN guest (never for the singleplayer owner, whom vanilla doesn't check). So for a
 * held player the packet's position is read as the server's own (as a packet with no position is) and only its look is taken, and a
 * position the server set itself is never "too quick". A player not held is checked as before, and the hold's own checks of a claim
 * (another frame, over 5 blocks, NaN) are untouched.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class HeldMovePacketMixin {
    @Shadow
    public ServerPlayer player;

    @Shadow
    private double firstGoodX;

    @Shadow
    private double firstGoodY;

    @Shadow
    private double firstGoodZ;

    @WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;getX(D)D"))
    private double void_reclaimer$heldX(ServerboundMovePlayerPacket packet, double serverX, Operation<Double> original) {
        return Holds.isHeld(player) ? serverX : original.call(packet, serverX);
    }

    @WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;getY(D)D"))
    private double void_reclaimer$heldY(ServerboundMovePlayerPacket packet, double serverY, Operation<Double> original) {
        return Holds.isHeld(player) ? serverY : original.call(packet, serverY);
    }

    @WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;getZ(D)D"))
    private double void_reclaimer$heldZ(ServerboundMovePlayerPacket packet, double serverZ, Operation<Double> original) {
        return Holds.isHeld(player) ? serverZ : original.call(packet, serverZ);
    }

    /**
     * The "moved too quickly" check measures from where the player stood as the tick began, and the frame has moved it since: a ship over
     * 10 blocks a tick would fail a held player on its own placing. Just after the server lets a held player go, that place is the server's
     * copy and the packet's is the client's lagging one: a gap within the carried speed's reach is spared for a few ticks
     * ({@code ReleaseGrace}).
     */
    @ModifyExpressionValue(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;isSingleplayerOwner()Z"))
    private boolean void_reclaimer$heldNotTooQuick(boolean owner, @Local(argsOnly = true) ServerboundMovePlayerPacket packet) {
        if (owner || Holds.isHeld(player)) {
            return true;
        }
        double dx = packet.getX(player.getX()) - firstGoodX;
        double dy = packet.getY(player.getY()) - firstGoodY;
        double dz = packet.getZ(player.getZ()) - firstGoodZ;
        return Holds.inReleaseGrace(player, Math.sqrt(dx * dx + dy * dy + dz * dz));
    }
}
