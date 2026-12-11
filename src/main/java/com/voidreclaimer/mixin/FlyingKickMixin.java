package com.voidreclaimer.mixin;

import com.voidreclaimer.flight.ThrusterFlight;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A body flying on its thrusters is never kicked for flying ("Flying is not enabled on this server"): on a server with {@code allow-flight}
 * off, vanilla kicks a player who floats over nothing for longer than gravity says it could, which in deep space's zero-G it never is
 * (no gravity, no limit) but where gravity is back, on ruined Earth or in a Gravity Generator's field, a hovering body would be after a few
 * seconds. The mod checks thruster flight itself ({@code ServerFlightHandler}). Singleplayer and LAN never kick: their server allows flight.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class FlyingKickMixin {
    @Inject(method = "getMaximumFlyingTicks", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$thrustersFly(Entity entity, CallbackInfoReturnable<Integer> info) {
        if (entity instanceof ServerPlayer player && ThrusterFlight.isActive(player)) {
            info.setReturnValue(Integer.MAX_VALUE);
        }
    }
}
