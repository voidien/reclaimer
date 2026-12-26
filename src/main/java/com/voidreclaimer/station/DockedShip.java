package com.voidreclaimer.station;

import com.voidreclaimer.api.event.ShipDockedEvent;
import com.voidreclaimer.api.event.ShipUndockedEvent;
import com.voidreclaimer.earth.FormerShips;
import com.voidreclaimer.earth.Relaid;
import com.voidreclaimer.ship.AboardEntities;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.HelmSeats;
import com.voidreclaimer.ship.MovingParts;
import com.voidreclaimer.ship.RecordedChanges;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A vessel held as blocks of another ship, and the one way in and out of that: its blocks move into the station's plot ({@link #take}), and are
 * their own ship again when let go ({@link #release(ServerLevel)}), with its name and number, its data, whoever sits at its Helms, its links and
 * whatever it holds in turn. A part of each {@link DockHolder}, saved in its block entity. The two ends of a move are one write: both ships are
 * in the level's ship file, which {@code link/ShipWrites} writes whole.
 */
public final class DockedShip {
    /** What letting go came to: RELEASED with the ship, or why there is none. */
    public record Released(Status status, @Nullable ServerSubLevel ship) {}

    /** Those of every holder loaded on a server. Server thread only. */
    private static final Set<DockedShip> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    /** The blocks of the ships whose holder has gone and that are not their own ships again yet ({@link #releaseAsItGoes}), by level. */
    private static final Map<ServerLevel, List<List<BlockPos>>> LEAVING = new WeakHashMap<>();

    /** How often a release looks again for something still moving ({@link #stopMachines}). */
    private static final int STOP_PASSES = 8;

    /** Where a holder's save, and what a client is sent of it, say that it is turned round ({@link DockFill#isOut}). */
    static final String OUT = "fill_out";

    private final BlockEntity owner;
    private final List<BlockPos> docked = new ArrayList<>();
    private String name = "";
    private CompoundTag data = new CompoundTag();
    private final DockFill fill = new DockFill(this);

    /** That of {@code owner}, a {@link DockHolder}. */
    <T extends BlockEntity & DockHolder> DockedShip(T owner) {
        this.owner = owner;
    }

    private DockHolder holder() {
        return (DockHolder) owner;
    }

    /** The holder is in its level: loaded, set or put back. */
    void loaded() {
        if (owner.getLevel() instanceof ServerLevel) {
            LOADED.add(this);
        }
    }

    /** Those of the holders loaded in {@code level}, dropping any whose block is gone. */
    static List<DockedShip> loaded(ServerLevel level) {
        List<DockedShip> found = new ArrayList<>();
        for (Iterator<DockedShip> it = LOADED.iterator(); it.hasNext();) {
            DockedShip each = it.next();
            if (each.owner.isRemoved()) {
                it.remove();
            } else if (each.owner.getLevel() == level) {
                found.add(each);
            }
        }
        return found;
    }

    /** The block that holds it. */
    public BlockPos holderPos() {
        return owner.getBlockPos();
    }

    public boolean isDocked() {
        return !docked.isEmpty();
    }

    public int size() {
        return docked.size();
    }

    /** The name it came with and leaves with; empty for one never named. */
    public String name() {
        return name;
    }

    /** It was given another name while docked ({@code ship.HelmBlockEntity#renameVessel}): the one it leaves with. */
    public void rename(String to) {
        name = to;
        owner.setChanged();
    }

    /** What fills its tanks from a pipe at the holder, or empties them into it. */
    DockFill fill() {
        return fill;
    }

    /** Whether it is held and stays so: its holder is there, and not itself part of a ship that is just leaving. */
    boolean isHeldNow(ServerLevel level) {
        return isDocked() && !owner.isRemoved() && !isLeaving(level, owner.getBlockPos());
    }

    /** {@link #docked} is another list than it was. */
    private void changed() {
        fill.forget();
        owner.setChanged();
    }

    /** Whether {@code pos}, in the station's plot, is one of its blocks. */
    public boolean holds(BlockPos pos) {
        return docked.contains(pos);
    }

    /** Whether it has the block at {@code pos}, and holds it more closely than {@code other}, which holds it too, or is null. */
    public boolean holdsCloser(BlockPos pos, @Nullable DockHolder other) {
        return holds(pos) && (other == null || size() < other.dockedShip().size());
    }

    /** Its blocks, in the station's plot; empty when nothing is docked. */
    public List<BlockPos> blocks() {
        return List.copyOf(docked);
    }

    /**
     * Takes in {@code visitor}: its block at {@code from}, in its own plot, goes to {@code to} in {@code station}'s, and the rest round it by
     * {@code turns} quarter turns. DOCKED, or, with nothing changed, NO_VISITOR (it has no block) or BLOCKED (one has no room).
     */
    Status take(ServerLevel server, ServerSubLevel station, ServerSubLevel visitor, BlockPos from, BlockPos to, int turns) {
        Rotation rotation = StationMath.blockRotation(turns);
        List<BlockPos> blocks = StationAssembly.blocksOf(server, visitor);
        if (blocks.isEmpty()) {
            return Status.NO_VISITOR;
        }
        SubLevelAssemblyHelper.AssemblyTransform transform = new SubLevelAssemblyHelper.AssemblyTransform(from, to, turns, rotation, server);
        List<BlockPos> landing = landing(server, blocks, transform);
        // What a bearing or piston aboard moves becomes blocks as it docks: set down first, they are checked for room and remembered as the
        // visitor's with the rest. Left to the docking itself they would stay with the station when the visitor is let go.
        if (landing != null && MovingParts.setDown(server, visitor) > 0) {
            blocks = StationAssembly.blocksOf(server, visitor);
            landing = landing(server, blocks, transform);
        }
        if (landing == null) {
            return Status.BLOCKED;
        }
        // First: its clamps may forget what is no longer theirs, and its data says what they hold.
        Set<BlockPos> chained = heldByClampsAmong(server, visitor, blocks);
        name = visitor.getName() == null ? "" : visitor.getName();
        data = visitor.getUserDataTag() == null ? new CompoundTag() : visitor.getUserDataTag().copy();
        UUID vessel = visitor.getUniqueId();
        Map<BlockPos, HelmSeat> seats = HelmSeats.at(server, blocks);
        // The disassembly leaves block changes recorded as if an item had made them (RecordedChanges).
        RecordedChanges.isolated(server, () -> SimAssemblyHelper.disassembleSubLevel(server, visitor, from, to, rotation, true));
        seats.forEach((helm, seat) -> {
            BlockPos flies = seat.flies();
            seat.moveTo(transform.apply(helm), station);
            seat.fly(flies == null ? null : transform.apply(flies));
        });
        Relaid laid = new Relaid(from, to, turns);
        clampsMoved(server, landing, chained, laid);
        FormerShips.docked(station, owner.getBlockPos(), vessel, data, laid);
        docked.clear();
        docked.addAll(landing);
        changed();
        holder().dockedChanged(true);
        // Last, with the holder as it will stay: a listener reads one that holds the ship.
        NeoForge.EVENT_BUS.post(new ShipDockedEvent(server, owner.getBlockPos(), station.getUniqueId(), vessel, name, blocks, landing, holder().isHangar()));
        return Status.DOCKED;
    }

    /** Where {@code visitor}'s blocks would land by {@link #take}: whether each has room now. */
    static boolean hasRoom(ServerLevel server, ServerSubLevel visitor, BlockPos from, BlockPos to, int turns) {
        return landing(server, StationAssembly.blocksOf(server, visitor),
                new SubLevelAssemblyHelper.AssemblyTransform(from, to, turns, StationMath.blockRotation(turns), server)) != null;
    }

    /**
     * The blocks that Docking Clamps and Hangar Cradles among {@code blocks} hold, and those among them in turn: the ships docked to a ship
     * that is itself docked or let go, which go where it goes. Each of those clamps first forgets the cells that are none of {@code ship}'s, the one they are all
     * part of now ({@link #forgetOthersCells}): once the ship has moved, the place it leaves can be given to any other.
     */
    private static Set<BlockPos> heldByClampsAmong(ServerLevel server, @Nullable ServerSubLevel ship, java.util.Collection<BlockPos> blocks) {
        Set<BlockPos> held = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<BlockPos> look = new java.util.ArrayDeque<>(ship == null ? List.of() : blocks);
        while (!look.isEmpty()) {
            if (server.getBlockEntity(look.poll()) instanceof DockHolder holder) {
                DockedShip clamp = holder.dockedShip();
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
            if (server.getBlockEntity(pos) instanceof DockHolder holder && holder.dockedShip().isDocked()) {
                holder.dockedShip().docked.replaceAll(cell -> chained.contains(cell) ? laid.block(cell) : cell);
                holder.dockedShip().changed();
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
     * Forgets the docked cells that hold nothing now: a rock docked as blocks is the station's to mine, and a docked vessel's blocks can be
     * broken. Once none is left the clamp is empty again, rather than docked for good, and it never makes a ship of what is built there later
     * (the review of 2026-11-13). Only cells whose chunks are loaded; one outside the clamp's own ship's plot, where docked blocks land, goes
     * at once ({@link #forgetOthersCells}).
     */
    void forgetMinedCells(ServerLevel server) {
        ServerSubLevel station = Ships.shipAt(server, owner.getBlockPos());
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
                name = "";
                data = new CompoundTag();
                holder().dockedChanged(false);
                if (owner.getLevel() instanceof ServerLevel server && Ships.shipAt(server, owner.getBlockPos()) instanceof ServerSubLevel station) {
                    FormerShips.lost(station, owner.getBlockPos());
                }
            }
            changed();
        }
    }

    /** Lets it go: its blocks become their own ship again, moving as the station moves. */
    Released release(ServerLevel server) {
        if (!isDocked()) {
            return new Released(Status.EMPTY, null);
        }
        // While it still names them: what stops is set down where it had got to, and the holder is told where (setDown).
        stopMachines(server, owner.getBlockPos(), docked);
        List<BlockPos> held = List.copyOf(docked);
        docked.clear();
        changed();
        return release(server, owner.getBlockPos(), held, name, data, holder().isHangar());
    }

    /**
     * The holder is going (broken, or blown off by a crash): the ship it held goes free on the next tick, as its own ship again, rather
     * than staying part of the station with nothing left to let it go. The next tick, so no ship is made in the middle of whatever
     * is breaking the block.
     */
    void releaseAsItGoes(ServerLevel server) {
        releaseAsItGoes(server, ship -> {});
    }

    /** The same, telling {@code free} of the ship once it is one. */
    void releaseAsItGoes(ServerLevel server, java.util.function.Consumer<ServerSubLevel> free) {
        if (!isDocked()) {
            return;
        }
        // Not a copy that is fixed: a machine of the ship's can stop before the next tick (setDown).
        List<BlockPos> held = new ArrayList<>(docked);
        String named = name;
        CompoundTag its = data.copy();
        BlockPos at = owner.getBlockPos();
        boolean hangar = holder().isHangar();
        docked.clear();
        fill.forget();
        var game = server.getServer();
        LEAVING.computeIfAbsent(server, any -> new ArrayList<>()).add(held);
        game.tell(new net.minecraft.server.TickTask(game.getTickCount() + 1, () -> {
            try {
                stopMachines(server, at, held);
                Released released = release(server, at, held, named, its, hangar);
                if (released.ship() != null) {
                    free.accept(released.ship());
                }
            } finally {
                LEAVING.getOrDefault(server, new ArrayList<>()).removeIf(one -> one == held);
            }
        }));
    }

    /**
     * Whether the block at {@code pos} is of a ship whose holder has just gone: nothing holds it, and it is not its own ship again until the
     * next tick, so the ship it stands on is not the one it belongs to.
     */
    public static boolean isLeaving(ServerLevel level, BlockPos pos) {
        List<List<BlockPos>> leaving = LEAVING.get(level);
        return leaving != null && leaving.stream().anyMatch(held -> held.contains(pos));
    }

    /**
     * Stops all that moves of a ship the holder at {@code clamp} docked and of those docked to that one, whose blocks are an entity of the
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
     * stays is in {@code moved} only). A holder that named the first names the second from then on, so a docked ship keeps its door or its crane's load wherever that stopped.
     */
    public static void setDown(ServerLevel level, Set<BlockPos> from, Map<BlockPos, BlockPos> moved) {
        for (DockedShip each : loaded(level)) {
            if (each.isDocked() && follow(each.docked, from, moved)) {
                each.changed();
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

    /** Assembles the blocks of a ship a holder at {@code clamp} docked, those of {@code named} still part of the station, back into their own ship. */
    private static Released release(ServerLevel server, BlockPos clamp, List<BlockPos> named, String dockedName, CompoundTag dockedData, boolean hangar) {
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
            return new Released(Status.EMPTY, null);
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
            return new Released(Status.FAILED, null);
        }
        Relaid laid = new Relaid(blocks.get(0), ship.getPlot().getCenterBlock(), 0);
        clampsMoved(server, blocks.stream().map(laid::block).toList(), chained, laid);
        // A clamp whose ship brought this one along counts its blocks as its own ship's: whatever is built where they were is the station's.
        Set<BlockPos> left = Set.copyOf(blocks);
        for (DockedShip other : loaded(server)) {
            if (station != null && Ships.shipAt(server, other.owner.getBlockPos()) == station) {
                other.forgetCells(left::contains);
            }
        }
        places.forEach((seat, place) -> {
            BlockPos chair = Ships.chairNearest(server, ship, place, seat.chair());
            if (chair != null) {
                seat.moveTo(chair, ship);
                Vec3 helm = flown.get(seat);
                seat.fly(helm == null ? null : Ships.chairNearest(server, ship, helm, com.voidreclaimer.ship.HelmBlockEntity.class));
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
        NeoForge.EVENT_BUS.post(new ShipUndockedEvent(server, clamp, station == null ? null : station.getUniqueId(), ship.getUniqueId(), dockedName, hangar));
        return new Released(Status.RELEASED, ship);
    }

    void load(CompoundTag tag) {
        docked.clear();
        for (long packed : tag.getLongArray("docked")) {
            docked.add(BlockPos.of(packed));
        }
        name = tag.getString("docked_name");
        data = tag.getCompound("docked_data");
        // Not there in a world from before 2026-12-26: not stopped.
        fill.setStopped(tag.getBoolean("fill_stopped"));
        // Nor this: into the vessel.
        fill.setOut(tag.getBoolean(OUT));
        fill.forget();
    }

    void save(CompoundTag tag) {
        long[] packed = new long[docked.size()];
        for (int i = 0; i < packed.length; i++) {
            packed[i] = docked.get(i).asLong();
        }
        tag.put("docked", new LongArrayTag(packed));
        tag.putString("docked_name", name);
        tag.put("docked_data", data);
        if (fill.isStopped()) {
            tag.putBoolean("fill_stopped", true);
        }
        if (fill.isOut()) {
            tag.putBoolean(OUT, true);
        }
    }
}
