package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.SeatBack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A vessel's plot that unloads takes what stands in it out of the world with its riders, players too. A player on what stays aboard
 * ({@link SeatBack#staysAboard}) is left in the world: the vehicle sets them down as it goes, right after this.
 */
@Mixin(PersistentEntitySectionManager.class)
abstract class RiderNotUnloadedMixin {
    @Inject(method = "unloadEntity", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$riderStays(EntityAccess entity, CallbackInfo info) {
        if (entity instanceof ServerPlayer player && player.isPassenger() && SeatBack.staysAboard(player.getRootVehicle())) {
            info.cancel();
        }
    }
}
