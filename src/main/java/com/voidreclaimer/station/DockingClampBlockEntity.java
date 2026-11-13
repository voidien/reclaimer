package com.voidreclaimer.station;

import com.voidreclaimer.api.event.ShipDockedEvent;
import com.voidreclaimer.api.event.ShipUndockedEvent;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.HelmSeats;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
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

    /** What the clamp last did or found, for the peripheral. */
    public enum Status { IDLE, NOT_ON_SHIP, NO_VISITOR, MISALIGNED, BLOCKED, DOCKED, RELEASED, EMPTY, FAILED }

    private final List<BlockPos> docked = new ArrayList<>();
    private String dockedName = "";
    private CompoundTag dockedData = new CompoundTag();
    private boolean dockedByPower;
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
    record Goggles(boolean onStation, int held, String name, boolean byPower, Status status) {
        static final Goggles NONE = new Goggles(false, 0, "", false, Status.IDLE);

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("on_station", onStation);
            tag.putInt("held", held);
            tag.putString("name", name);
            tag.putBoolean("by_power", byPower);
            tag.putString("status", status.name());
            return tag;
        }

        static Goggles read(CompoundTag tag) {
            Status status;
            try {
                status = Status.valueOf(tag.getString("status"));
            } catch (IllegalArgumentException unknown) {
                status = Status.IDLE;
            }
            return new Goggles(tag.getBoolean("on_station"), tag.getInt("held"), tag.getString("name"), tag.getBoolean("by_power"), status);
        }

        void lines(List<net.minecraft.network.chat.Component> lines) {
            if (held > 0) {
                if (name.isBlank()) {
                    say(lines, net.minecraft.ChatFormatting.AQUA, "clamp.holding_unnamed", held);
                } else {
                    say(lines, net.minecraft.ChatFormatting.AQUA, "clamp.holding", name, held);
                }
                say(lines, net.minecraft.ChatFormatting.GRAY, byPower ? "clamp.lets_go_unpowered" : "clamp.lets_go_on_use");
            } else if (!onStation) {
                say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.not_on_station");
            } else {
                switch (status) {
                    case NO_VISITOR -> say(lines, net.minecraft.ChatFormatting.GRAY, "clamp.no_visitor");
                    case MISALIGNED -> say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.misaligned");
                    case BLOCKED -> say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.blocked");
                    case FAILED -> say(lines, net.minecraft.ChatFormatting.GOLD, "clamp.failed");
                    default -> say(lines, net.minecraft.ChatFormatting.GRAY, "clamp.empty");
                }
            }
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

    /** Whether {@code pos}, in the station's plot, is one of the docked vessel's blocks. */
    public boolean holds(BlockPos pos) {
        return docked.contains(pos);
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

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            LOADED.add(this);
        }
    }

    /** Back in the list if this clamp is put back without loading again: {@link #loaded} drops it once removed. */
    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (level instanceof ServerLevel) {
            LOADED.add(this);
        }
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
        if (clamp.isDocked()) {
            if (!powered && clamp.dockedByPower) {
                clamp.release();
            }
        } else if (powered) {
            if (clamp.dock() == Status.DOCKED) {
                clamp.dockedByPower = true;
            }
        }
        if (level.getGameTime() % 20 == 0) {
            int now = com.voidreclaimer.machine.MachineGoggles.shown(clamp::addMachineLines);
            if (now != clamp.shown) {
                clamp.shown = now;
                level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Docks the ship whose block sits in front of the clamp, if there is one and it is aligned. */
    public Status dock() {
        if (!(level instanceof ServerLevel server)) {
            return set(Status.FAILED);
        }
        if (isDocked()) {
            return set(Status.DOCKED);
        }
        ServerSubLevel station = Ships.shipAt(server, worldPosition);
        if (station == null) {
            return set(Status.NOT_ON_SHIP);
        }
        BlockPos front = front();
        if (!server.getBlockState(front).isAir()) {
            return set(Status.BLOCKED);
        }
        Vec3 point = station.logicalPose().transformPosition(Vec3.atCenterOf(front));
        ServerSubLevel visitor = null;
        BlockPos touching = null;
        for (ServerSubLevel ship : SubLevelContainer.getContainer(server).getAllSubLevels()) {
            if (ship == station || ship.isRemoved()) {
                continue;
            }
            Vec3 local = ship.logicalPose().transformPositionInverse(point);
            BlockPos candidate = BlockPos.containing(local);
            // From far away a ship's coordinates run on past its plot, and a block found there is another ship's.
            if (Ships.shipAt(server, candidate) == ship && !server.getBlockState(candidate).isAir()) {
                visitor = ship;
                touching = candidate;
                break;
            }
        }
        if (visitor == null) {
            return set(Status.NO_VISITOR);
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
        List<BlockPos> landing = new ArrayList<>(blocks.size());
        for (BlockPos block : blocks) {
            BlockPos where = transform.apply(block);
            if (!server.getBlockState(where).isAir()) {
                return refuse(visitor, Status.BLOCKED);
            }
            landing.add(where);
        }
        dockedName = visitor.getName() == null ? "" : visitor.getName();
        dockedData = visitor.getUserDataTag() == null ? new CompoundTag() : visitor.getUserDataTag().copy();
        UUID vessel = visitor.getUniqueId();
        Map<BlockPos, HelmSeat> seats = HelmSeats.at(server, blocks);
        SimAssemblyHelper.disassembleSubLevel(server, visitor, touching, front, rotation, true);
        seats.forEach((helm, seat) -> seat.moveTo(transform.apply(helm), station));
        docked.clear();
        docked.addAll(landing);
        dockedByPower = false;
        setChanged();
        set(Status.DOCKED);
        // Last, with the clamp as it will stay: a listener reads a clamp that holds the ship.
        NeoForge.EVENT_BUS.post(new ShipDockedEvent(server, worldPosition, station.getUniqueId(), vessel, dockedName, blocks, landing));
        return Status.DOCKED;
    }

    /** Lets the docked ship go: its blocks become their own ship again, moving as the station moves. */
    public Status release() {
        if (!(level instanceof ServerLevel server)) {
            return set(Status.FAILED);
        }
        if (!isDocked()) {
            return set(Status.EMPTY);
        }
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
        if (!isDocked()) {
            return;
        }
        List<BlockPos> held = List.copyOf(docked);
        String name = dockedName;
        CompoundTag data = dockedData.copy();
        BlockPos at = worldPosition;
        docked.clear();
        var game = server.getServer();
        game.tell(new net.minecraft.server.TickTask(game.getTickCount() + 1, () -> release(server, at, held, name, data)));
    }

    /** Assembles {@code held}, the blocks of a ship a clamp at {@code clamp} docked, back into their own ship. */
    private static Status release(ServerLevel server, BlockPos clamp, List<BlockPos> held, String dockedName, CompoundTag dockedData) {
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos min = null, max = null;
        for (BlockPos pos : held) {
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
        ServerSubLevel station = Ships.shipAt(server, clamp);
        Map<BlockPos, HelmSeat> seats = HelmSeats.at(server, blocks);
        Map<HelmSeat, Vec3> places = new HashMap<>();
        seats.forEach((helm, seat) -> places.put(seat, station == null ? Vec3.atCenterOf(helm) : station.logicalPose().transformPosition(Vec3.atCenterOf(helm))));
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(server, blocks.get(0), blocks, new BoundingBox3i(min, max));
        if (ship == null) {
            return Status.FAILED;
        }
        places.forEach((seat, place) -> {
            HelmBlockEntity helm = Ships.helmNearest(server, ship, place);
            if (helm != null) {
                seat.moveTo(helm.getBlockPos(), ship);
            }
        });
        if (!dockedName.isBlank()) {
            ship.setName(dockedName);
        }
        if (!dockedData.isEmpty()) {
            ship.setUserDataTag(dockedData.copy());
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
        return new Goggles(Ships.shipAt(server, worldPosition) != null, docked.size(), dockedName, dockedByPower, status);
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
    }

    @Nullable
    static Direction facingOf(BlockState state) {
        return state.hasProperty(DockingClampBlock.FACING) ? state.getValue(DockingClampBlock.FACING) : null;
    }
}
