package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.PropulsionThrusters;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.propulsionteam.propulsionsimulated.content.thruster.thruster.ThrusterBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The dead-man timeout for a Create Propulsion multiblock ({@link PropulsionDeadManMixin}): {@code ThrusterBlockEntity}, which the ion
 * and vector thrusters extend, pushes a multiblock from its own physics tick, reaching the parent's only for a single block.
 */
@Mixin(value = ThrusterBlockEntity.class, remap = false)
abstract class PropulsionMultiblockDeadManMixin {
    @Inject(method = "sable$physicsTick(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;D)V",
            at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$deadManPush(ServerSubLevel subLevel, RigidBodyHandle handle, double dt, CallbackInfo ci) {
        if (PropulsionThrusters.lapsed((AbstractThrusterBlockEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
