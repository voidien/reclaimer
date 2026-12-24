package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.SeatBack;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla asks this to give a vehicle with one player on it to that player's own save, not its chunk's, and to take it out of the world with
 * them. One in a vessel's plot (a minecart, a contraption a bearing moves) belongs to the vessel and is written with it ({@link SeatBack}).
 */
@Mixin(Entity.class)
abstract class EntityRiddenAboardMixin {
    @Inject(method = "hasExactlyOnePlayerPassenger", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$staysAboard(CallbackInfoReturnable<Boolean> info) {
        if (SeatBack.staysAboard((Entity) (Object) this)) {
            info.setReturnValue(false);
        }
    }
}
