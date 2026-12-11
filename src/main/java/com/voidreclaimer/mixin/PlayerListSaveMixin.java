package com.voidreclaimer.mixin;

import com.voidreclaimer.debug.StandIns;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A stand-in second player ({@code debug standin}) leaves nothing on the disk: its player file, stats and advancements, which a logout,
 * an autosave and a stop all write through {@code PlayerList.save}, are never written.
 */
@Mixin(PlayerList.class)
abstract class PlayerListSaveMixin {
    @Inject(method = "save", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$skipStandIns(ServerPlayer player, CallbackInfo info) {
        if (StandIns.isStandIn(player.getUUID())) {
            info.cancel();
        }
    }
}
