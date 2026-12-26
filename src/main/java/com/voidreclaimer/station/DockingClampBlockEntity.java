package com.voidreclaimer.station;

import com.voidreclaimer.api.event.RockKeptEvent;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.asteroid.TowedRocks;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * Holds a visiting ship against the station. A ship whose block sits in the cell in front of the clamp's face is docked
 * when the clamp is powered (or told to): its blocks move into the station's plot, so the two become one Sable body and
 * the station's thrusters carry them both. Releasing (power off, or told to) assembles the recorded blocks back into
 * their own ship, which inherits the station's pose and velocity. The visitor must be level and within
 * {@value #ALIGN_DEGREES} degrees of a quarter turn relative to the station, since blocks only move by quarter turns.
 */
public class DockingClampBlockEntity extends BlockEntity implements DockHolder, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation,
        com.voidreclaimer.machine.MachineGoggles.Readout {
    /** Ticks between looks for a visitor while powered and empty. */
    static final int LOOK_TICKS = 5;
    /** How far from a quarter turn, and from level, a visitor may be. */
    public static final double ALIGN_DEGREES = 10.0;
    /** How long a Helm shows why this clamp last turned a ship away (docking mode, UI 5.3). */
    static final int REFUSAL_TICKS = 40;
    /** Every clamp loaded on a server, so a Helm finds the nearest without walking chunks. Server thread only. */
    private static final Set<DockingClampBlockEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    /** What the clamp last did or found, for the peripheral. */
    public enum Status { IDLE, NOT_ON_SHIP, NO_VISITOR, MISALIGNED, BLOCKED, DOCKED, KEPT, RELEASED, EMPTY, LOST, FAILED }

    /** The vessel it took in as blocks, and the taking and letting go of it, which the Hangar Cradle shares. */
    private final DockedShip docked = new DockedShip(this);
    private final net.neoforged.neoforge.fluids.capability.IFluidHandler pipe = new DockFill.Pipe(this, () -> docked);
    private final DockCharge.Port[] cable = DockCharge.Port.of(this, () -> docked);
    private boolean dockedByPower;
    /**
     * Let go by hand or by a computer while powered (the owner's answer of 2026-12-13, "stays released"): the power does not take that ship
     * again until the power goes off and on, or nothing touches the face any more, so a release is not undone at the next look.
     */
    private boolean heldOff;
    /**
     * Whether a loose rock at the face is kept a ship, held by a joint as it lies, rather than docked as blocks (the owner's answer on the
     * tug: "a clamp chooses whether it locks as blocks or stays a ship"). Only rocks: a vessel docks as blocks either way.
     */
    private boolean keepRocks;
    /** The rock kept a ship, or null, and how many blocks it had. */
    @Nullable
    private UUID keptRock;
    private int keptBlocks;
    /** The joint that holds the kept rock while both are loaded; made again from where they are after a load. Not saved. */
    @Nullable
    private PhysicsConstraintHandle rockJoint;
    /** Where the joint holds the kept rock, in the rock's plot ({@link RockJoints#anchorOn}): to know after a load that it still lies there. */
    @Nullable
    private Vec3 keptAnchor;
    /** The level the kept rock is in: a clamp carried to another level (through the portal) lets it go as lost (the review of 2026-11-13). */
    @Nullable
    private net.minecraft.resources.ResourceKey<Level> keptLevel;
    private Status status = Status.IDLE;
    /** The ship this clamp last turned away, when and why; not saved, as it only lasts {@link #REFUSAL_TICKS}. */
    @Nullable
    private UUID refusedShip;
    private long refusedAt;
    private Status refusedFor = Status.IDLE;
    /** What the goggles said when the client was last told (server), and what it was told (client). */
    private int shown;
    private Goggles seen = Goggles.NONE;
    @Nullable
    private DockFill.Reading fillingSeen;

    /**
     * What the goggles say of a clamp: the vessel it holds, how many blocks and how it lets go; or, holding none, why. The client only hears
     * them from the server, in the block's update tag.
     */
    record Goggles(boolean onStation, int held, String name, boolean byPower, Status status, boolean keepRocks, int kept, boolean heldOff) {
        static final Goggles NONE = new Goggles(false, 0, "", false, Status.IDLE, false, 0, false);

        /** A clamp no release by hand holds off. */
        Goggles(boolean onStation, int held, String name, boolean byPower, Status status, boolean keepRocks, int kept) {
            this(onStation, held, name, byPower, status, keepRocks, kept, false);
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("on_station", onStation);
            tag.putInt("held", held);
            tag.putString("name", name);
            tag.putBoolean("by_power", byPower);
            tag.putString("status", status.name());
            tag.putBoolean("keep_rocks", keepRocks);
            tag.putInt("kept", kept);
            tag.putBoolean("held_off", heldOff);
            return tag;
        }

        static Goggles read(CompoundTag tag) {
            Status status;
            try {
                status = Status.valueOf(tag.getString("status"));
            } catch (IllegalArgumentException unknown) {
                status = Status.IDLE;
            }
            return new Goggles(tag.getBoolean("on_station"), tag.getInt("held"), tag.getString("name"), tag.getBoolean("by_power"), status,
                    tag.getBoolean("keep_rocks"), tag.getInt("kept"), tag.getBoolean("held_off"));
        }

        void lines(List<net.minecraft.network.chat.Component> lines) {
            if (kept > 0) {
                say(lines, net.minecraft.ChatFormatting.AQUA, blocksKey("clamp.keeping_rock", kept), kept);
                say(lines, net.minecraft.ChatFormatting.GRAY, byPower ? "clamp.lets_go_unpowered" : "clamp.lets_go_on_use");
            } else if (held > 0) {
                if (name.isBlank()) {
                    say(lines, net.minecraft.ChatFormatting.AQUA, blocksKey("clamp.holding_unnamed", held), held);
                } else {
                    say(lines, net.minecraft.ChatFormatting.AQUA, blocksKey("clamp.holding", held), name, held);
                }
                say(lines, net.minecraft.ChatFormatting.GRAY, byPower ? "clamp.lets_go_unpowered" : "clamp.lets_go_on_use");
            } else if (!onStation) {
                say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.not_on_station");
            } else if (heldOff) {
                // Let go by hand while powered: an empty powered clamp that takes nothing would look broken without this line.
                say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.held_off");
            } else {
                switch (status) {
                    case NO_VISITOR -> say(lines, net.minecraft.ChatFormatting.GRAY, "clamp.no_visitor");
                    case MISALIGNED -> say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.misaligned");
                    case BLOCKED -> say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.blocked");
                    case FAILED -> say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.failed");
                    case LOST -> say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.lost");
                    default -> say(lines, net.minecraft.ChatFormatting.GRAY, "clamp.empty");
                }
            }
            if (keepRocks && onStation) {
                say(lines, net.minecraft.ChatFormatting.GRAY, "clamp.keeps_rocks");
            }
        }

        /** The goggles' line for a vessel or rock of {@code blocks} blocks: its own, {@code <key>_one}, for one block, so it reads "1 block", not "1 blocks". */
        static String blocksKey(String key, int blocks) {
            return blocks == 1 ? key + "_one" : key;
        }

        private static void say(List<net.minecraft.network.chat.Component> lines, net.minecraft.ChatFormatting style, String key, Object... args) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, style, key, args);
        }
    }

    public DockingClampBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.DOCKING_CLAMP.get(), pos, state);
    }

    /** For a holder of another shape ({@link DockingCollarBlockEntity}). */
    protected DockingClampBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public DockedShip dockedShip() {
        return docked;
    }

    @Override
    public net.neoforged.neoforge.fluids.capability.IFluidHandler fluids() {
        return pipe;
    }

    @Override
    public net.neoforged.neoforge.energy.IEnergyStorage energy(@Nullable Direction side) {
        return DockCharge.Port.at(cable, side);
    }

    @Nullable
    @Override
    public DockFill.Reading filling() {
        return level instanceof ServerLevel server ? docked.fill().reading(server) : fillingSeen;
    }

    @Override
    public boolean fills() {
        return !docked.fill().isStopped();
    }

    @Override
    public void setFills(boolean fills) {
        if (docked.fill().setStopped(!fills)) {
            setChanged();
        }
    }

    @Override
    public boolean unloads() {
        return docked.fill().isOut();
    }

    @Override
    public void setUnloads(boolean unloads) {
        if (docked.fill().setOut(unloads)) {
            setChanged();
        }
    }

    @Override
    public void dockedChanged(boolean holds) {
        dockedByPower = false;
        set(holds ? Status.DOCKED : Status.EMPTY);
    }

    public boolean isDocked() {
        return docked.isDocked();
    }

    public String dockedName() {
        return docked.name();
    }

    /** Whether {@code pos}, in the station's plot, is one of the docked vessel's blocks. */
    public boolean holds(BlockPos pos) {
        return docked.holds(pos);
    }

    /** The docked vessel's blocks, in the station's plot; empty when nothing is docked. */
    public List<BlockPos> dockedBlocks() {
        return docked.blocks();
    }

    /** Whether the clamp lets its ship go when its power goes (it took the ship because it was powered), and not only when used or told to. */
    public boolean letsGoWithPower() {
        return dockedByPower;
    }

    public Status status() {
        return status;
    }

    /** Whether the clamp holds anything: a docked vessel's blocks, or a rock kept a ship. */
    public boolean isHolding() {
        return isDocked() || keptRock != null;
    }

    /** Whether a loose rock at the face is kept a ship (held by a joint, at any angle) rather than docked as blocks. Off at first. */
    public boolean keepsRocks() {
        return keepRocks;
    }

    /** Sets {@link #keepsRocks()}: for the next rock; one kept now stays kept until let go. */
    public void setKeepRocks(boolean keep) {
        if (keepRocks != keep) {
            keepRocks = keep;
            setChanged();
        }
    }

    /** Whether the kept rock is in another level than the clamp: the clamp was carried off without it. */
    private boolean keptElsewhere() {
        return keptRock != null && keptLevel != null && level != null && !keptLevel.equals(level.dimension());
    }

    /** The rock kept a ship, or null. */
    @Nullable
    public UUID keptRock() {
        return keptRock;
    }

    /** How many blocks the kept rock had when the clamp took it; 0 when none is kept. */
    public int keptBlocks() {
        return keptBlocks;
    }

    /** Whether the joint holds the kept rock now: false while either is not loaded. */
    public boolean rockJointHolds() {
        return RockJoints.holds(rockJoint);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        docked.loaded();
        if (level instanceof ServerLevel) {
            LOADED.add(this);
            if (keptRock != null && !keptElsewhere()) {
                TowedRocks.keep(keptRock, worldPosition);
            }
        }
    }

    /** Back in the list if this clamp is put back without loading again: {@link #loaded} drops it once removed. */
    @Override
    public void clearRemoved() {
        super.clearRemoved();
        docked.loaded();
        if (level instanceof ServerLevel) {
            LOADED.add(this);
            if (keptRock != null && !keptElsewhere()) {
                TowedRocks.keep(keptRock, worldPosition);
            }
        }
    }

    /** The clamp is going, unloaded or broken: a kept rock's joint goes with it, and is made again when it loads. */
    @Override
    public void setRemoved() {
        RockJoints.drop(rockJoint);
        rockJoint = null;
        if (keptRock != null && level instanceof ServerLevel) {
            TowedRocks.unkeep(keptRock, worldPosition);
        }
        super.setRemoved();
    }

    /** The clamps loaded in {@code level}, dropping any removed since. */
    public static List<DockingClampBlockEntity> loaded(ServerLevel level) {
        List<DockingClampBlockEntity> found = new ArrayList<>();
        for (Iterator<DockingClampBlockEntity> it = LOADED.iterator(); it.hasNext();) {
            DockingClampBlockEntity clamp = it.next();
            if (clamp.isRemoved()) {
                it.remove();
            } else if (clamp.level == level) {
                found.add(clamp);
            }
        }
        return found;
    }

    /**
     * Why this clamp turned {@code ship} away when it last tried, if that was within {@link #REFUSAL_TICKS} of {@code now}:
     * {@link Status#MISALIGNED} or {@link Status#BLOCKED} (a landing cell taken). {@link Status#IDLE} otherwise.
     */
    public Status refusal(UUID ship, long now) {
        return ship.equals(refusedShip) && now - refusedAt <= REFUSAL_TICKS ? refusedFor : Status.IDLE;
    }

    private Status refuse(ServerSubLevel visitor, Status why) {
        refusedShip = visitor.getUniqueId();
        refusedAt = level == null ? 0L : level.getGameTime();
        refusedFor = why;
        return set(why);
    }

    /** The cell in front of the clamp's face, in the clamp's own (plot) coordinates. */
    public BlockPos front() {
        return worldPosition.relative(facing());
    }

    /** The way its face looks, in its own plot. */
    public Direction facing() {
        return getBlockState().getValue(DockingClampBlock.FACING);
    }

    /** The cells a visitor is taken by when a block of it is in one. */
    protected List<BlockPos> face() {
        return List.of(front());
    }

    /** Whether nothing of its own ship stands before its face. */
    public boolean faceClear() {
        return level != null && face().stream().allMatch(cell -> level.getBlockState(cell).isAir());
    }

    /** Whether a redstone signal reaches it. */
    public boolean powered() {
        return level != null && cells().stream().anyMatch(level::hasNeighborSignal);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DockingClampBlockEntity clamp) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % LOOK_TICKS != 0) {
            return;
        }
        boolean powered = clamp.powered();
        if (clamp.isHolding()) {
            if (clamp.keptRock != null && (clamp.keptElsewhere() || TowedRocks.gone(clamp.keptRock))) {
                // The kept rock's ship was removed for good, by a command or an addon: it will never load again.
                clamp.forgetRock(RockKeptEvent.LetGo.Reason.LOST);
                clamp.set(Status.LOST);
            } else if (clamp.dockedByPower && !clamp.powerHolds()) {
                clamp.release();
            } else if (clamp.keptRock != null && !clamp.rockJointHolds()) {
                clamp.keepAgain(server);
            }
        } else if (!powered) {
            clamp.holdOff(false);
        } else if (clamp.heldOff) {
            if (clamp.visitorAtFace(server) == null) {
                clamp.holdOff(false);
            }
        } else {
            Status took = clamp.dockByPower();
            if (took == Status.DOCKED || took == Status.KEPT) {
                clamp.tookByPower();
            }
        }
        if (level.getGameTime() % 20 == 0) {
            if (clamp.isDocked()) {
                clamp.docked.forgetMinedCells(server);
            }
            int now = com.voidreclaimer.machine.MachineGoggles.shown(clamp::addMachineLines);
            if (now != clamp.shown) {
                clamp.shown = now;
                level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    /** What it holds was taken by power, and goes free once {@link #powerHolds} is over. */
    protected void tookByPower() {
        dockedByPower = true;
        setChanged();
    }

    /** Whether the power that took a ship still holds it. */
    protected boolean powerHolds() {
        return powered();
    }

    /** Whether a release while powered keeps the power from taking the ship again ({@link #heldOff}). */
    public boolean heldOff() {
        return heldOff;
    }

    /**
     * A docking asked for of this clamp by other means than {@link #dock} (a script's {@code approachDock}, which flies the hull to
     * the face and leaves the taking to the power): it ends a hold from a release by hand, so the power takes the ship at its next look.
     */
    public void dockingAsked() {
        holdOff(false);
    }

    protected void holdOff(boolean off) {
        if (heldOff != off) {
            heldOff = off;
            setChanged();
        }
    }

    /** The ship (not the station) with a block in the cell in front of the face, or null. */
    @Nullable
    private ServerSubLevel visitorAtFace(ServerLevel server) {
        ServerSubLevel station = Ships.shipAt(server, worldPosition);
        Touching found = station == null ? null : touching(server, station);
        return found == null ? null : found.ship();
    }

    /**
     * A ship at the face, the block of it that touches there and the cell it touches, where that block is set down; and whether it lies well enough
     * for that, its angles apart.
     */
    protected record Touching(ServerSubLevel ship, BlockPos block, BlockPos cell, boolean fits) {}

    /** What is at the face, or null. */
    @Nullable
    protected Touching touching(ServerLevel server, ServerSubLevel station) {
        for (BlockPos cell : face()) {
            Touching found = touching(server, station, cell);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Nullable
    private static Touching touching(ServerLevel server, ServerSubLevel station, BlockPos front) {
        Vec3 point = station.logicalPose().transformPosition(Vec3.atCenterOf(front));
        for (ServerSubLevel ship : SubLevelContainer.getContainer(server).getAllSubLevels()) {
            if (ship == station || ship.isRemoved()) {
                continue;
            }
            Vec3 local = ship.logicalPose().transformPositionInverse(point);
            BlockPos candidate = BlockPos.containing(local);
            // From far away a ship's coordinates run on past its plot, and a block found there is another ship's.
            if (Ships.shipAt(server, candidate) == ship && !server.getBlockState(candidate).isAir()) {
                return new Touching(ship, candidate, front, true);
            }
        }
        return null;
    }

    /** Whether a release asked of it lets its own ship go from the holder it is docked to. */
    public boolean isHeld() {
        return false;
    }

    /** {@link #dock} as its power does it. */
    protected Status dockByPower() {
        return dock();
    }

    /** Docks the ship whose block sits in front of the clamp, if there is one and it is aligned. Asked for, it ends a {@link #heldOff}. */
    public Status dock() {
        if (!(level instanceof ServerLevel server)) {
            return set(Status.FAILED);
        }
        holdOff(false);
        if (isDocked()) {
            return set(Status.DOCKED);
        }
        if (keptRock != null) {
            return set(Status.KEPT);
        }
        ServerSubLevel station = Ships.shipAt(server, worldPosition);
        if (station == null) {
            return set(Status.NOT_ON_SHIP);
        }
        if (!faceClear()) {
            return set(Status.BLOCKED);
        }
        Touching found = touching(server, station);
        ServerSubLevel visitor = found == null ? null : found.ship();
        if (visitor == null) {
            return set(Status.NO_VISITOR);
        }
        if (keepRocks && RockJoints.isRock(visitor)) {
            return keep(server, station, visitor);
        }
        Quaterniond relative = new Quaterniond(station.logicalPose().orientation()).conjugate().mul(new Quaterniond(visitor.logicalPose().orientation()));
        if (!found.fits() || !StationMath.isLevel(relative, ALIGN_DEGREES) || StationMath.yawResidualDegrees(relative) > ALIGN_DEGREES) {
            return refuse(visitor, Status.MISALIGNED);
        }
        Status took = docked.take(server, station, visitor, found.block(), found.cell(), StationMath.quarterTurns(relative));
        return took == Status.BLOCKED ? refuse(visitor, took) : set(took);
    }

    /**
     * Keeps {@code rock} a ship, held to the station by a joint as it lies, at any angle; every tug holding it lets go, since it is anchored
     * at a base now ({@link TowedRocks#anchored}), and it can be mined.
     */
    private Status keep(ServerLevel server, ServerSubLevel station, ServerSubLevel rock) {
        PhysicsConstraintHandle joint = RockJoints.join(server, station, front(), rock);
        if (joint == null) {
            return set(Status.FAILED);
        }
        rockJoint = joint;
        keptAnchor = RockJoints.anchorOn(station, front(), rock);
        keptLevel = server.dimension();
        keptRock = rock.getUniqueId();
        keptBlocks = StationAssembly.blocksOf(server, rock).size();
        dockedByPower = false;
        setChanged();
        set(Status.KEPT);
        TowedRocks.keep(keptRock, worldPosition);
        TowedRocks.anchored(server, keptRock);
        NeoForge.EVENT_BUS.post(new RockKeptEvent.Kept(server, worldPosition, station.getUniqueId(), keptRock, keptBlocks));
        return Status.KEPT;
    }

    /**
     * After a load, or once the rock's chunk is back: holds the kept rock again where it is, if it still touches the face. One that drifted
     * off while one of them was not loaded is lost.
     */
    private void keepAgain(ServerLevel server) {
        ServerSubLevel station = Ships.shipAt(server, worldPosition);
        if (station == null || keptRock == null) {
            return;
        }
        if (!(SubLevelContainer.getContainer(server).getSubLevel(keptRock) instanceof ServerSubLevel rock) || rock.isRemoved()) {
            // Not loaded yet, or gone; a rock that is gone for good is let go by hand.
            return;
        }
        if (!rockStillHere(station, rock)) {
            forgetRock(RockKeptEvent.LetGo.Reason.LOST);
            set(Status.LOST);
            return;
        }
        rockJoint = RockJoints.join(server, station, front(), rock);
    }

    /**
     * Whether the kept {@code rock} still lies where this clamp held it, on {@code station}, to be joined again: by where the joint held it,
     * not by the block it touched, which may have been mined since (the review of 2026-11-13).
     */
    public boolean rockStillHere(ServerSubLevel station, ServerSubLevel rock) {
        return level instanceof ServerLevel server && RockJoints.stillAt(server, station, front(), rock, keptAnchor);
    }

    /** Drops the kept rock's joint and forgets it, telling addons and computers {@code why}: the rock stays a ship, moving as it was. */
    private void forgetRock(RockKeptEvent.LetGo.Reason why) {
        RockJoints.drop(rockJoint);
        rockJoint = null;
        if (keptRock != null && level instanceof ServerLevel server) {
            TowedRocks.unkeep(keptRock, worldPosition);
            ServerSubLevel station = Ships.shipAt(server, worldPosition);
            NeoForge.EVENT_BUS.post(new RockKeptEvent.LetGo(server, worldPosition, station == null ? null : station.getUniqueId(), keptRock, why));
        }
        keptRock = null;
        keptBlocks = 0;
        keptAnchor = null;
        keptLevel = null;
        dockedByPower = false;
        setChanged();
    }

    /**
     * Lets the docked ship go: its blocks become their own ship again, moving as the station moves. A kept rock is let go as it is. Let go
     * while powered, the clamp is {@link #heldOff}: the power does not take the ship again at once.
     */
    public Status release() {
        Status status = releaseNow();
        if (status == Status.RELEASED && powered()) {
            holdOff(true);
        }
        return status;
    }

    private Status releaseNow() {
        if (!(level instanceof ServerLevel server)) {
            return set(Status.FAILED);
        }
        if (keptRock != null) {
            forgetRock(RockKeptEvent.LetGo.Reason.RELEASED);
            return set(Status.RELEASED);
        }
        if (!isDocked()) {
            return set(Status.EMPTY);
        }
        dockedByPower = false;
        return set(docked.release(server).status());
    }

    /**
     * The clamp is going (broken, or blown off by a crash): the ship it held goes free on the next tick, as its own ship again, rather
     * than staying part of the station with nothing left to let it go. The next tick, so no ship is made in the middle of whatever
     * is breaking the clamp.
     */
    void releaseAsItGoes(ServerLevel server) {
        if (keptRock != null) {
            forgetRock(RockKeptEvent.LetGo.Reason.BROKEN);
        }
        docked.releaseAsItGoes(server);
    }

    protected Status set(Status status) {
        this.status = status;
        return status;
    }

    @Override
    public boolean addToGoggleTooltip(List<net.minecraft.network.chat.Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** What it holds, how it lets go and what a pipe fills aboard, or why it holds nothing: on the server as it is, on a client as it was told. */
    @Override
    public void addMachineLines(List<net.minecraft.network.chat.Component> lines) {
        goggles().lines(lines);
        if (unloads()) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, net.minecraft.ChatFormatting.AQUA, "dock_fill.out");
        }
        DockFill.Reading filling = level instanceof ServerLevel server ? docked.fill().said(server) : fillingSeen;
        if (filling != null) {
            filling.lines(lines);
        }
    }

    /** Whether its goggles tell of something it holds. */
    protected boolean showsHeld() {
        Goggles now = goggles();
        return now.held() > 0 || now.kept() > 0;
    }

    private Goggles goggles() {
        if (!(level instanceof ServerLevel server)) {
            return seen;
        }
        return new Goggles(Ships.shipAt(server, worldPosition) != null, docked.size(), docked.name(), dockedByPower, status, keepRocks, keptBlocks, heldOff);
    }

    /** The client gets what the goggles show, not the docked blocks or the vessel's data. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("goggles", goggles().save());
        tag.putBoolean(DockedShip.OUT, unloads());
        DockFill.Reading filling = level instanceof ServerLevel server ? docked.fill().said(server) : fillingSeen;
        if (filling != null) {
            tag.put("filling", filling.save(registries));
        }
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        docked.load(tag);
        dockedByPower = tag.getBoolean("docked_by_power");
        heldOff = tag.getBoolean("held_off");
        keepRocks = tag.getBoolean("keep_rocks");
        keptRock = tag.hasUUID("kept_rock") ? tag.getUUID("kept_rock") : null;
        keptBlocks = keptRock == null ? 0 : tag.getInt("kept_blocks");
        keptAnchor = keptRock == null ? null : RockJoints.loadAnchor(tag, "kept_anchor");
        keptLevel = keptRock == null ? null : RockJoints.loadLevel(tag, "kept_level");
        if (tag.contains("goggles")) {
            seen = Goggles.read(tag.getCompound("goggles"));
            fillingSeen = tag.contains("filling") ? DockFill.Reading.read(tag.getCompound("filling"), registries) : null;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        docked.save(tag);
        tag.putBoolean("docked_by_power", dockedByPower);
        tag.putBoolean("held_off", heldOff);
        tag.putBoolean("keep_rocks", keepRocks);
        if (keptRock != null) {
            tag.putUUID("kept_rock", keptRock);
            tag.putInt("kept_blocks", keptBlocks);
            RockJoints.saveAnchor(tag, "kept_anchor", keptAnchor);
            RockJoints.saveLevel(tag, "kept_level", keptLevel);
        }
    }

    @Nullable
    static Direction facingOf(BlockState state) {
        return state.hasProperty(DockingClampBlock.FACING) ? state.getValue(DockingClampBlock.FACING) : null;
    }
}
