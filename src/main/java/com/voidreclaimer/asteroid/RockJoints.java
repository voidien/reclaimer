package com.voidreclaimer.asteroid;

import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A loose rock held to a ship by a Sable fixed joint, as the two lie: the Asteroid Tug holding the rock it tows, and a Docking Clamp
 * set to keep rocks holding one at its base. The joint is never saved; each holder makes it again after a load.
 */
public final class RockJoints {
    private RockJoints() {}

    /** Whether {@code ship} is a loose rock: one a tug made or let go ({@link AsteroidTugBlockEntity#ROCK_NAME}), or a piece that broke off. */
    public static boolean isRock(ServerSubLevel ship) {
        return AsteroidTugBlockEntity.ROCK_NAME.equals(ship.getName()) || Fracture.PIECE_NAME.equals(ship.getName());
    }

    /** The loose rock with a block of rock at {@code point} (in the world), other than {@code holder}; null if none. */
    @Nullable
    public static ServerSubLevel rockAt(ServerLevel server, ServerSubLevel holder, Vec3 point) {
        for (ServerSubLevel ship : SubLevelContainer.getContainer(server).getAllSubLevels()) {
            if (ship == holder || ship.isRemoved() || !isRock(ship)) {
                continue;
            }
            BlockPos local = BlockPos.containing(ship.logicalPose().transformPositionInverse(point));
            // From far away a ship's coordinates run on past its plot, and a block found there is another ship's.
            if (Ships.shipAt(server, local) == ship && server.getBlockState(local).is(ModBlocks.ASTEROID_BLOCKS)) {
                return ship;
            }
        }
        return null;
    }

    /**
     * Joins {@code rock} to {@code holder} as the two lie now: at the middle of {@code cell} (in the holder's plot), turned as they are,
     * with contacts between them off, since the rock sits against the holder's face. Null if Sable made no joint.
     */
    @Nullable
    public static PhysicsConstraintHandle join(ServerLevel server, ServerSubLevel holder, BlockPos cell, ServerSubLevel rock) {
        changes++;
        Vec3 anchor = Vec3.atCenterOf(cell);
        Vec3 onRock = rock.logicalPose().transformPositionInverse(holder.logicalPose().transformPosition(anchor));
        Quaterniond turn = new Quaterniond(holder.logicalPose().orientation()).conjugate().mul(new Quaterniond(rock.logicalPose().orientation()));
        PhysicsConstraintHandle joint = SubLevelPhysicsSystem.require(server).getPipeline().addConstraint(holder, rock,
                new FixedConstraintConfiguration(new Vector3d(anchor.x, anchor.y, anchor.z), new Vector3d(onRock.x, onRock.y, onRock.z), turn));
        if (joint != null) {
            joint.setContactsEnabled(false);
        }
        return joint;
    }

    /** How far, in blocks, the point a joint held on a rock may be from its holder's cell for the two to be joined again after a load. */
    public static final double STILL = 0.5;

    /** Where the middle of {@code cell} (in the holder's plot) lies on {@code rock}, in the rock's plot: the rock's side of the joint, to save. */
    public static Vec3 anchorOn(ServerSubLevel holder, BlockPos cell, ServerSubLevel rock) {
        return rock.logicalPose().transformPositionInverse(holder.logicalPose().transformPosition(Vec3.atCenterOf(cell)));
    }

    /**
     * Whether {@code rock} still lies where its holder held it, to be joined again after a load: the rock's side of the joint ({@code anchor},
     * saved) within {@link #STILL} of the middle of the holder's {@code cell}. Not whether a block is there: the block the rock touched
     * may have been mined since (the review of 2026-11-13). With no saved anchor (a save from before), the old test: rock at the cell.
     */
    public static boolean stillAt(ServerLevel server, ServerSubLevel holder, BlockPos cell, ServerSubLevel rock, @Nullable Vec3 anchor) {
        Vec3 point = holder.logicalPose().transformPosition(Vec3.atCenterOf(cell));
        if (anchor == null) {
            return rockAt(server, holder, point) == rock;
        }
        return rock.logicalPose().transformPosition(anchor).distanceTo(point) <= STILL;
    }

    /** {@code anchor} saved under {@code key} in {@code tag}. */
    public static void saveAnchor(net.minecraft.nbt.CompoundTag tag, String key, @Nullable Vec3 anchor) {
        if (anchor != null) {
            net.minecraft.nbt.CompoundTag at = new net.minecraft.nbt.CompoundTag();
            at.putDouble("x", anchor.x);
            at.putDouble("y", anchor.y);
            at.putDouble("z", anchor.z);
            tag.put(key, at);
        }
    }

    /** The anchor saved under {@code key}, or null when there is none (a save from before anchors were kept). */
    @Nullable
    public static Vec3 loadAnchor(net.minecraft.nbt.CompoundTag tag, String key) {
        if (!tag.contains(key, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            return null;
        }
        net.minecraft.nbt.CompoundTag at = tag.getCompound(key);
        return new Vec3(at.getDouble("x"), at.getDouble("y"), at.getDouble("z"));
    }

    /** {@code level} saved under {@code key} in {@code tag}, by its id. */
    public static void saveLevel(net.minecraft.nbt.CompoundTag tag, String key, @Nullable net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level) {
        if (level != null) {
            tag.putString(key, level.location().toString());
        }
    }

    /** The level saved under {@code key}, or null when there is none (a save from before levels were kept) or it can't be read. */
    @Nullable
    public static net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> loadLevel(net.minecraft.nbt.CompoundTag tag, String key) {
        net.minecraft.resources.ResourceLocation id = tag.contains(key) ? net.minecraft.resources.ResourceLocation.tryParse(tag.getString(key)) : null;
        return id == null ? null : net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id);
    }

    /** Whether {@code joint} holds now: false once removed, or while either side is not loaded. */
    public static boolean holds(@Nullable PhysicsConstraintHandle joint) {
        return joint != null && joint.isValid();
    }

    /** Removes {@code joint} if it still holds. */
    public static void drop(@Nullable PhysicsConstraintHandle joint) {
        if (holds(joint)) {
            changes++;
            joint.remove();
        }
    }

    /** Joins made or dropped through {@link #join} and {@link #drop}, server thread only. */
    private static int changes;

    /**
     * How many joins have been made or dropped through {@link #join} and {@link #drop} so far: a number that changes whenever a holder
     * takes or lets go of a rock, for a cache of who holds which rock ({@code control.Grids#holderOf}) to see that within the tick.
     * Server thread only.
     */
    public static int changes() {
        return changes;
    }
}
