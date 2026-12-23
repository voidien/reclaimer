package com.voidreclaimer.mixin;

import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HeldEntity;
import com.voidreclaimer.space.hold.Holds;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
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

    /** The server tick the server last moved this body itself ({@link Holds#serverMoved}); never before. */
    @Unique
    private long void_reclaimer$serverMoved = Long.MIN_VALUE;

    @Override
    public long void_reclaimer$serverMoved() {
        return void_reclaimer$serverMoved;
    }

    @Override
    public void void_reclaimer$setServerMoved(long gameTime) {
        void_reclaimer$serverMoved = gameTime;
    }

    /** The server's last let-go of this body ({@link com.voidreclaimer.space.hold.ReleaseGrace}); none yet. */
    @Unique
    @Nullable
    private com.voidreclaimer.space.hold.ReleaseGrace.Mark void_reclaimer$released;

    @Override
    @Nullable
    public com.voidreclaimer.space.hold.ReleaseGrace.Mark void_reclaimer$released() {
        return void_reclaimer$released;
    }

    @Override
    public void void_reclaimer$setReleased(@Nullable com.voidreclaimer.space.hold.ReleaseGrace.Mark mark) {
        void_reclaimer$released = mark;
    }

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

    /** A held body saves its hold with it, as it is now ({@link Holds#beforeSave}). */
    @Inject(method = "saveWithoutId", at = @At("HEAD"))
    private void void_reclaimer$saveHold(net.minecraft.nbt.CompoundTag tag, CallbackInfoReturnable<net.minecraft.nbt.CompoundTag> cir) {
        if (void_reclaimer$hold != null) {
            Holds.beforeSave((Entity) (Object) this);
        }
    }

    /** The saved tag has the hold; the body here, still held, drops it ({@link Holds#afterSave}). */
    @Inject(method = "saveWithoutId", at = @At("RETURN"))
    private void void_reclaimer$savedHold(net.minecraft.nbt.CompoundTag tag, CallbackInfoReturnable<net.minecraft.nbt.CompoundTag> cir) {
        if (void_reclaimer$hold != null) {
            Holds.afterSave((Entity) (Object) this);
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

    /** A held body's eyes are along its frame's up (plan step 2.5), and a pilot's along their ship's, so the crosshair, reach and use go from where it looks. */
    @Inject(method = {"getEyePosition()Lnet/minecraft/world/phys/Vec3;", "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"}, at = @At("RETURN"),
            cancellable = true)
    private void void_reclaimer$eyesOfHeld(CallbackInfoReturnable<Vec3> cir) {
        if (void_reclaimer$hold != null) {
            cir.setReturnValue(cir.getReturnValue().add(Holds.eyeShift((Entity) (Object) this)));
        } else if (((Entity) (Object) this).getVehicle() instanceof com.voidreclaimer.ship.HelmSeat) {
            // A pilot's stand over the chair along the ship's up, however the ship is turned (helm-eye-roll).
            cir.setReturnValue(cir.getReturnValue().add(com.voidreclaimer.ship.HelmSeat.eyeShift((Entity) (Object) this)));
        }
    }

    /** A held body's box stands along its frame's up ({@link Holds#worldBox}): what others push, pick and touch. */
    @Inject(method = "makeBoundingBox", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$boxOfHeld(CallbackInfoReturnable<AABB> cir) {
        if (void_reclaimer$hold != null) {
            AABB box = Holds.worldBox((Entity) (Object) this);
            if (box != null) {
                cir.setReturnValue(box);
            }
        }
    }

    /** A held body suffocates in its ship's blocks at its eyes in the frame, not in the world's at its world-upright eyes. */
    @Inject(method = "isInWall", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$wallOfHeld(CallbackInfoReturnable<Boolean> cir) {
        if (void_reclaimer$hold != null && !((Entity) (Object) this).noPhysics) {
            Boolean in = Holds.inWall((Entity) (Object) this);
            if (in != null) {
                cir.setReturnValue(in);
            }
        }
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
