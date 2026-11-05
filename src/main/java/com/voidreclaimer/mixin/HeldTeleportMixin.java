package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Holds;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every way a player is teleported on purpose takes it out of a ship's frame ({@link Holds#teleported}): a command, an ender pearl
 * ({@code changeDimension}, even within a dimension), chorus fruit, a tether's recall, linking into a shell. {@code ServerPlayer} has its
 * own of each of these, not calling {@code Entity}'s ({@code HeldEntityMixin} covers other bodies). Vanilla pulling a player's move back
 * goes straight to the connection's {@code teleport}, and leaves a hold alone.
 */
@Mixin(ServerPlayer.class)
abstract class HeldTeleportMixin {
    @Inject(method = {"teleportTo(DDD)V", "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V"}, at = @At("HEAD"))
    private void void_reclaimer$teleportHeld(CallbackInfo ci) {
        Holds.teleported((ServerPlayer) (Object) this);
    }

    @Inject(method = {"teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
            "changeDimension(Lnet/minecraft/world/level/portal/DimensionTransition;)Lnet/minecraft/world/entity/Entity;"}, at = @At("HEAD"))
    private void void_reclaimer$teleportHeldTo(CallbackInfoReturnable<?> cir) {
        Holds.teleported((ServerPlayer) (Object) this);
    }
}
