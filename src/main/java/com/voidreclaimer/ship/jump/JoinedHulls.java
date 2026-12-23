package com.voidreclaimer.ship.jump;

import com.simibubi.create.content.contraptions.chassis.StickerBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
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
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A vessel and every hull joined to it: what a swivel bearing turns, and what a rope, a spring or a docking connector holds, and what those
 * hold in turn (Sable's {@code SubLevelHelper.getConnectedChain}), with the ropes between them, and what one of Create's stickers holds,
 * which Sable's chain leaves out ({@link #stuck}). A jump moves them as one (the owner's yes on {@code n1221j-q-jump-joined-hulls},
 * 2026-12-22). A launched plunger is not one: it lets go by itself once its two ends are out of its reach. Read afresh each time: nothing
 * here is kept. Server thread only.
 *
 * @param hulls the vessel first, then the hulls joined to it
 * @param ropes the ropes with an end on one of them
 * @param ties  the joints that end on something that is none of them: a block of the world, a hull that is not loaded, or one the glue is
 *              still drawing in. A move would stretch one over the whole way, so a jump refuses ({@link JumpRefusal#TIED}) unless its
 *              pilot chose to break it ({@link #breakTies})
 */
public record JoinedHulls(List<ServerSubLevel> hulls, List<ServerRopeStrand> ropes, List<Tie> ties) {
    /**
     * A joint a jump can't take along.
     *
     * @param aboard  its block aboard one of the hulls
     * @param breaks  the block that lets go of it: broken as if by hand, its item dropped, but a rope's and a docking connector's, which
     *                stay where they are and only let go. Null when it can't be broken from here: its other end is on a hull that is not
     *                loaded, which would come back still holding on
     */
    public record Tie(BlockPos aboard, @Nullable BlockPos breaks) {}

    /** Where a swivel bearing's plate saves its bearing's place: it has no getter for it. */
    private static final String PLATE_PARENT = "ParentPos";
    /** Where a sticker that holds a hull, or is on one and holds a block, saves its joint (Sable's), and in it the place of the block it holds. */
    private static final String STICKER_JOINT = "SableConstraint";

    /** {@code ship} and what is joined to it now. */
    public static JoinedHulls of(ServerLevel level, ServerSubLevel ship) {
        List<ServerSubLevel> hulls = new ArrayList<>();
        addChain(ship, hulls);
        List<Tie> ties = new ArrayList<>();
        // Grows as it goes: a hull stuck to one of these brings its own chain, and what is stuck to that.
        for (int i = 0; i < hulls.size(); i++) {
            for (Stuck joint : stuck(level, hulls.get(i))) {
                if (joint.other() != null) {
                    addChain(joint.other(), hulls);
                } else {
                    ties.add(new Tie(joint.aboard(), joint.sticker()));
                }
            }
        }
        Set<UUID> ids = hulls.stream().map(ServerSubLevel::getUniqueId).collect(Collectors.toSet());
        List<ServerRopeStrand> ropes = new ArrayList<>();
        for (ServerRopeStrand rope : ServerLevelRopeManager.getOrCreate(level).getAllStrands()) {
            int ends = 0;
            int ours = 0;
            boolean fixed = true;
            BlockPos aboard = null;
            for (RopeAttachment end : rope.getAttachments()) {
                ends++;
                if (end.subLevelID() != null && ids.contains(end.subLevelID())) {
                    ours++;
                    aboard = end.blockAttachment();
                } else {
                    fixed &= end.subLevelID() == null;
                }
            }
            if (ours > 0) {
                ropes.add(rope);
                if (ours < ends) {
                    ties.add(new Tie(aboard, fixed ? aboard : null));
                }
            }
        }
        for (ServerSubLevel hull : hulls) {
            for (BlockEntitySubLevelActor actor : hull.getPlot().getBlockEntityActors()) {
                if (actor instanceof BlockEntity joint && endsElsewhere(level, actor, ids)) {
                    ties.add(new Tie(joint.getBlockPos(), letsGo(level, actor)));
                }
            }
        }
        return new JoinedHulls(List.copyOf(hulls), List.copyOf(ropes), List.copyOf(ties));
    }

    /** Whether a joint of one of the hulls ends on something a move can't take along ({@link #ties}). */
    public boolean tied() {
        return !ties.isEmpty();
    }

    /** The block aboard of the first joint that ties the hulls, one that can't be broken from here ({@link Tie#breaks}) before the others, or null. */
    @Nullable
    public BlockPos tiedAt() {
        return ties.stream().filter(tie -> tie.breaks() == null).findFirst().or(() -> ties.stream().findFirst()).map(Tie::aboard).orElse(null);
    }

    /** Whether every joint that ties the hulls can be broken from here ({@link Tie#breaks}). */
    public boolean breakable() {
        return ties.stream().allMatch(tie -> tie.breaks() != null);
    }

    /** The blocks aboard of every joint that ties the hulls. */
    public Set<BlockPos> tiedBlocks() {
        return ties.stream().map(Tie::aboard).collect(Collectors.toSet());
    }

    /** Those of the hulls that are stations. */
    public Set<UUID> stations() {
        return hulls.stream().filter(StationAssembly::isStation).map(ServerSubLevel::getUniqueId).collect(Collectors.toSet());
    }

    /**
     * Breaks every joint that ties the hulls and can be broken: a jump its pilot forced. Nothing is lost by it: a rope drops its coupling, a
     * spring, a sticker, glue and a bearing drop as items, and a docking connector only lets go. Read the hulls afresh after it.
     */
    public void breakTies(ServerLevel level) {
        for (Tie tie : ties) {
            if (tie.breaks() == null) {
                continue;
            }
            switch (level.getBlockEntity(tie.breaks())) {
                case RopeStrandHolderBlockEntity holder -> holder.getBehavior().destroy();
                case DockingConnectorBlockEntity connector -> {
                    DockingConnectorBlockEntity other = connector.getOtherConnector();
                    connector.unDock();
                    if (other != null) {
                        other.unDock();
                    }
                }
                case null -> {}
                default -> level.destroyBlock(tie.breaks(), true);
            }
        }
    }

    /** The block that lets go of {@code actor}'s joint, which ends on none of the hulls ({@link Tie#breaks}). */
    @Nullable
    private static BlockPos letsGo(ServerLevel level, BlockEntitySubLevelActor actor) {
        return switch (actor) {
            // Either side takes the other with it and drops the one bearing; from the bearing's, as a player would.
            case SwivelBearingPlateBlockEntity plate -> inWorld(level, bearingOf(level, plate));
            case SpringBlockEntity spring when spring.getPairedSpring() != null && inWorld(level, spring.getPairedSpring().getBlockPos()) != null -> spring.getBlockPos();
            case DockingConnectorBlockEntity connector when connector.getOtherConnector() != null && inWorld(level, connector.otherConnectorPosition) != null ->
                    connector.getBlockPos();
            case MergingGlueBlockEntity glue -> glue.getBlockPos();
            default -> null;
        };
    }

    /** {@code pos} when it is a loaded block of the world, aboard no hull; else null. */
    @Nullable
    private static BlockPos inWorld(ServerLevel level, @Nullable BlockPos pos) {
        return pos != null && level.isLoaded(pos) && !Ships.inPlots(level, pos) ? pos : null;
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

    /** Adds {@code ship} and Sable's chain of it to {@code hulls}, each once. */
    private static void addChain(ServerSubLevel ship, List<ServerSubLevel> hulls) {
        if (!hulls.contains(ship)) {
            hulls.add(ship);
        }
        for (SubLevel other : SubLevelHelper.getConnectedChain(ship)) {
            if (!other.isRemoved() && other instanceof ServerSubLevel hull && !hulls.contains(hull)) {
                hulls.add(hull);
            }
        }
    }

    /** One end of a sticker's joint: the block {@code aboard} the hull asked of, the {@code sticker} itself, and the hull at its other end; null for the world, or a hull that is not loaded. */
    private record Stuck(BlockPos aboard, BlockPos sticker, @Nullable ServerSubLevel other) {}

    /**
     * What Create's stickers join {@code hull} to: by one aboard it, by one aboard a hull beside it, and by one of the world's beside it. A
     * sticker holds what touches its face, so only what is within a block of the hull's box is looked at.
     */
    private static List<Stuck> stuck(ServerLevel level, ServerSubLevel hull) {
        List<Stuck> out = new ArrayList<>();
        AABB near = box(hull).inflate(1.0);
        for (SubLevel sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel other && !other.isRemoved() && (other == hull || near.intersects(box(other)))) {
                addStuck(level, hull, other, Ships.entitiesOf(level, other), out);
            }
        }
        for (int x = SectionPos.posToSectionCoord(near.minX); x <= SectionPos.posToSectionCoord(near.maxX); x++) {
            for (int z = SectionPos.posToSectionCoord(near.minZ); z <= SectionPos.posToSectionCoord(near.maxZ); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    addStuck(level, hull, null, chunk.getBlockEntities().values(), out);
                }
            }
        }
        return out;
    }

    /** Adds the joints with one end on {@code hull} of the stickers among {@code blocks}, which are aboard {@code on}, null for the world's. */
    private static void addStuck(ServerLevel level, ServerSubLevel hull, @Nullable ServerSubLevel on, Collection<BlockEntity> blocks, List<Stuck> out) {
        for (BlockEntity block : blocks) {
            BlockPos held = block instanceof StickerBlockEntity sticker && !sticker.isRemoved() ? heldBy(level, sticker) : null;
            if (held == null) {
                continue;
            }
            ServerSubLevel to = Ships.shipAt(level, held);
            if (on == hull && to != hull) {
                out.add(new Stuck(block.getBlockPos(), block.getBlockPos(), to));
            } else if (on != hull && to == hull) {
                out.add(new Stuck(held, block.getBlockPos(), on));
            }
        }
    }

    /** The block {@code sticker} holds by a joint, null while it holds none: one that holds a block of its own hull has none. */
    @Nullable
    private static BlockPos heldBy(ServerLevel level, StickerBlockEntity sticker) {
        CompoundTag joint = sticker.saveCustomOnly(level.registryAccess()).getCompound(STICKER_JOINT);
        return joint.contains("X") ? new BlockPos(joint.getInt("X"), joint.getInt("Y"), joint.getInt("Z")) : null;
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

    /** The mass of every hull together, what a jump of them pays for; infinite while Sable has not weighed one. */
    public double mass() {
        double mass = 0.0;
        for (ServerSubLevel hull : hulls) {
            mass += hull.getMassTracker() == null ? Double.POSITIVE_INFINITY : hull.getMassTracker().getMass();
        }
        return mass;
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
