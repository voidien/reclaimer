package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.RockTowEvent;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Grabs a rock and holds it to the ship the tug is built into (`docs/design/plans.md`, the owner's answers on the tug). A rock of the
 * world touching the tug's face becomes a ship of its own, if it is no bigger than {@code tug.mostBlocks}; a rock that is a ship already
 * (a piece that broke off, or one a tug let go) is taken as it is. Either is held by a fixed joint where it was when grabbed, so the
 * tug's ship carries it, and feels its mass. Letting go leaves the rock a ship, moving as it was.
 */
public class AsteroidTugBlockEntity extends BlockEntity {
    /** The name a rock a tug grabbed goes by, as a ship. */
    public static final String ROCK_NAME = "void_reclaimer:towed_rock";
    /** Ticks between looks: for a rock to grab while powered, or to hold again after a load. */
    static final int LOOK_TICKS = 5;

    /** What the tug last did or found, for the peripheral and the message on use. */
    public enum Status { IDLE, NOT_ON_SHIP, NO_ROCK, TOO_BIG, REFUSED, HOLDING, RELEASED, ANCHORED, EMPTY, LOST, FAILED }

    /** The rock held, as a ship, or null. */
    @Nullable
    private UUID rock;
    private int heldBlocks;
    private boolean heldByPower;
    private Status status = Status.IDLE;
    /** The joint that holds it while both are loaded; made again from where they are after a load. Not saved. */
    @Nullable
    private PhysicsConstraintHandle joint;

    public AsteroidTugBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ASTEROID_TUG.get(), pos, state);
    }

    public boolean isHolding() {
        return rock != null;
    }

    /** The held rock's ship id, or null. */
    @Nullable
    public UUID rock() {
        return rock;
    }

    /** How many blocks the held rock had when grabbed; 0 when none is held. */
    public int heldBlocks() {
        return heldBlocks;
    }

    /** Whether the joint holds the rock now: false while either is not loaded. */
    public boolean jointHolds() {
        return joint != null && joint.isValid();
    }

    public Status status() {
        return status;
    }

    /** The cell in front of the tug's face, in the tug's own (plot) coordinates. */
    public BlockPos front() {
        return worldPosition.relative(getBlockState().getValue(AsteroidTugBlock.FACING));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AsteroidTugBlockEntity tug) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % LOOK_TICKS != 0) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos);
        if (tug.isHolding()) {
            if (!powered && tug.heldByPower) {
                tug.release();
            } else if (!tug.jointHolds()) {
                tug.holdAgain(server);
            }
        } else if (powered && tug.grab() == Status.HOLDING) {
            tug.heldByPower = true;
            tug.setChanged();
        }
    }

    /** Grabs the rock touching the tug's face, if there is one and it is small enough. */
    public Status grab() {
        if (!(level instanceof ServerLevel server)) {
            return set(Status.FAILED);
        }
        if (isHolding()) {
            return set(Status.HOLDING);
        }
        ServerSubLevel tug = Ships.shipAt(server, worldPosition);
        if (tug == null) {
            return set(Status.NOT_ON_SHIP);
        }
        Vec3 point = tug.logicalPose().transformPosition(Vec3.atCenterOf(front()));
        int most = Config.TUG_MOST_BLOCKS.get();
        ServerSubLevel held = loose(server, tug, point);
        int blocks;
        if (held != null) {
            blocks = StationAssembly.blocksOf(server, held).size();
            if (blocks > most) {
                return set(Status.TOO_BIG);
            }
            BlockPos touched = BlockPos.containing(held.logicalPose().transformPositionInverse(point));
            if (NeoForge.EVENT_BUS.post(new RockTowEvent.Grab(server, worldPosition, tug.getUniqueId(), held.getUniqueId(), touched, blocks)).isCanceled()) {
                return set(Status.REFUSED);
            }
        } else {
            BlockPos touched = BlockPos.containing(point);
            if (Ships.shipAt(server, touched) != null) {
                return set(Status.NO_ROCK);
            }
            RockFill fill = RockFill.of(touched, pos -> server.getBlockState(pos).is(ModBlocks.ASTEROID_BLOCKS), most);
            if (fill.blocks().isEmpty()) {
                return set(Status.NO_ROCK);
            }
            if (!fill.whole()) {
                return set(Status.TOO_BIG);
            }
            if (NeoForge.EVENT_BUS.post(new RockTowEvent.Grab(server, worldPosition, tug.getUniqueId(), null, touched, fill.blocks().size())).isCanceled()) {
                return set(Status.REFUSED);
            }
            held = assemble(server, fill);
            if (held == null) {
                return set(Status.FAILED);
            }
            blocks = fill.blocks().size();
        }
        rock = held.getUniqueId();
        heldBlocks = blocks;
        heldByPower = false;
        TowedRocks.hold(rock, worldPosition);
        hold(server, tug, held);
        setChanged();
        return set(Status.HOLDING);
    }

    /** Lets the held rock go: it stays a ship, moving as it was. */
    public Status release() {
        if (!isHolding()) {
            return set(Status.EMPTY);
        }
        letGo(false);
        return set(Status.RELEASED);
    }

    /** A rock that is a ship of its own, touching the tug's face at {@code point}: one that broke off, or one a tug let go. */
    @Nullable
    private static ServerSubLevel loose(ServerLevel server, ServerSubLevel tug, Vec3 point) {
        for (ServerSubLevel ship : SubLevelContainer.getContainer(server).getAllSubLevels()) {
            if (ship == tug || ship.isRemoved() || !(ROCK_NAME.equals(ship.getName()) || Fracture.PIECE_NAME.equals(ship.getName()))) {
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

    @Nullable
    private static ServerSubLevel assemble(ServerLevel server, RockFill fill) {
        BlockPos min = fill.blocks().get(0);
        BlockPos max = min;
        for (BlockPos pos : fill.blocks()) {
            min = new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
            max = new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
        }
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(server, fill.blocks().get(0), fill.blocks(), new BoundingBox3i(min, max));
        if (ship != null) {
            ship.setName(ROCK_NAME);
        }
        return ship;
    }

    /** Joins the rock to the tug's ship as the two lie now: at the middle of the tug's front cell, turned as they are. */
    private void hold(ServerLevel server, ServerSubLevel tug, ServerSubLevel held) {
        dropJoint();
        Vec3 anchor = Vec3.atCenterOf(front());
        Vec3 onRock = held.logicalPose().transformPositionInverse(tug.logicalPose().transformPosition(anchor));
        Quaterniond turn = new Quaterniond(tug.logicalPose().orientation()).conjugate().mul(new Quaterniond(held.logicalPose().orientation()));
        joint = SubLevelPhysicsSystem.require(server).getPipeline().addConstraint(tug, held,
                new FixedConstraintConfiguration(new Vector3d(anchor.x, anchor.y, anchor.z), new Vector3d(onRock.x, onRock.y, onRock.z), turn));
        if (joint != null) {
            // The rock sits against the tug's face: held, the two must not push each other apart.
            joint.setContactsEnabled(false);
        }
    }

    /**
     * After a load, or once the rock's chunk is back: holds it again where it is, if it still touches the tug's face. If it is gone, or
     * drifted off while one of them was not loaded, the tug has lost it.
     */
    private void holdAgain(ServerLevel server) {
        ServerSubLevel tug = Ships.shipAt(server, worldPosition);
        if (tug == null || rock == null) {
            return;
        }
        if (!(SubLevelContainer.getContainer(server).getSubLevel(rock) instanceof ServerSubLevel held) || held.isRemoved()) {
            // Not loaded yet, or gone; a rock that is gone for good is let go by hand.
            return;
        }
        Vec3 point = tug.logicalPose().transformPosition(Vec3.atCenterOf(front()));
        if (loose(server, tug, point) != held) {
            letGo(true);
            set(Status.LOST);
            return;
        }
        hold(server, tug, held);
    }

    /** A Docking Clamp took the held rock into its station ({@link TowedRocks}): it is anchored at a base, and the tug lets it go. */
    void anchored() {
        letGo(false);
        set(Status.ANCHORED);
    }

    /** Drops the joint and forgets the rock, and tells the game bus. */
    private void letGo(boolean lost) {
        UUID was = rock;
        dropJoint();
        rock = null;
        heldBlocks = 0;
        heldByPower = false;
        setChanged();
        if (was != null) {
            TowedRocks.letGo(was, worldPosition);
            if (level instanceof ServerLevel server) {
                ServerSubLevel tug = Ships.shipAt(server, worldPosition);
                NeoForge.EVENT_BUS.post(new RockTowEvent.LetGo(server, worldPosition, tug == null ? RockTowEvent.NO_SHIP : tug.getUniqueId(), was, lost));
            }
        }
    }

    private void dropJoint() {
        if (joint != null && joint.isValid()) {
            joint.remove();
        }
        joint = null;
    }

    /** Loaded holding a rock: it is towed again (no mining it) at once, before the joint is made again. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (rock != null && level instanceof ServerLevel) {
            TowedRocks.hold(rock, worldPosition);
        }
    }

    /** The tug is going, unloaded or broken: its joint goes with it, and is made again when it loads. */
    @Override
    public void setRemoved() {
        dropJoint();
        if (rock != null && level instanceof ServerLevel) {
            TowedRocks.letGo(rock, worldPosition);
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
        rock = tag.hasUUID("rock_ship") ? tag.getUUID("rock_ship") : null;
        heldBlocks = tag.getInt("held_blocks");
        heldByPower = tag.getBoolean("held_by_power");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (rock != null) {
            tag.putUUID("rock_ship", rock);
        }
        tag.putInt("held_blocks", heldBlocks);
        tag.putBoolean("held_by_power", heldByPower);
    }
}
