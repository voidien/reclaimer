package com.voidreclaimer.client.input;

import com.voidreclaimer.client.render.WearGhostRenderer;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Which ghost the Swarm's click would put back (block wear PR 6c, {@code blockwear/SwarmRefill}): the first ghost the client draws that
 * the look meets within reach, before any block of its vessel and before what the look hits in the world. A ghost is an empty place, so
 * the look passes through it: the click is sent as the face of the vessel's block beside it, the one behind it along the look if there is
 * one, which the server takes as a click on a ship's block and fills the place in front of. A ghost with no block of its vessel beside it
 * can't be filled yet and is passed over.
 */
final class GhostAim {
    /** What the walk along the look met first: a block of the vessel, which hides what is behind it. */
    private static final BlockPos STOP = new BlockPos(0, Integer.MIN_VALUE, 0);

    private GhostAim() {}

    /** The ghost aimed at and the face its click is sent as. */
    record Target(BlockPos ghost, BlockHitResult face) {}

    /** The ghost the Swarm in {@code player}'s hand is aimed at now, or null. */
    @Nullable
    static Target target(Minecraft mc, LocalPlayer player) {
        Map<UUID, Set<Long>> ghosts = WearGhostRenderer.places();
        ClientLevel level = mc.level;
        if (ghosts.isEmpty() || level == null) {
            return null;
        }
        Vec3 eyes = player.getEyePosition();
        double reach = player.blockInteractionRange();
        HitResult hit = mc.hitResult;
        // What the look hits in the world (or an entity) hides a ghost behind it; a vessel's own blocks stop the walk below.
        if (hit != null && hit.getType() != HitResult.Type.MISS
                && !(hit instanceof BlockHitResult block && Ships.inPlots(level, block.getBlockPos()))) {
            reach = Math.min(reach, hit.getLocation().distanceTo(eyes));
        }
        Vec3 end = eyes.add(player.getViewVector(1f).scale(reach));
        Target best = null;
        double nearest = Double.MAX_VALUE;
        for (Set<Long> places : ghosts.values()) {
            if (places.isEmpty() || !(Ships.shipAt(level, BlockPos.of(places.iterator().next())) instanceof SubLevel ship)) {
                continue;
            }
            Vec3 from = ship.logicalPose().transformPositionInverse(eyes);
            Vec3 to = ship.logicalPose().transformPositionInverse(end);
            BlockPos inside = BlockPos.containing(from);
            BlockPos ghost = BlockGetter.traverseBlocks(from, to, places, (set, pos) -> {
                if (set.contains(pos.asLong()) && level.getBlockState(pos).isAir()) {
                    return pos.equals(inside) ? null : pos.immutable(); // the place the eyes are in is passed: the body is in the way
                }
                return level.getBlockState(pos).isAir() ? null : STOP;
            }, set -> null);
            if (ghost == null || ghost == STOP) {
                continue;
            }
            double away = new AABB(ghost).clip(from, to).map(from::distanceTo).orElse(0.0);
            BlockHitResult face = away < nearest ? faceFor(level, ship, ghost, from, to) : null;
            if (face != null) {
                best = new Target(ghost, face);
                nearest = away;
            }
        }
        return best;
    }

    /**
     * The face of a block of {@code ship} beside {@code ghost} that a click fills it against: the block behind the ghost along the look
     * first, then any beside it. Null when none is.
     */
    @Nullable
    private static BlockHitResult faceFor(ClientLevel level, SubLevel ship, BlockPos ghost, Vec3 from, Vec3 to) {
        Vec3 middle = Vec3.atCenterOf(ghost);
        Direction behind = new AABB(ghost).clip(to, from).map(out -> Direction.getNearest(out.x - middle.x, out.y - middle.y, out.z - middle.z)).orElse(null);
        if (behind != null && holds(level, ship, ghost.relative(behind))) {
            return against(ghost, behind);
        }
        for (Direction side : Direction.values()) {
            if (side != behind && holds(level, ship, ghost.relative(side))) {
                return against(ghost, side);
            }
        }
        return null;
    }

    private static boolean holds(ClientLevel level, SubLevel ship, BlockPos pos) {
        return !level.getBlockState(pos).isAir() && Ships.shipAt(level, pos) == ship;
    }

    /** A click on the face of the block on {@code side} of {@code ghost} that looks at the ghost. */
    private static BlockHitResult against(BlockPos ghost, Direction side) {
        Vec3 onFace = Vec3.atCenterOf(ghost).add(side.getStepX() * 0.5, side.getStepY() * 0.5, side.getStepZ() * 0.5);
        return new BlockHitResult(onFace, side.getOpposite(), ghost.relative(side), false);
    }
}
