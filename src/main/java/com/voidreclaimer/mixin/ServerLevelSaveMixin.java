package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.ShipSaveGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProgressListener;
import javax.annotation.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Before a level saves, takes off its list any ship Sable has marked removed and not yet dropped ({@link ShipSaveGuard}): Sable's save,
 * which runs inside this method, would ask such a ship's gone body for its speed and end the server.
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelSaveMixin {
    @Inject(method = "save(Lnet/minecraft/util/ProgressListener;ZZ)V", at = @At("HEAD"))
    private void void_reclaimer$dropMarkedShips(@Nullable ProgressListener progress, boolean flush, boolean skipSave, CallbackInfo ci) {
        ShipSaveGuard.beforeSave((ServerLevel) (Object) this);
    }
}
