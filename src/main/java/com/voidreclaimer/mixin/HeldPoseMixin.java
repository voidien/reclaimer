package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Holds;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla chooses a player's pose by what fits at its world-upright box ({@code updatePlayerPose}, and the client's crouch check). A held
 * player's fit is judged in its frame instead ({@link Holds#fitsInFrame}): rising to a ceiling of world blocks, swimming fitted on the way
 * up and then nothing did, so it hung there swimming (seen 2026-11-19). On a ship's deck vanilla saw only the air round it, so a held
 * player now also crouches or swims under its ship's own low ceiling, as on the ground.
 */
@Mixin(Player.class)
abstract class HeldPoseMixin {
    @Inject(method = "canPlayerFitWithinBlocksAndEntitiesWhen", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$fitInFrame(Pose pose, CallbackInfoReturnable<Boolean> info) {
        Player self = (Player) (Object) this;
        Boolean fits = Holds.fitsInFrame(self, self.getDimensions(pose));
        if (fits != null) {
            info.setReturnValue(fits);
        }
    }
}
