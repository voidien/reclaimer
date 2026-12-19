package com.voidreclaimer.mixin;

import com.voidreclaimer.client.debug.PoseLag;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The one place this client takes a ship's new pose: Sable's client sub-level sets its logical pose from its snapshot interpolator once
 * a tick. {@code /vrclient poselag} ({@link PoseLag}) hands it an older one; with the lag off (the default) the pose passes as it came.
 */
@Mixin(ClientSubLevel.class)
abstract class ClientSubLevelPoseLagMixin {
    @ModifyArg(method = "tick", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/companion/math/Pose3d;set(Ldev/ryanhcode/sable/companion/math/Pose3dc;)Ldev/ryanhcode/sable/companion/math/Pose3d;"))
    private Pose3dc void_reclaimer$poseLag(Pose3dc newest) {
        return PoseLag.delayed(this, newest);
    }
}
