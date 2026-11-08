package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Holds;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The mouse turns a held player's look about its frame's up, not the world's (held bodies, plan step 2.2), so on a wall the view turns
 * past the world's straight up and down. NeoForge's {@code CalculatePlayerTurnEvent} carries only the sensitivity, so the turn is taken
 * where vanilla applies it. A rolled flyer's turn goes the way its rolled screen shows ({@code ClientFlightRoll.turn}, plan step 2.10).
 * Client only: the local player is the one the mouse turns.
 */
@Mixin(Entity.class)
public abstract class HeldTurnMixin {
    /** Vanilla's {@code turn} scales the mouse's movement by this into degrees. */
    private static final double DEGREES = 0.15;

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$turnInFrame(double yaw, double pitch, CallbackInfo info) {
        if ((Object) this instanceof LocalPlayer player && (Holds.turnLook(player, yaw * DEGREES, pitch * DEGREES)
                || com.voidreclaimer.client.input.ClientFlightRoll.turn(player, yaw * DEGREES, pitch * DEGREES))) {
            info.cancel();
        }
    }
}
