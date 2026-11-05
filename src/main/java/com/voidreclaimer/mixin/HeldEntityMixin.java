package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HeldEntity;
import com.voidreclaimer.space.hold.Holds;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A held body ({@link Holds}) is moved in its ship's frame. Every {@code move} of one goes there instead, so neither vanilla's collision of
 * its world-upright box nor Sable's, which lives inside {@code move}, runs for it. For a body nobody holds this is one field read.
 */
@Mixin(Entity.class)
abstract class HeldEntityMixin implements HeldEntity {
    @Unique
    @Nullable
    private Hold void_reclaimer$hold;

    @Override
    @Nullable
    public Hold void_reclaimer$hold() {
        return void_reclaimer$hold;
    }

    @Override
    public void void_reclaimer$setHold(@Nullable Hold hold) {
        void_reclaimer$hold = hold;
    }

    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$moveHeld(MoverType type, Vec3 delta, CallbackInfo ci) {
        if (void_reclaimer$hold != null) {
            Holds.move((Entity) (Object) this, type, delta);
            ci.cancel();
        }
    }

    /** A teleport on purpose (a command, chorus fruit) takes a held body out of its frame ({@link Holds#teleported}). */
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"))
    private void void_reclaimer$teleportHeld(double x, double y, double z, CallbackInfo ci) {
        Holds.teleported((Entity) (Object) this);
    }

    @Inject(method = {"teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
            "changeDimension(Lnet/minecraft/world/level/portal/DimensionTransition;)Lnet/minecraft/world/entity/Entity;"}, at = @At("HEAD"))
    private void void_reclaimer$teleportHeldTo(CallbackInfoReturnable<?> cir) {
        Holds.teleported((Entity) (Object) this);
    }

    /** A held body's light is read at its eyes along its frame's up ({@link Holds#eyes}), not at its world-upright eye height. */
    @Inject(method = "getLightProbePosition", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$lightOfHeld(float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        if (void_reclaimer$hold != null) {
            Vec3 eyes = Holds.eyes((Entity) (Object) this);
            if (eyes != null) {
                cir.setReturnValue(eyes);
            }
        }
    }
}
