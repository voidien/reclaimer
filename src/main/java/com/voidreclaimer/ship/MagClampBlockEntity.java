package com.voidreclaimer.ship;

import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.registry.ModBlockEntities;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Mag Clamp, built into a ship or station (`docs/design/ships-and-stations.md`, "Mag Clamp"): turned on, by redstone or a computer,
 * it locks to another ship whose solid block touches its face, by a fixed joint as the two lie, so they move as one; turned off, it lets
 * go, and the other ship drifts on as it was. It holds until let go or until the clamp breaks. Locking to the world's blocks, the pull
 * from a distance and the Helm key are later steps.
 */
public class MagClampBlockEntity extends BlockEntity {
    /** Ticks between looks: for something to lock to while on, or to hold again after a load. */
    static final int LOOK_TICKS = 5;

    /** What the clamp last did or found, for the peripheral and the message on use. */
    public enum Status { IDLE, NOT_ON_SHIP, NOTHING_THERE, LOCKED, RELEASED, LOST, FAILED }

    /** The ship held, or null. */
    @Nullable
    private UUID held;
    /** Where the joint held it, in the held ship's plot ({@link RockJoints#anchorOn}): to know after a load that it still lies there. */
    @Nullable
    private Vec3 anchor;
    /** The level the held ship is in: a clamp carried to another level lets it go as lost. */
    @Nullable
    private ResourceKey<Level> heldLevel;
    /** Turned on by a computer; redstone turns it on as well. */
    private boolean computerOn;
    private Status status = Status.IDLE;
    /** The joint that holds it while both are loaded; made again from where they are after a load. Not saved. */
    @Nullable
    private PhysicsConstraintHandle joint;

