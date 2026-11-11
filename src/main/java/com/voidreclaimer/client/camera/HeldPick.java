package com.voidreclaimer.client.camera;

import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Holds;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The crosshair of a body held in a ship's frame (held bodies, plan step 2.5). On the client, {@code Entity.pick} still casts the crosshair's ray from
 * the world-upright eyes, though {@code getEyePosition} gives the eyes along the frame's up, so the outline and a placed block landed off the
 * crosshair (the server's {@code pick} is right). This picks
 * again, as vanilla's {@code GameRenderer.pick} does, from the eyes along the frame's up: the nearer of the block and the entity along the
 * view, each within its own reach. A block on a ship is hit in the ship's plot, which is what using it needs, and is measured in the world.
 */
public final class HeldPick {
    private HeldPick() {}

    /** What the crosshair of a held local player points at, or null when vanilla's pick stands: not held, riding, or the camera another's. */
    @Nullable
    public static HitResult pick(Minecraft mc, float partial) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.getCameraEntity() != player || player.isPassenger() || Holds.of(player) == null) {
            return null;
        }
        double blockReach = player.blockInteractionRange();
        double entityReach = player.entityInteractionRange();
        double reach = Math.max(blockReach, entityReach);
        Vec3 eyes = player.getEyePosition(partial);
        Vec3 view = player.getViewVector(partial);
        Vec3 end = eyes.add(view.scale(reach));
        // Not player.pick: on the client that ray still starts at the world-upright eyes.
        BlockHitResult block = mc.level.clip(new ClipContext(eyes, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 blockAt = block.getType() == HitResult.Type.MISS ? null : Ships.inWorld(mc.level, block.getBlockPos(), block.getLocation());
        double blockDistance = blockAt == null ? reach * reach : eyes.distanceToSqr(blockAt);
        AABB sweep = new AABB(eyes, end).inflate(1.0);
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(player, eyes, end, sweep, e -> !e.isSpectator() && e.isPickable(), blockDistance);
        if (entity != null && eyes.distanceToSqr(entity.getLocation()) < blockDistance) {
            return within(entity, eyes, entity.getLocation(), entityReach);
        }
        if (blockAt == null) {
            Vec3 far = eyes.add(view.scale(blockReach));
            return BlockHitResult.miss(far, Direction.getNearest(view.x, view.y, view.z), BlockPos.containing(far));
        }
        return within(block, eyes, blockAt, blockReach);
    }

    /** {@code hit}, or a miss where it is when it lies beyond {@code reach}, as vanilla's {@code filterHitResult}. */
    private static HitResult within(HitResult hit, Vec3 eyes, Vec3 at, double reach) {
        if (at.distanceToSqr(eyes) <= reach * reach) {
            return hit;
        }
        Vec3 to = at.subtract(eyes);
        return BlockHitResult.miss(at, Direction.getNearest(to.x, to.y, to.z), BlockPos.containing(at));
    }

    /** The entity under the crosshair after {@link #pick}, as vanilla sets it. */
    @Nullable
    public static Entity entityOf(HitResult hit) {
        return hit instanceof EntityHitResult entity ? entity.getEntity() : null;
    }
}
