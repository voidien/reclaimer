package com.voidreclaimer.ship.jump;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.content.blocks.docking_connector.DockingConnectorBlockEntity;
import dev.simulated_team.simulated.content.blocks.merging_glue.MergingGlueBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import dev.simulated_team.simulated.content.blocks.spring.SpringBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.link_block.SwivelBearingPlateBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A vessel and every hull joined to it by one of Simulated's own blocks: what a swivel bearing turns, and what a rope, a spring or a docking
 * connector holds, and what those hold in turn (Sable's {@code SubLevelHelper.getConnectedChain}), with the ropes between them. A jump moves
 * them as one (the owner's yes on {@code n1221j-q-jump-joined-hulls}, 2026-12-22). Read afresh each time: nothing here is kept. Server
 * thread only.
 *
 * @param hulls the vessel first, then the hulls joined to it
 * @param ropes the ropes with an end on one of them
 * @param tiedAt the block aboard of a joint that ends on something that is none of them: a block of the world, a hull that is not loaded,
 *               or one the glue is still drawing in; null when there is none. A move would stretch it over the whole way, so a jump
 *               refuses ({@link JumpRefusal#TIED})
 */
public record JoinedHulls(List<ServerSubLevel> hulls, List<ServerRopeStrand> ropes, @Nullable BlockPos tiedAt) {
    /** Where a swivel bearing's plate saves its bearing's place: it has no getter for it. */
    private static final String PLATE_PARENT = "ParentPos";

    /** {@code ship} and what is joined to it now. */
    public static JoinedHulls of(ServerLevel level, ServerSubLevel ship) {
        List<ServerSubLevel> hulls = new ArrayList<>();
        hulls.add(ship);
        for (SubLevel other : SubLevelHelper.getConnectedChain(ship)) {
            if (other != ship && !other.isRemoved() && other instanceof ServerSubLevel hull) {
                hulls.add(hull);
            }
        }
        Set<UUID> ids = hulls.stream().map(ServerSubLevel::getUniqueId).collect(Collectors.toSet());
        List<ServerRopeStrand> ropes = new ArrayList<>();
        BlockPos tiedAt = null;
        for (ServerRopeStrand rope : ServerLevelRopeManager.getOrCreate(level).getAllStrands()) {
            int ends = 0;
            int ours = 0;
            BlockPos aboard = null;
            for (RopeAttachment end : rope.getAttachments()) {
                ends++;
                if (end.subLevelID() != null && ids.contains(end.subLevelID())) {
                    ours++;
                    aboard = end.blockAttachment();
                }
            }
            if (ours > 0) {
                ropes.add(rope);
                if (ours < ends) {
                    tiedAt = aboard;
                }
            }
        }
        for (ServerSubLevel hull : hulls) {
            for (BlockEntitySubLevelActor actor : hull.getPlot().getBlockEntityActors()) {
                if (tiedAt == null && actor instanceof BlockEntity joint && endsElsewhere(level, actor, ids)) {
                    tiedAt = joint.getBlockPos();
                }
            }
        }
        return new JoinedHulls(List.copyOf(hulls), List.copyOf(ropes), tiedAt);
    }

    /** Whether a joint of one of the hulls ends on something a move can't take along ({@link #tiedAt}). */
    public boolean tied() {
        return tiedAt != null;
    }

    /** Whether {@code actor} is one of Simulated's joints whose far end is on none of the hulls {@code ids}. A rope with both ends loaded is asked of the rope itself. */
    private static boolean endsElsewhere(ServerLevel level, BlockEntitySubLevelActor actor, Set<UUID> ids) {
        return switch (actor) {
            case SwivelBearingBlockEntity bearing -> bearing.getSubLevelID() != null && !ids.contains(bearing.getSubLevelID());
            case SwivelBearingPlateBlockEntity plate -> {
                BlockPos bearing = bearingOf(level, plate);
                yield bearing != null && !aboard(level, bearing, ids);
            }
            case SpringBlockEntity spring -> {
                SpringBlockEntity other = spring.getPairedSpring();
                yield other == null || !aboard(level, other.getBlockPos(), ids);
            }
            case DockingConnectorBlockEntity connector -> connector.hasOtherConnector() && !aboard(level, connector.otherConnectorPosition, ids);
            case MergingGlueBlockEntity glue -> {
                MergingGlueBlockEntity other = glue.getPartnerGlue();
                yield other != null && !aboard(level, other.getBlockPos(), ids);
            }
            case RopeStrandHolderBlockEntity holder -> holder.getBehavior().isAttached() && holder.getBehavior().getAttachedStrand() == null;
            default -> false;
        };
    }

    @Nullable
    private static BlockPos bearingOf(ServerLevel level, BlockEntity plate) {
        CompoundTag saved = plate.saveCustomOnly(level.registryAccess());
        return NbtUtils.readBlockPos(saved, PLATE_PARENT).orElse(null);
    }

    private static boolean aboard(ServerLevel level, BlockPos pos, Set<UUID> ids) {
        ServerSubLevel hull = Ships.shipAt(level, pos);
        return hull != null && ids.contains(hull.getUniqueId());
    }

    /** The box round every hull and every rope between them: the room a landing needs. */
    public AABB box() {
        AABB box = null;
        for (ServerSubLevel hull : hulls) {
            box = box == null ? box(hull) : box.minmax(box(hull));
        }
        for (ServerRopeStrand rope : ropes) {
            for (Vector3d point : rope.getPoints()) {
                double r = rope.getCollisionRadius();
                box = box.minmax(new AABB(point.x - r, point.y - r, point.z - r, point.x + r, point.y + r, point.z + r));
            }
        }
        return box;
    }

    /** {@code hull}'s own box in the world. */
    static AABB box(ServerSubLevel hull) {
        BoundingBox3dc box = hull.boundingBox();
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    /** {@code hull}'s middle in the world: its pose's place. */
    static Vec3 middle(ServerSubLevel hull) {
        Vector3dc at = hull.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    /**
     * Moves every hull by {@code by} in one go, each turned and moving as it was, so no joint sees a step between them, and the ropes with
     * them. A hull's teleport keeps its speed; a rope is no hull and has no move of its own, so it is taken out of the physics, moved
     * point by point and put back, as Simulated does when one loads: it starts again at rest and its ends draw it up to speed.
     */
    public void move(ServerLevel level, Vec3 by) {
        SubLevelPhysicsSystem physics = SubLevelContainer.getContainer(level).physicsSystem();
        List<ServerRopeStrand> live = new ArrayList<>();
        for (ServerRopeStrand rope : ropes) {
            if (rope.isActive()) {
                rope.updatePose();
                physics.removeObject(rope);
                live.add(rope);
            }
            for (Vector3d point : rope.getPoints()) {
                point.add(by.x, by.y, by.z);
            }
        }
        for (ServerSubLevel hull : hulls) {
            Vector3d to = new Vector3d(hull.logicalPose().position()).add(by.x, by.y, by.z);
            RigidBodyHandle.of(hull).teleport(to, new Quaterniond(hull.logicalPose().orientation()));
        }
        live.forEach(physics::addObject);
    }
}
