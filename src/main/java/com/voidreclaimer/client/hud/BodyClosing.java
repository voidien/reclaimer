package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.ship.ClosingMath;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import javax.annotation.Nullable;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The HUD Link Mk II's collision alarm for a body that flies by itself (docs/design/ui.md, "HUD Link Mk II: navigation"); a vessel's is the
 * server's ({@link ClientClosing}). Every {@link #EVERY} ticks it looks from the body's middle along its way, at the world's blocks and at
 * the vessel that frames it, each against its own speed. It warns by whether the body can still brake: a body is hurt from 5 blocks a
 * second, so a look as far ahead as a vessel's would warn on every landing. Client only: it moves and hurts nothing.
 */
public final class BodyClosing {
    /** Ticks between looks. */
    static final int EVERY = 5;
    /** Amber this many seconds before the last moment to brake, and red, with the alarm, this many before it. */
    static final double CAUTION_ROOM = 2.0;
    static final double CRITICAL_ROOM = 0.5;

    /** Something ahead: seconds to it at this speed, and whether it is now or never to brake. */
    record Warning(double seconds, boolean critical) {}

    @Nullable
    private static Warning now;
    private static int ticks;

    static {
        ClientResets.register("body closing warning", () -> now == null ? 0 : 1, () -> {
            now = null;
            ticks = 0;
        });
    }

    private BodyClosing() {}

    /** The warning in force, or null. */
    @Nullable
    static Warning current() {
        return now;
    }

    /** Once a client tick, from {@link ClientClosing}. */
    static void tick(LocalPlayer player) {
        if (!HudGate.drawsAr() || player.isPassenger() || player.isCreative() || player.isSpectator() || !player.isAlive()
                || player.onGround() || Holds.isHeld(player)) {
            now = null;
            return;
        }
        if (ticks++ % EVERY == 0) {
            now = look(player);
        }
    }

    @Nullable
    private static Warning look(LocalPlayer player) {
        double hurts = BodyCrash.hurtsFrom();
        double braking = Handling.of(player).brakeDeceleration() * FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND;
        SubLevel frame = ShipFrame.ship(player);
        Warning world = look(player, player.getDeltaMovement().scale(FlightStats.TICKS_PER_SECOND), null, hurts, braking);
        Warning vessel = frame == null ? null : look(player, DriftLayer.drift(player), frame, hurts, braking);
        return sooner(world, vessel);
    }

    /** What the body meets going {@code way} blocks a second: {@code vessel}'s blocks alone, or the world's alone without one. */
    @Nullable
    private static Warning look(LocalPlayer player, Vec3 way, @Nullable SubLevel vessel, double hurts, double braking) {
        double speed = way.length();
        if (speed <= hurts) {
            return null;
        }
        Vec3 dir = way.scale(1.0 / speed);
        AABB box = player.getBoundingBox();
        double half = halfAlong(box, dir);
        double reach = Math.min(ClosingMath.MOST_REACH, speed * (brakeSeconds(speed, hurts, braking) + CAUTION_ROOM)) + half;
        Vec3 from = box.getCenter();
        ClipContext ahead = new ClipContext(from, from.add(dir.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty());
        ClipContextExtension sable = (ClipContextExtension) (Object) ahead;
        sable.sable$setIgnoreMainLevel(vessel != null);
        sable.sable$setSubLevelIgnoring(other -> other != vessel);
        BlockHitResult met = player.level().clip(ahead);
        if (met.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        Vec3 at = vessel == null ? met.getLocation() : Ships.inWorld(player.level(), met.getBlockPos(), met.getLocation());
        return at == null ? null : warning(speed, Math.max(0.0, at.distanceTo(from) - half), hurts, braking);
    }

    // ---- pure ------------------------------------------------------------------------------------------------

    /** Half the box's length along {@code dir}. */
    static double halfAlong(AABB box, Vec3 dir) {
        return (Math.abs(dir.x) * box.getXsize() + Math.abs(dir.y) * box.getYsize() + Math.abs(dir.z) * box.getZsize()) / 2;
    }

    /** How long braking from {@code speed} to {@code hurts} takes at {@code braking} blocks a second squared; endless for a body that can't. */
    static double brakeSeconds(double speed, double hurts, double braking) {
        return speed <= hurts ? 0.0 : braking > 0.0 ? (speed - hurts) / braking : Double.POSITIVE_INFINITY;
    }

    /**
     * The warning for something {@code gap} blocks off at {@code speed}: none at a speed that harms no body, or while there is more than
     * {@link #CAUTION_ROOM} to go before braking must start; critical within {@link #CRITICAL_ROOM} of that moment, and past it.
     */
    @Nullable
    static Warning warning(double speed, double gap, double hurts, double braking) {
        if (speed <= hurts) {
            return null;
        }
        // The way covered while braking down to a harmless speed.
        double needs = braking > 0.0 ? (speed * speed - hurts * hurts) / (2 * braking) : Double.POSITIVE_INFINITY;
        double room = (gap - needs) / speed;
        return room > CAUTION_ROOM ? null : new Warning(gap / speed, room <= CRITICAL_ROOM);
    }

    /** The one that comes first. */
    @Nullable
    static Warning sooner(@Nullable Warning a, @Nullable Warning b) {
        return a == null ? b : b == null || a.seconds() <= b.seconds() ? a : b;
    }
}