    public MagClampBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAG_CLAMP.get(), pos, state);
    }

    /** Whether it holds a ship (held fast now or not: see {@link #jointHolds}). */
    public boolean isLocked() {
        return held != null;
    }

    /** The held ship's id, or null. */
    @Nullable
    public UUID held() {
        return held;
    }

    /** Whether the joint holds the ship now: false while either is not loaded. */
    public boolean jointHolds() {
        return RockJoints.holds(joint);
    }

    public Status status() {
        return status;
    }

    /** Whether it is on: by a computer, or by redstone. */
    public boolean isOn() {
        return computerOn || (level != null && level.hasNeighborSignal(worldPosition));
    }

    /** Whether a computer turned it on. */
    public boolean computerOn() {
        return computerOn;
    }

    /** A computer turns it on or off; it locks or lets go at its next look. */
    public void setComputerOn(boolean on) {
        if (computerOn != on) {
            computerOn = on;
            setChanged();
        }
    }

    /** The cell in front of the clamp's face, in the clamp's own (plot) coordinates. */
    public BlockPos front() {
        return worldPosition.relative(facing());
    }

    private Direction facing() {
        return getBlockState().getValue(MagClampBlock.FACING);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MagClampBlockEntity clamp) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % LOOK_TICKS != 0) {
            return;
        }
        boolean on = clamp.isOn();
        if (clamp.isLocked()) {
            if (clamp.elsewhere() || MagClamps.gone(clamp.held)) {
                // Carried to another level without it, or its ship was removed for good: it will never be there again.
                clamp.letGo();
                clamp.set(Status.LOST);
            } else if (!on) {
                clamp.release();
            } else if (!clamp.jointHolds()) {
                clamp.lockAgain(server);
            }
        } else if (on) {
            Status was = clamp.status;
            if (clamp.lock() == Status.NOTHING_THERE && was == Status.LOST) {
                // A loss stays to be read, by a computer or a click, until the clamp finds something or is turned off.
                clamp.set(Status.LOST);
            }
        } else if (clamp.status == Status.NOT_ON_SHIP || clamp.status == Status.NOTHING_THERE || clamp.status == Status.FAILED) {
            clamp.set(Status.IDLE);
        }
    }

    /** Locks to the other ship whose solid block touches the clamp's face, if there is one. */
    public Status lock() {
        if (!(level instanceof ServerLevel server)) {
            return set(Status.FAILED);
        }
        if (isLocked()) {
            return set(Status.LOCKED);
        }
        ServerSubLevel own = Ships.shipAt(server, worldPosition);
        if (own == null) {
            return set(Status.NOT_ON_SHIP);
        }
        ServerSubLevel other = touching(server, own);
        if (other == null) {
            return set(Status.NOTHING_THERE);
        }
        PhysicsConstraintHandle made = RockJoints.join(server, own, front(), other);
        if (made == null) {
            return set(Status.FAILED);
        }
        dropJoint();
        joint = made;
        held = other.getUniqueId();
        anchor = RockJoints.anchorOn(own, front(), other);
        heldLevel = server.dimension();
        MagClamps.hold(held, worldPosition);
        setChanged();
        return set(Status.LOCKED);
    }

    /** Lets the held ship go: it drifts on as it was. */
    public Status release() {
        if (!isLocked()) {
            return set(Status.IDLE);
        }
        letGo();
        return set(Status.RELEASED);
    }

    /**
     * The other ship with a solid block just past the clamp's face, or at the middle of its front cell; null if none. Its own cell in
     * front must be clear: a clamp facing a block of its own ship touches nothing else.
     */
    @Nullable
    private ServerSubLevel touching(ServerLevel server, ServerSubLevel own) {
        BlockPos front = front();
        if (!server.getBlockState(front).getCollisionShape(server, front).isEmpty()) {
            return null;
        }
        Vec3 face = Vec3.atCenterOf(worldPosition).add(Vec3.atLowerCornerOf(facing().getNormal()).scale(0.6));
        for (Vec3 local : new Vec3[] {face, Vec3.atCenterOf(front)}) {
            Vec3 point = own.logicalPose().transformPosition(local);
            for (ServerSubLevel ship : SubLevelContainer.getContainer(server).getAllSubLevels()) {
                if (ship == own || ship.isRemoved()) {
                    continue;
                }
                BlockPos cell = BlockPos.containing(ship.logicalPose().transformPositionInverse(point));
                // From far away a ship's coordinates run on past its plot, and a block found there is another ship's.
                if (Ships.shipAt(server, cell) == ship && !server.getBlockState(cell).getCollisionShape(server, cell).isEmpty()) {
                    return ship;
                }
            }
        }
        return null;
    }

    /**
     * After a load, or once the held ship's chunk is back: holds it again where it is, if it still lies where it was held. If it drifted
     * off while one of them was not loaded, the clamp has lost it.
     */
    private void lockAgain(ServerLevel server) {
        ServerSubLevel own = Ships.shipAt(server, worldPosition);
        if (own == null || held == null) {
            return;
        }
        if (!(SubLevelContainer.getContainer(server).getSubLevel(held) instanceof ServerSubLevel other) || other.isRemoved()) {
            // Not loaded yet, or gone; a ship gone for good is let go by MagClamps.
            return;
        }
        if (!RockJoints.stillAt(server, own, front(), other, anchor)) {
            letGo();
            set(Status.LOST);
            return;
        }
        dropJoint();
        joint = RockJoints.join(server, own, front(), other);
    }

    /** The clamp is being broken: it lets its ship go. */
    void broken() {
        if (isLocked()) {
            letGo();
            set(Status.RELEASED);
        }
    }

    private void letGo() {
        UUID was = held;
        dropJoint();
        held = null;
        anchor = null;
        heldLevel = null;
        setChanged();
        if (was != null) {
            MagClamps.letGo(was, worldPosition);
        }
    }

    private void dropJoint() {
        RockJoints.drop(joint);
        joint = null;
    }

    /** Whether the held ship is in another level than the clamp: the clamp was carried off without it. */
    private boolean elsewhere() {
        return held != null && heldLevel != null && level != null && !heldLevel.equals(level.dimension());
    }

    /** Loaded holding a ship: said at once, so a ship removed for good before the joint is made again is let go as lost. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (held != null && level instanceof ServerLevel && !elsewhere()) {
            MagClamps.hold(held, worldPosition);
        }
    }

    /** The clamp is going, unloaded or broken: its joint goes with it, and is made again when it loads. */
    @Override
    public void setRemoved() {
        dropJoint();
        if (held != null && level instanceof ServerLevel) {
            MagClamps.letGo(held, worldPosition);
        }
        super.setRemoved();
    }

    private Status set(Status now) {
        status = now;
        return now;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        held = tag.hasUUID("held_ship") ? tag.getUUID("held_ship") : null;
        anchor = held == null ? null : RockJoints.loadAnchor(tag, "anchor");
        heldLevel = held == null ? null : RockJoints.loadLevel(tag, "held_level");
        computerOn = tag.getBoolean("computer_on");
        status = held == null ? Status.IDLE : Status.LOCKED;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (held != null) {
            tag.putUUID("held_ship", held);
            RockJoints.saveAnchor(tag, "anchor", anchor);
            RockJoints.saveLevel(tag, "held_level", heldLevel);
        }
        tag.putBoolean("computer_on", computerOn);
    }
}
