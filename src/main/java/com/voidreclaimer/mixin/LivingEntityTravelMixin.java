package com.voidreclaimer.mixin;

import com.voidreclaimer.flight.ThrusterFlight;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla travel applies air drag every tick, which would stop zero-G drift. For the local player under thruster
 * flight, travel is replaced by {@link ThrusterFlight#travel}, and for one drifting off a deck with its thrusters off by
 * {@code space.hold.Drift#travel}. A body adrift anywhere else (thrusters off in zero-G) gets no push from the walk keys ({@code Drift#ownPush}). Covers {@code Player.travel}, which ends in this method. A body held in a ship's frame travels there
 * ({@code space.hold.Holds}).
 */
@Mixin(LivingEntity.class)
abstract class LivingEntityTravelMixin {
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$thrusterTravel(Vec3 travelVector, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        // `debug still` holds the local player where it is: no travel of any kind.
        if (self instanceof Player still && com.voidreclaimer.debug.DebugStill.holds(still)) {
            still.setDeltaMovement(Vec3.ZERO);
            ci.cancel();
            return;
        }
        // A body held in a ship's frame is moved there, on the side that moves it (vanilla's own gate inside travel). A player's server
        // counts as that side too, but its client moves it and the server takes the move (Holds.acceptMove): it neither walks it nor lets
        // vanilla move it.
        if (com.voidreclaimer.space.hold.Holds.isHeld(self)) {
            if (self instanceof Player && !self.level().isClientSide()) {
                ci.cancel();
                return;
            }
            if (self.isControlledByLocalInstance()) {
                // Timed for `debug tickcost` on the server's thread (held mobs and shells) and for `/vrclient framecost` on the client's
                // (the held local player); each probe times only its own thread, and with no measurement running each reads one field.
                long started = com.voidreclaimer.debug.TickCost.start();
                long framed = com.voidreclaimer.debug.FrameCost.start();
                com.voidreclaimer.space.hold.Holds.travel(self);
                com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.HELD_TRAVEL_ON_CLIENT, framed);
                com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.HELD_TRAVEL, started);
                ci.cancel();
                return;
            }
        }
        // A big body adrift turns after its view at its own rate, as in flight (BodyTurning.turn, which ThrusterFlight.travel runs there):
        // one let go by the frame it was parked in starts from where it stood (BodyTurning.resume) rather than snapping to its view, so its
        // boxes and its first-person cockpit don't jump (known issue L46, camcheck board-leave).
        if ((Object) this instanceof Player adrift && adrift.isLocalPlayer() && ThrusterFlight.adrift(adrift)) {
            Vec3 push = com.voidreclaimer.body.BodyTurning.turn(adrift);
            if (push.lengthSqr() > 0.0) {
                adrift.move(net.minecraft.world.entity.MoverType.SELF, push);
            }
        }
        // A player let go off a deck with its thrusters off drifts on, with no drag and no push of its own (space.hold.Drift).
        if ((Object) this instanceof Player drifting && drifting.isLocalPlayer() && com.voidreclaimer.space.hold.Drift.travel(drifting)) {
            ci.cancel();
            return;
        }
        if ((Object) this instanceof Player player && player.isLocalPlayer() && ThrusterFlight.isActive(player)) {
            ThrusterFlight.travel(player);
            ci.cancel();
        }
    }

    /** A body adrift with nothing underfoot has no push of its own: vanilla's air control is not a thruster ({@code space.hold.Drift#ownPush}). */
    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 void_reclaimer$noPushAdrift(Vec3 travelVector) {
        return (Object) this instanceof Player player ? com.voidreclaimer.space.hold.Drift.ownPush(player, travelVector) : travelVector;
    }

    /**
     * Vanilla zeroes any axis of a speed under 0.003 a tick, before travel. A heavy body gains less than that in a tick, so under thrusters
     * it could never start from rest, and a body of 60 blocks could not start on the weaker axis of a slant.
     */
    @ModifyConstant(method = "aiStep", constant = @Constant(doubleValue = 0.003))
    private double void_reclaimer$keepASlowStart(double slowest) {
        return (Object) this instanceof Player player && (ThrusterFlight.isActive(player) || com.voidreclaimer.space.hold.Drift.isDrifting(player))
                ? 0.0 : slowest;
    }
}
