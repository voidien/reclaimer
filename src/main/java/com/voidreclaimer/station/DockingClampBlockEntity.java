package com.voidreclaimer.station;

import com.voidreclaimer.ship.RecordedChanges;
import com.voidreclaimer.api.event.RockKeptEvent;
import com.voidreclaimer.api.event.ShipDockedEvent;
import com.voidreclaimer.api.event.ShipUndockedEvent;
import com.voidreclaimer.earth.FormerShips;
import com.voidreclaimer.earth.Relaid;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.asteroid.TowedRocks;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.AboardEntities;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.HelmSeats;
import com.voidreclaimer.ship.MovingParts;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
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
public class DockingClampBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation,
        com.voidreclaimer.machine.MachineGoggles.Readout {
    /** Ticks between looks for a visitor while powered and empty. */
    static final int LOOK_TICKS = 5;
    /** How far from a quarter turn, and from level, a visitor may be. */
    public static final double ALIGN_DEGREES = 10.0;
    /** How long a Helm shows why this clamp last turned a ship away (docking mode, UI 5.3). */
    static final int REFUSAL_TICKS = 40;
    /** Every clamp loaded on a server, so a Helm finds the nearest without walking chunks. Server thread only. */
    private static final Set<DockingClampBlockEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());
    /** The blocks of the ships whose clamp has gone and that are not their own ships again yet ({@link #releaseAsItGoes}), by level. */
    private static final java.util.Map<ServerLevel, List<List<BlockPos>>> LEAVING = new WeakHashMap<>();

    /** What the clamp last did or found, for the peripheral. */
    public enum Status { IDLE, NOT_ON_SHIP, NO_VISITOR, MISALIGNED, BLOCKED, DOCKED, KEPT, RELEASED, EMPTY, LOST, FAILED }

    private final List<BlockPos> docked = new ArrayList<>();
    /** How often a release looks again for something still moving ({@link #stopMachines}). */
    private static final int STOP_PASSES = 8;
    private String dockedName = "";
    private CompoundTag dockedData = new CompoundTag();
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
        super(ModBlockEntities.DOCKING_CLAMP.get(), pos, state);
    }

    public boolean isDocked() {
        return !docked.isEmpty();
    }

    public String dockedName() {
        return dockedName;
    }

    /**
     * The clamp whose docked vessel has the block at {@code pos}, or null when none does: any clamp of the ship that block is on. Of two, as when
     * the vessel it docked to has docked in its turn, the one that holds the fewer blocks: the vessel's own, not its host's.
     */
    @Nullable
    public static DockingClampBlockEntity holding(ServerLevel level, BlockPos pos) {
        ServerSubLevel ship = com.voidreclaimer.ship.Ships.shipAt(level, pos);
        DockingClampBlockEntity holder = null;
        if (ship != null) {
            for (BlockEntity entity : com.voidreclaimer.ship.Ships.entitiesOf(level, ship)) {
                if (entity instanceof DockingClampBlockEntity clamp && clamp.holdsCloser(pos, holder)) {
                    holder = clamp;
                }
            }
        }
        return holder;
    }

    /** The vessel it holds was given another name ({@code ship.HelmBlockEntity#renameVessel}): the one it leaves with. */
    public void renameDocked(String name) {
        dockedName = name;
        setChanged();
    }

    /** Whether {@code pos}, in the station's plot, is one of the docked vessel's blocks. */
    public boolean holds(BlockPos pos) {
        return docked.contains(pos);
    }

    /** Whether it holds the vessel with the block at {@code pos}, and more closely than {@code other}, which holds it too, or is null. */
    public boolean holdsCloser(BlockPos pos, @Nullable DockingClampBlockEntity other) {
        return holds(pos) && (other == null || docked.size() < other.docked.size());
    }

    /** The docked vessel's blocks, in the station's plot; empty when nothing is docked. */
    public List<BlockPos> dockedBlocks() {
        return List.copyOf(docked);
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
        return worldPosition.relative(getBlockState().getValue(DockingClampBlock.FACING));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DockingClampBlockEntity clamp) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % LOOK_TICKS != 0) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos);
        if (clamp.isHolding()) {
            if (clamp.keptRock != null && (clamp.keptElsewhere() || TowedRocks.gone(clamp.keptRock))) {
                // The kept rock's ship was removed for good, by a command or an addon: it will never load again.
                clamp.forgetRock(RockKeptEvent.LetGo.Reason.LOST);
                clamp.set(Status.LOST);
            } else if (!powered && clamp.dockedByPower) {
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
            Status took = clamp.dock();
            if (took == Status.DOCKED || took == Status.KEPT) {
                clamp.dockedByPower = true;
                clamp.setChanged();
            }
        }
        if (level.getGameTime() % 20 == 0) {
            if (clamp.isDocked()) {
                clamp.forgetMinedCells(server);
            }
            int now = com.voidreclaimer.machine.MachineGoggles.shown(clamp::addMachineLines);
            if (now != clamp.shown) {
                clamp.shown = now;
                level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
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

    private void holdOff(boolean off) {
        if (heldOff != off) {
            heldOff = off;
            setChanged();
        }
    }

    /** The ship (not the station) with a block in the cell in front of the face, or null. */
    @Nullable
    private ServerSubLevel visitorAtFace(ServerLevel server) {
        ServerSubLevel station = Ships.shipAt(server, worldPosition);
        return station == null ? null : visitorAt(server, station, front());
    }

    /** {@link #visitorAt}'s ship and the block of it that touches the face. */
    private record Touching(ServerSubLevel ship, BlockPos block) {}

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
                return new Touching(ship, candidate);
            }
        }
        return null;
    }

    @Nullable
    private static ServerSubLevel visitorAt(ServerLevel server, ServerSubLevel station, BlockPos front) {
        Touching t = touching(server, station, front);
        return t == null ? null : t.ship();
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
        BlockPos front = front();
        if (!server.getBlockState(front).isAir()) {
            return set(Status.BLOCKED);
        }
        Touching found = touching(server, station, front);
        ServerSubLevel visitor = found == null ? null : found.ship();
        BlockPos touching = found == null ? null : found.block();
        if (visitor == null) {
            return set(Status.NO_VISITOR);
        }
        if (keepRocks && RockJoints.isRock(visitor)) {
            return keep(server, station, visitor);
        }
        Quaterniond relative = new Quaterniond(station.logicalPose().orientation()).conjugate().mul(new Quaterniond(visitor.logicalPose().orientation()));
        if (!StationMath.isLevel(relative, ALIGN_DEGREES) || StationMath.yawResidualDegrees(relative) > ALIGN_DEGREES) {
            return refuse(visitor, Status.MISALIGNED);
        }
        int turns = StationMath.quarterTurns(relative);
        Rotation rotation = StationMath.blockRotation(turns);
        List<BlockPos> blocks = StationAssembly.blocksOf(server, visitor);
        if (blocks.isEmpty()) {
            return set(Status.NO_VISITOR);
        }
        SubLevelAssemblyHelper.AssemblyTransform transform = new SubLevelAssemblyHelper.AssemblyTransform(touching, front, turns, rotation, server);
        List<BlockPos> landing = landing(server, blocks, transform);
        // What a bearing or piston aboard moves becomes blocks as it docks: set down first, they are checked for room and remembered as the
        // visitor's with the rest. Left to the docking itself they would stay with the station when the visitor is let go.
        if (landing != null && MovingParts.setDown(server, visitor) > 0) {
            blocks = StationAssembly.blocksOf(server, visitor);
            landing = landing(server, blocks, transform);
        }
        if (landing == null) {
            return refuse(visitor, Status.BLOCKED);
        }
        // First: its clamps may forget what is no longer theirs, and its data says what they hold.
        Set<BlockPos> chained = heldByClampsAmong(server, visitor, blocks);
        dockedName = visitor.getName() == null ? "" : visitor.getName();
        dockedData = visitor.getUserDataTag() == null ? new CompoundTag() : visitor.getUserDataTag().copy();
        UUID vessel = visitor.getUniqueId();
        Map<BlockPos, HelmSeat> seats = HelmSeats.at(server, blocks);
        // The disassembly leaves block changes recorded as if an item had made them (RecordedChanges).
        ServerSubLevel moving = visitor;
        BlockPos from = touching;
        RecordedChanges.isolated(server, () -> SimAssemblyHelper.disassembleSubLevel(server, moving, from, front, rotation, true));
        seats.forEach((helm, seat) -> {
            BlockPos flies = seat.flies();
            seat.moveTo(transform.apply(helm), station);
            seat.fly(flies == null ? null : transform.apply(flies));
        });
        Relaid laid = new Relaid(touching, front, turns);
        clampsMoved(server, landing, chained, laid);
        FormerShips.docked(station, worldPosition, vessel, dockedData, laid);
        docked.clear();
        docked.addAll(landing);
        dockedByPower = false;
        setChanged();
        set(Status.DOCKED);
        // Last, with the clamp as it will stay: a listener reads a clamp that holds the ship.
        NeoForge.EVENT_BUS.post(new ShipDockedEvent(server, worldPosition, station.getUniqueId(), vessel, dockedName, blocks, landing));
        return Status.DOCKED;
    }

    /**
     * The blocks that Docking Clamps among {@code blocks} hold, and the clamps among those in turn: the ships docked to a ship that is itself
     * docked or let go, which go where it goes. Each of those clamps first forgets the cells that are none of {@code ship}'s, the one they are all
     * part of now ({@link #forgetOthersCells}): once the ship has moved, the place it leaves can be given to any other.
     */
    private static Set<BlockPos> heldByClampsAmong(ServerLevel server, @Nullable ServerSubLevel ship, java.util.Collection<BlockPos> blocks) {
        Set<BlockPos> held = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<BlockPos> look = new java.util.ArrayDeque<>(ship == null ? List.of() : blocks);
        while (!look.isEmpty()) {
            if (server.getBlockEntity(look.poll()) instanceof DockingClampBlockEntity clamp) {
                clamp.forgetOthersCells(server, ship);
                for (BlockPos cell : clamp.docked) {
                    if (held.add(cell)) {
                        look.add(cell);
                    }
                }
            }
        }
        return held;
    }

    /**
     * A ship was moved from one plot to another, its blocks laid down again by {@code laid} and now at {@code now}: a clamp of its own that
     * holds a third ship still names that one's blocks where they were ({@code chained}), and could never let them go. It holds them where they
     * are now.
     */
    private static void clampsMoved(ServerLevel server, List<BlockPos> now, Set<BlockPos> chained, Relaid laid) {
        for (BlockPos pos : now) {
            if (server.getBlockEntity(pos) instanceof DockingClampBlockEntity clamp && clamp.isDocked()) {
                clamp.docked.replaceAll(cell -> chained.contains(cell) ? laid.block(cell) : cell);
                clamp.setChanged();
            }
        }
    }

    /** Where {@code blocks} land in the station's plot, or null if one has no room there. */
    @Nullable
    private static List<BlockPos> landing(ServerLevel server, List<BlockPos> blocks, SubLevelAssemblyHelper.AssemblyTransform transform) {
        List<BlockPos> landing = new ArrayList<>(blocks.size());
        for (BlockPos block : blocks) {
            BlockPos where = transform.apply(block);
            if (!server.getBlockState(where).isAir()) {
                return null;
            }
            landing.add(where);
        }
        return landing;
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

    /**
     * Forgets the docked cells that hold nothing now: a rock docked as blocks is the station's to mine, and a docked vessel's blocks can be
     * broken. Once none is left the clamp is empty again, rather than docked for good, and it never makes a ship of what is built there later
     * (the review of 2026-11-13). Only cells whose chunks are loaded; one outside the clamp's own ship's plot, where docked blocks land, goes
     * at once ({@link #forgetOthersCells}).
     */
    void forgetMinedCells(ServerLevel server) {
        ServerSubLevel station = Ships.shipAt(server, worldPosition);
        if (station == null) {
            return;
        }
        forgetOthersCells(server, station);
        // A cell a docked bearing or piston emptied is no mined one: its block comes back as it stops, at any time and not only as the vessel leaves.
        if (MovingParts.anyRunning(server, docked)) {
            return;
        }
        if (docked.stream().noneMatch(cell -> server.isLoaded(cell) && server.getBlockState(cell).isAir())) {
            return;
        }
        // Nor one that a gantry emptied, which no machine at a cell of its own says it is moving.
        Set<BlockPos> moving = MovingParts.takenFrom(server, station);
        forgetCells(cell -> server.isLoaded(cell) && server.getBlockState(cell).isAir() && !moving.contains(cell));
    }

    /**
     * Forgets the docked cells that are not {@code own}'s, the ship this clamp is part of. A clamp saved before it was told where its ship's
     * blocks went ({@link #clampsMoved}) names cells of a plot that was left, and the next ship made may be given that plot: letting go, it would
     * tear blocks out of that one.
     */
    private void forgetOthersCells(ServerLevel server, ServerSubLevel own) {
        forgetCells(cell -> Ships.shipAt(server, cell) != own);
    }

    /** Forgets the docked cells that are {@code gone}: with none left the clamp is empty. */
    private void forgetCells(java.util.function.Predicate<BlockPos> gone) {
        if (docked.removeIf(gone)) {
            if (docked.isEmpty()) {
                dockedName = "";
                dockedData = new CompoundTag();
                dockedByPower = false;
                set(Status.EMPTY);
                if (level instanceof ServerLevel server && Ships.shipAt(server, worldPosition) instanceof ServerSubLevel station) {
                    FormerShips.lost(station, worldPosition);
                }
            }
            setChanged();
        }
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
        if (status == Status.RELEASED && level != null && level.hasNeighborSignal(worldPosition)) {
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
        // While it still names them: what stops is set down where it had got to, and the clamp is told where (setDown).
        stopMachines(server, worldPosition, docked);
        List<BlockPos> held = List.copyOf(docked);
        docked.clear();
        dockedByPower = false;
        setChanged();
        return set(release(server, worldPosition, held, dockedName, dockedData));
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
        if (!isDocked()) {
            return;
        }
        // Not a copy that is fixed: a machine of the ship's can stop before the next tick (setDown).
        List<BlockPos> held = new ArrayList<>(docked);
        String name = dockedName;
        CompoundTag data = dockedData.copy();
        BlockPos at = worldPosition;
        docked.clear();
        var game = server.getServer();
        LEAVING.computeIfAbsent(server, any -> new ArrayList<>()).add(held);
        game.tell(new net.minecraft.server.TickTask(game.getTickCount() + 1, () -> {
            try {
                stopMachines(server, at, held);
                release(server, at, held, name, data);
            } finally {
                LEAVING.getOrDefault(server, new ArrayList<>()).removeIf(one -> one == held);
            }
        }));
    }

    /**
     * Whether the block at {@code pos} is of a ship whose clamp has just gone: no clamp holds it, and it is not its own ship again until the
     * next tick, so the ship it stands on is not the one it belongs to.
     */
    public static boolean isLeaving(ServerLevel level, BlockPos pos) {
        List<List<BlockPos>> leaving = LEAVING.get(level);
        return leaving != null && leaving.stream().anyMatch(held -> held.contains(pos));
    }

    /**
     * Stops all that moves of a ship the clamp at {@code clamp} docked and of those docked to that one, whose blocks are an entity of the
     * station's until then: back in place, they leave with their ship. {@code named} is told where they went, as {@link #setDown} tells it.
     */
    private static void stopMachines(ServerLevel server, BlockPos clamp, List<BlockPos> named) {
        ServerSubLevel station = Ships.shipAt(server, clamp);
        if (station == null) {
            return;
        }
        // A contraption set down can carry the machine that drives another, or a clamp.
        for (int pass = 0; pass < STOP_PASSES; pass++) {
            Set<BlockPos> cells = new java.util.HashSet<>();
            named.stream().filter(cell -> Ships.shipAt(server, cell) == station).forEach(cells::add);
            cells.addAll(heldByClampsAmong(server, station, List.copyOf(cells)));
            if (!(MovingParts.stopAt(server, cells) | MovingParts.setDownFrom(server, station, cells))) {
                return;
            }
        }
    }

    /**
     * Blocks that a contraption had taken up are blocks again: each from the cell it was taken from to the one it stands in now
     * ({@code moved}; one that found no room is left out, and was taken from {@code from} all the same; one that came out of a machine that
     * stays is in {@code moved} only). A clamp that named the first names the second from then on, so a docked ship keeps its door or its crane's load wherever that stopped.
     */
    public static void setDown(ServerLevel level, Set<BlockPos> from, Map<BlockPos, BlockPos> moved) {
        for (DockingClampBlockEntity clamp : loaded(level)) {
            if (clamp.isDocked() && follow(clamp.docked, from, moved)) {
                clamp.setChanged();
            }
        }
        LEAVING.getOrDefault(level, List.of()).forEach(held -> follow(held, from, moved));
    }

    /** Has {@code named} name each of its cells that is among {@code from} by where {@code moved} says its block went. Whether there was one. */
    private static boolean follow(List<BlockPos> named, Set<BlockPos> from, Map<BlockPos, BlockPos> moved) {
        List<BlockPos> theirs = named.stream().filter(cell -> from.contains(cell) || moved.containsKey(cell)).toList();
        if (theirs.isEmpty()) {
            return false;
        }
        Set<BlockPos> now = new java.util.LinkedHashSet<>(named);
        now.removeAll(from);
        theirs.stream().map(moved::get).filter(java.util.Objects::nonNull).forEach(now::add);
        named.clear();
        named.addAll(now);
        return true;
    }

    /** Assembles the blocks of a ship a clamp at {@code clamp} docked, those of {@code named} still part of the station, back into their own ship. */
    private static Status release(ServerLevel server, BlockPos clamp, List<BlockPos> named, String dockedName, CompoundTag dockedData) {
        ServerSubLevel station = Ships.shipAt(server, clamp);
        // Never a cell of another ship's (forgetOthersCells): a clamp just loaded has not looked yet.
        List<BlockPos> held = named.stream().filter(cell -> Ships.shipAt(server, cell) == station).toList();
        Set<BlockPos> whole = new java.util.LinkedHashSet<>(held);
        // A ship that docked to this one's own clamp while it was docked here is none of this clamp's blocks, and leaves with it all the same.
        Set<BlockPos> chained = heldByClampsAmong(server, station, held);
        whole.addAll(chained);
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos min = null, max = null;
        for (BlockPos pos : whole) {
            if (server.getBlockState(pos).isAir()) {
                continue;
            }
            blocks.add(pos);
            min = min == null ? pos : new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
            max = max == null ? pos : new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
        }
        if (blocks.isEmpty()) {
            return Status.EMPTY;
        }
        Map<BlockPos, HelmSeat> seats = HelmSeats.at(server, blocks);
        java.util.function.Function<BlockPos, Vec3> inWorld = pos -> station == null ? Vec3.atCenterOf(pos) : station.logicalPose().transformPosition(Vec3.atCenterOf(pos));
        Map<HelmSeat, Vec3> places = new HashMap<>();
        // By Crew Station's seat, where the Helm its sitter flies by stood.
        Map<HelmSeat, Vec3> flown = new HashMap<>();
        seats.forEach((helm, seat) -> {
            places.put(seat, inWorld.apply(helm));
            if (seat.flies() != null) {
                flown.put(seat, inWorld.apply(seat.flies()));
            }
        });
        // Its glue and what stands on it, which Sable's assembly would leave on the station.
        var carried = AboardEntities.pickUpFrom(server, blocks, blocks.get(0));
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(server, blocks.get(0), blocks, new BoundingBox3i(min, max));
        AboardEntities.setDown(server, carried, ship == null ? blocks.get(0) : ship.getPlot().getCenterBlock(), 0);
        if (ship == null) {
            return Status.FAILED;
        }
        Relaid laid = new Relaid(blocks.get(0), ship.getPlot().getCenterBlock(), 0);
        clampsMoved(server, blocks.stream().map(laid::block).toList(), chained, laid);
        // A clamp whose ship brought this one along counts its blocks as its own ship's: whatever is built where they were is the station's.
        Set<BlockPos> left = Set.copyOf(blocks);
        for (DockingClampBlockEntity other : loaded(server)) {
            if (station != null && Ships.shipAt(server, other.worldPosition) == station) {
                other.forgetCells(left::contains);
            }
        }
        places.forEach((seat, place) -> {
            BlockPos chair = Ships.chairNearest(server, ship, place, seat.atStation());
            if (chair != null) {
                seat.moveTo(chair, ship);
                Vec3 helm = flown.get(seat);
                seat.fly(helm == null ? null : Ships.chairNearest(server, ship, helm, false));
            }
        });
        if (!dockedName.isBlank()) {
            ship.setName(dockedName);
        } else {
            com.voidreclaimer.ship.identity.ShipRegistry.cameBackUnnamed(server.getServer(), null, ship.getUniqueId());
        }
        CompoundTag data = FormerShips.undocked(station, clamp, ship.getUniqueId(), dockedData, new java.util.HashSet<>(blocks)::contains, laid);
        if (!data.isEmpty()) {
            ship.setUserDataTag(data);
        }
        NeoForge.EVENT_BUS.post(new ShipUndockedEvent(server, clamp, station == null ? null : station.getUniqueId(), ship.getUniqueId(), dockedName));
        return Status.RELEASED;
    }

    private Status set(Status status) {
        this.status = status;
        return status;
    }

    @Override
    public boolean addToGoggleTooltip(List<net.minecraft.network.chat.Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** What it holds and how it lets go, or why it holds nothing: on the server as it is, on a client as it was told. */
    @Override
    public void addMachineLines(List<net.minecraft.network.chat.Component> lines) {
        goggles().lines(lines);
    }

    private Goggles goggles() {
        if (!(level instanceof ServerLevel server)) {
            return seen;
        }
        return new Goggles(Ships.shipAt(server, worldPosition) != null, docked.size(), dockedName, dockedByPower, status, keepRocks, keptBlocks, heldOff);
    }

    /** The client gets what the goggles show, not the docked blocks or the vessel's data. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("goggles", goggles().save());
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        docked.clear();
        for (long packed : tag.getLongArray("docked")) {
            docked.add(BlockPos.of(packed));
        }
        dockedName = tag.getString("docked_name");
        dockedData = tag.getCompound("docked_data");
        dockedByPower = tag.getBoolean("docked_by_power");
        heldOff = tag.getBoolean("held_off");
        keepRocks = tag.getBoolean("keep_rocks");
        keptRock = tag.hasUUID("kept_rock") ? tag.getUUID("kept_rock") : null;
        keptBlocks = keptRock == null ? 0 : tag.getInt("kept_blocks");
        keptAnchor = keptRock == null ? null : RockJoints.loadAnchor(tag, "kept_anchor");
        keptLevel = keptRock == null ? null : RockJoints.loadLevel(tag, "kept_level");
        if (tag.contains("goggles")) {
            seen = Goggles.read(tag.getCompound("goggles"));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        long[] packed = new long[docked.size()];
        for (int i = 0; i < packed.length; i++) {
            packed[i] = docked.get(i).asLong();
        }
        tag.put("docked", new LongArrayTag(packed));
        tag.putString("docked_name", dockedName);
        tag.put("docked_data", dockedData);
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
