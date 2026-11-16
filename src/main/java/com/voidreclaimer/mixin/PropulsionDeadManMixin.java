package com.voidreclaimer.mixin;

import com.voidreclaimer.ship.PropulsionThrusters;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The dead-man timeout on Create Propulsion's thrusters (MIT; i100's follow-up, the owner's answer of 2026-11-16,
 * {@link PropulsionThrusters#lapsed}): each keeps the game time its Helm last flew it, a thruster whose Helm has stopped flying it for a
 * few ticks pushes nothing, and when it ticks itself its input goes to 0. Its physics tick is where the push happens, and Sable runs it
 * even while nothing aboard ticks. A multiblock's controller pushes from {@link PropulsionMultiblockDeadManMixin}'s method instead.
 */
@Mixin(value = AbstractThrusterBlockEntity.class, remap = false)
abstract class PropulsionDeadManMixin implements PropulsionThrusters.Stamped {
    @Unique
    private volatile long void_reclaimer$flownAt = PropulsionThrusters.NOT_TAKEN;

    @Override
    public long void_reclaimer$flownAt() {
        return void_reclaimer$flownAt;
    }

    @Override
    public void void_reclaimer$setFlownAt(long gameTime) {
        void_reclaimer$flownAt = gameTime;
    }

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void void_reclaimer$deadManInput(CallbackInfo ci) {
        PropulsionThrusters.deadMan((AbstractThrusterBlockEntity) (Object) this);
    }

    @Inject(method = "sable$physicsTick(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;D)V",
            at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$deadManPush(ServerSubLevel subLevel, RigidBodyHandle handle, double dt, CallbackInfo ci) {
        if (PropulsionThrusters.lapsed((AbstractThrusterBlockEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
