package com.voidreclaimer.mixin;

import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.space.ModDimensions;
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
 * <p>Nobody in deep space is kicked for floating either (deep-space-no-float-kick, 2026-12-11): vanilla's count reads only a move down the
 * world's y, and there a field pulls any way (a big rock's beside a body coasting round it) and a body held on a vessel's deck stands on a
 * sub-level, not on blocks of the level; a body that is neither on thrusters nor standing under a pull's down (a held body, a coasting one
 * in a rock's field, one with its thrusters switched off) was kicked "for floating too long" on a dedicated server, seen in the rock orbit
 * scene. The server's own checks of a deep-space body are the mod's ({@code ServerFlightHandler}, {@code space/hold}).
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class FlyingKickMixin {
    @Inject(method = "getMaximumFlyingTicks", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$thrustersFly(Entity entity, CallbackInfoReturnable<Integer> info) {
        if (entity instanceof ServerPlayer player && (ThrusterFlight.isActive(player) || ModDimensions.isDeepSpace(player.level()))) {
            info.setReturnValue(Integer.MAX_VALUE);
        }
    }
}
