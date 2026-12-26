package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JoinedHulls;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.station.HangarRules.Region;
import com.voidreclaimer.station.HangarRules.Status;
import com.voidreclaimer.station.HangarRules.Visitor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * One cradle of a hangar pad. The pad is every cradle that joins it ({@link HangarRules#region}); its first cell does the pad's work: it
 * looks for a ship over the pad that may be taken ({@link HangarRules#judge}), has it drawn in ({@link HangarDraws}) and docks it as the
 * Docking Clamp does ({@link DockedShip}), and lets it go again when its pilot holds a flight key, when the pad is used, or when a computer
 * says so. The ship is held by the cell that was the first when it came in; a cell that lets one go remembers it until it has left.
 */
public class HangarCradleBlockEntity extends BlockEntity implements DockHolder, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation,
        MachineGoggles.Readout {
    /** Ticks between looks for a ship over the pad. */
    public static final int LOOK_TICKS = 5;
    /** Looks in a row that turn a ship away for the same reason before its pilot is told: one flying past is not. */
    private static final int TELL_LOOKS = 3;
    /** A ship that has not come in after this many ticks is stuck on something: the pad gives it up. */
    static final int DRAW_TICKS = 400;
    /** How much farther off than it is taken a ship let go must be before the pad takes one again, in blocks. */
    private static final double LEFT_MARGIN = 1.0;
    /** Ticks a ship let go may be missing, as after a load, before it is forgotten. */
    private static final int GONE_TICKS = 100;
    /** A carrier faster than this, in blocks a second, has the ship it lets go match its speed. */
    private static final double MATCH_SPEED = 0.5;
    /** Ticks between looks for the parked ship's Helms: one built aboard meanwhile counts too. */
    private static final int HELM_TICKS = 40;

    private final DockedShip docked = new DockedShip(this);
    /** The way in for a pipe at any cradle of the pad this is the first cell of ({@link #fluids}). */
    private final net.neoforged.neoforge.fluids.capability.IFluidHandler pipe = new DockFill.Pipe(this, this::parked);
    private final DockCharge.Port[] cable = DockCharge.Port.of(this, this::parked);
    /** The cell {@link #parked} found holding a ship, or null, and when it looked. */
    @Nullable
    private HangarCradleBlockEntity parkedBy;
    private long parkedLook = Long.MIN_VALUE / 2;
    /** The pad's cells when its pipes were last told of it, on its first cell. */
    private int padShape;
    /** Switched off by hand or by a computer: true on every cell of a pad, and one is enough. */
    private boolean off;
    /** The ship this cell let go, until it has left the pad, and since when it was not found. */
    @Nullable
    private UUID letGo;
    private long missedSince = -1;
    /** The pad's, on its first cell: what it does, and the ship it draws in. Worked out again after a load. */
    private Status status = Status.NOT_ON_SHIP;
    @Nullable
    private UUID drawn;
    /** The ship last turned away, why, and for how many looks in a row. */
    @Nullable
    private UUID refused;
    private Status refusedFor = Status.EMPTY;
    private int refusedLooks;
    /** Ticks in a row the parked ship's pilot has held a key; below 0 until every key was let go once, so the push that brought it in is not one. */
    private int pushTicks = -1;
    private List<BlockPos> helms = List.of();
    private int shown;
    private Goggles seen = Goggles.NONE;
    @Nullable
    private DockFill.Reading fillingSeen;

    /** What the goggles say of a pad; a client hears it of the pad's first cell only. */
    record Goggles(Status status, int held, String name, boolean off, boolean powered, int longSide, int shortSide) {
        static final Goggles NONE = new Goggles(Status.NOT_ON_SHIP, 0, "", false, false, 1, 1);

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("status", status.name());
            tag.putInt("held", held);
            tag.putString("name", name);
            tag.putBoolean("off", off);
            tag.putBoolean("powered", powered);
            tag.putInt("long_side", longSide);
            tag.putInt("short_side", shortSide);
            return tag;
        }

        static Goggles read(CompoundTag tag) {
            Status status;
            try {
                status = Status.valueOf(tag.getString("status"));
            } catch (IllegalArgumentException unknown) {
                status = Status.EMPTY;
            }
            return new Goggles(status, tag.getInt("held"), tag.getString("name"), tag.getBoolean("off"), tag.getBoolean("powered"),
                    tag.getInt("long_side"), tag.getInt("short_side"));
        }

        void lines(List<Component> lines) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "hangar.size", longSide, shortSide);
            String line = "hangar." + status.name().toLowerCase(Locale.ROOT);
            switch (status) {
                case PARKED -> {
                    if (name.isBlank()) {
                        MachineGoggles.say(lines, ChatFormatting.AQUA, held == 1 ? "hangar.parked_unnamed_one" : "hangar.parked_unnamed", held);
                    } else {
                        MachineGoggles.say(lines, ChatFormatting.AQUA, held == 1 ? "hangar.parked_one" : "hangar.parked", name, held);
                    }
                    MachineGoggles.say(lines, ChatFormatting.GRAY, "hangar.lets_go");
                }
                case EMPTY -> MachineGoggles.say(lines, ChatFormatting.GRAY, line);
                case DRAWING, LEAVING -> MachineGoggles.say(lines, ChatFormatting.AQUA, line);
                case OFF -> MachineGoggles.say(lines, ChatFormatting.GOLD, powered ? "hangar.off_by_signal" : "hangar.off");
                default -> MachineGoggles.say(lines, ChatFormatting.GOLD, line);
            }
        }
    }

    public HangarCradleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HANGAR_CRADLE.get(), pos, state);
    }

    @Override
    public DockedShip dockedShip() {
        return docked;
    }

    @Override
    public void dockedChanged(boolean holds) {
        pushTicks = -1;
        helms = List.of();
        status = holds ? Status.PARKED : Status.EMPTY;
        if (holds && !fills()) {
            // A cradle laid since the pad was told to stop has not heard of it.
            docked.fill().setStopped(true);
        }
    }

    /**
     * One and the same for the whole pad, its first cell's: Create adds up what the ends of a pipe take by the object, and two cradles with one
     * each would be counted as two vessels.
     */
    @Override
    public net.neoforged.neoforge.fluids.capability.IFluidHandler fluids() {
        return first().pipe;
    }

    /** Each cradle has its own, as whatever gives power reads what was taken at each. */
    @Override
    public net.neoforged.neoforge.energy.IEnergyStorage energy(@Nullable Direction side) {
        return DockCharge.Port.at(cable, side);
    }

    /** What the pad holds, for each push of a pipe: with nothing parked it looks over the pad once in {@link #LOOK_TICKS}. */
    @Nullable
    private DockedShip parked() {
        if (parkedBy == null || parkedBy.isRemoved() || !parkedBy.docked.isDocked()) {
            long now = level == null ? 0 : level.getGameTime();
            if (now >= parkedLook && now - parkedLook < LOOK_TICKS) {
                return null;
            }
            parkedLook = now;
            parkedBy = holder();
        }
        return parkedBy == null ? null : parkedBy.docked;
    }

    @Nullable
    @Override
    public DockFill.Reading filling() {
        HangarCradleBlockEntity holder = level instanceof ServerLevel ? holder() : null;
        return holder == null ? null : holder.docked.fill().reading((ServerLevel) level);
    }

    @Override
    public boolean fills() {
        return cells(region()).stream().noneMatch(cell -> cell.docked.fill().isStopped());
    }

    @Override
    public void setFills(boolean fills) {
        for (HangarCradleBlockEntity cell : cells(region())) {
            if (cell.docked.fill().setStopped(!fills)) {
                cell.setChanged();
            }
        }
    }

    /** One way for the whole pad: turned round if any cradle of it is. A client is told of it for the pad's first cell. */
    @Override
    public boolean unloads() {
        return level instanceof ServerLevel ? cells(region()).stream().anyMatch(cell -> cell.docked.fill().isOut()) : first().docked.fill().isOut();
    }

    @Override
    public void setUnloads(boolean unloads) {
        for (HangarCradleBlockEntity cell : cells(region())) {
            if (cell.docked.fill().setOut(unloads)) {
                cell.setChanged();
            }
        }
    }

    /** A ship parked in a hangar is cargo: its Helms do not fly the carrier. */
    @Override
    public boolean idlesHelms() {
        return true;
    }

    @Override
    public boolean isHangar() {
        return true;
    }

    @Override
    public java.util.Collection<BlockPos> cells() {
        return region().cells();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        docked.loaded();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        docked.loaded();
    }

    @Override
    public void setRemoved() {
        stopDrawing();
        super.setRemoved();
    }

    // ---- the pad ----

    /** The cradles this one is a pad with, as they stand now, on either side. */
    public Region region() {
        Direction facing = getBlockState().getValue(HangarCradleBlock.FACING);
        return HangarRules.region(worldPosition, facing, Config.HANGAR_MAX_SIDE.get(),
                at -> level != null && level.isLoaded(at) && HangarCradleBlock.joins(facing, level.getBlockState(at)));
    }

    private List<HangarCradleBlockEntity> cells(Region pad) {
        List<HangarCradleBlockEntity> cells = new ArrayList<>(pad.cells().size());
        for (BlockPos at : pad.cells()) {
            if (level != null && level.getBlockEntity(at) instanceof HangarCradleBlockEntity cradle) {
                cells.add(cradle);
            }
        }
        return cells;
    }

    /** The pad's first cell, which knows what it does; this one when it is alone. */
    private HangarCradleBlockEntity first() {
        return level != null && level.getBlockEntity(region().first()) instanceof HangarCradleBlockEntity cradle ? cradle : this;
    }

    /** The cell of the pad that holds a ship, or null. */
    @Nullable
    private HangarCradleBlockEntity holder() {
        return cells(region()).stream().filter(cell -> cell.docked.isDocked()).findFirst().orElse(null);
    }

    /** What the pad does now, or why it takes nothing. */
    public Status padStatus() {
        return first().status;
    }

    public boolean isParked() {
        return holder() != null;
    }

    /** The parked ship's name, or that of the one on its way in; empty for none and for one never named. */
    public String shipName() {
        HangarCradleBlockEntity holder = holder();
        if (holder != null) {
            return holder.docked.name();
        }
        UUID coming = first().drawn;
        return coming != null && level instanceof ServerLevel server && SubLevelContainer.getContainer(server).getSubLevel(coming) instanceof ServerSubLevel ship
                && ship.getName() != null ? ship.getName() : "";
    }

    /** Whether the pad is switched off by hand or by a computer. */
    public boolean isOff() {
        return cells(region()).stream().anyMatch(cell -> cell.off);
    }

    /** Whether a redstone signal at any of its cradles keeps the pad off. */
    public boolean isPowered() {
        return level != null && region().cells().stream().anyMatch(level::hasNeighborSignal);
    }

    /** Switches the pad on or off. Off, it takes nothing and lets a ship on its way in be; a parked one stays until it is let go. */
    public void setOn(boolean on) {
        for (HangarCradleBlockEntity cell : cells(region())) {
            if (cell.off == on) {
                cell.off = !on;
                cell.setChanged();
            }
        }
        first().look();
    }

    /**
     * Lets the parked ship go: it is its own ship again, with the carrier's speed and a push off the pad, and the pad takes none until it has
     * left. LEAVING when it did, EMPTY with none parked, FAILED when its blocks made no ship.
     */
    public Status release() {
        HangarCradleBlockEntity holder = holder();
        if (holder == null || !(level instanceof ServerLevel server)) {
            return Status.EMPTY;
        }
        DockedShip.Released released = holder.docked.release(server);
        holder.pushTicks = -1;
        holder.helms = List.of();
        if (released.ship() != null) {
            holder.letItGo(released.ship().getUniqueId());
            leaves(server, released.ship());
        }
        Status came = released.ship() != null ? Status.LEAVING : released.status() == DockingClampBlockEntity.Status.FAILED ? Status.FAILED : Status.EMPTY;
        first().show(region(), came);
        return came;
    }

    private void letItGo(UUID ship) {
        letGo = ship;
        missedSince = -1;
        setChanged();
    }

    /** {@code ship} leaves with the carrier's speed and the pad's push; its Helms go on with a carrier under way, rather than brake against it. */
    private void leaves(ServerLevel server, ServerSubLevel ship) {
        ServerSubLevel carrier = Ships.shipAt(server, worldPosition);
        if (carrier == null) {
            return;
        }
        HangarDraws.push(server, ship.getUniqueId(), carrier.getUniqueId(), getBlockState().getValue(HangarCradleBlock.FACING));
        if (HangarDraws.speedAt(carrier, ShipHistory.centreOfMass(ship)).length() > MATCH_SPEED) {
            helmsAboard(server, ship).forEach(helm -> helm.matchWith(carrier.getUniqueId()));
        }
    }

    /** This cradle is going, broken or blown off: whatever its pad holds goes free on the next tick, as from a clamp, and is not taken again by what is left. */
    void goes(ServerLevel server, BlockState was) {
        stopDrawing();
        Direction facing = was.getValue(HangarCradleBlock.FACING);
        List<HangarCradleBlockEntity> left = new ArrayList<>();
        for (Direction side : Direction.values()) {
            if (side.getAxis() != facing.getAxis() && server.getBlockEntity(worldPosition.relative(side)) instanceof HangarCradleBlockEntity beside
                    && HangarCradleBlock.joins(facing, beside.getBlockState()) && !left.contains(beside)) {
                left.addAll(beside.cells(beside.region()));
            }
        }
        Consumer<ServerSubLevel> free = ship -> {
            for (HangarCradleBlockEntity cell : left) {
                if (!cell.isRemoved()) {
                    cell.letItGo(ship.getUniqueId());
                }
            }
        };
        docked.releaseAsItGoes(server, free);
        left.forEach(cell -> cell.docked.releaseAsItGoes(server, free));
    }

    // ---- each tick ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, HangarCradleBlockEntity cradle) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (cradle.docked.isDocked()) {
            if (level.getGameTime() % 20 == 0) {
                cradle.docked.forgetMinedCells(server);
            }
            cradle.askedToGo(server);
        }
        if (cradle.drawn != null) {
            cradle.draw(server);
        }
        if (level.getGameTime() % LOOK_TICKS == 0) {
            cradle.look();
        }
    }

    /** The parked ship's pilot holds a flight key long enough: it goes. */
    private void askedToGo(ServerLevel server) {
        if (helms.isEmpty() || server.getGameTime() % HELM_TICKS == 0) {
            helms = docked.blocks().stream().filter(at -> server.getBlockEntity(at) instanceof HelmBlockEntity).toList();
        }
        boolean asked = asks(server, helms);
        if (pushTicks < 0) {
            pushTicks = asked || helms.isEmpty() ? -1 : 0;
            return;
        }
        pushTicks = BayHoldRules.pushTicks(pushTicks, asked);
        if (BayHoldRules.letsGo(pushTicks, Config.HANGAR_LET_GO_TICKS.get())) {
            release();
        }
    }

    private static boolean asks(ServerLevel server, List<BlockPos> helms) {
        return helms.stream().anyMatch(at -> server.getBlockEntity(at) instanceof HelmBlockEntity helm && helm.flyingAsked());
    }

    private static List<HelmBlockEntity> helmsAboard(ServerLevel server, ServerSubLevel ship) {
        List<HelmBlockEntity> out = new ArrayList<>();
        for (BlockEntity entity : Ships.entitiesOf(server, ship)) {
            if (entity instanceof HelmBlockEntity helm) {
                out.add(helm);
            }
        }
        return out;
    }

    /** The pad's look, by its first cell: what it does, and whether a ship over it may be taken. */
    private void look() {
        if (!(level instanceof ServerLevel server) || !mayBeFirst()) {
            stopDrawing();
            padShape = 0;
            return;
        }
        Region pad = region();
        if (!pad.first().equals(worldPosition)) {
            stopDrawing();
            // Once it is first again the pad is new to it, though it may be the very cells it was.
            padShape = 0;
            return;
        }
        if (padShape != pad.cells().hashCode()) {
            padShape = pad.cells().hashCode();
            // A pipe keeps the way in it found: it may be that of a cell that was the first until now.
            pad.cells().forEach(server::invalidateCapabilities);
            if (!fills()) {
                // Joined to a pad that a computer stopped, it is stopped as a whole: a use of any cell then says the same.
                setFills(false);
            }
            if (unloads()) {
                // The same of one that was turned round.
                setUnloads(true);
            }
        }
        ServerSubLevel carrier = Ships.shipAt(server, worldPosition);
        Status now = state(server, pad, carrier);
        if (now != Status.DRAWING) {
            stopDrawing();
        }
        if (now == Status.EMPTY && carrier != null) {
            now = seek(server, pad, carrier);
        }
        show(pad, now);
    }

    /** False when another cradle of the pad comes before it: a look at two or three blocks, so only a pad's first cell walks the pad. */
    private boolean mayBeFirst() {
        Direction facing = getBlockState().getValue(HangarCradleBlock.FACING);
        for (Direction side : Direction.values()) {
            BlockPos before = worldPosition.relative(side);
            if (side.getAxis() != facing.getAxis() && before.compareTo(worldPosition) < 0 && level != null && level.isLoaded(before)
                    && HangarCradleBlock.joins(facing, level.getBlockState(before))) {
                return false;
            }
        }
        return true;
    }

    /** What the pad does, but for the ships over it: EMPTY when it is free to take one. */
    private Status state(ServerLevel server, Region pad, @Nullable ServerSubLevel carrier) {
        if (carrier == null) {
            return Status.NOT_ON_SHIP;
        }
        List<HangarCradleBlockEntity> cells = cells(pad);
        if (cells.stream().anyMatch(cell -> cell.docked.isDocked())) {
            return Status.PARKED;
        }
        if (pad.status() != Status.EMPTY) {
            return pad.status();
        }
        boolean leaving = false;
        for (HangarCradleBlockEntity cell : cells) {
            leaving |= cell.letGo != null && !cell.hasLeft(server, pad, carrier);
        }
        if (cells.stream().anyMatch(cell -> cell.off) || pad.cells().stream().anyMatch(server::hasNeighborSignal)) {
            return Status.OFF;
        }
        return leaving ? Status.LEAVING : drawn != null ? Status.DRAWING : Status.EMPTY;
    }

    /** Whether the ship this cell let go is off the pad, or gone; it is forgotten then. */
    private boolean hasLeft(ServerLevel server, Region pad, ServerSubLevel carrier) {
        if (SubLevelContainer.getContainer(server).getSubLevel(letGo) instanceof ServerSubLevel ship && !ship.isRemoved()) {
            missedSince = -1;
            Visitor visitor = visitor(carrier, ship);
            if (visitor != null && HangarRules.over(pad, visitor, Config.HANGAR_REACH.get(), LEFT_MARGIN)) {
                return false;
            }
        } else {
            long now = server.getGameTime();
            missedSince = missedSince < 0 ? now : missedSince;
            if (now - missedSince < GONE_TICKS) {
                return false;
            }
        }
        letGo = null;
        missedSince = -1;
        setChanged();
        return true;
    }

    /** {@code ship} as the rules see it from {@code carrier}; null while it has no blocks or no mass worked out. */
    @Nullable
    private static Visitor visitor(ServerSubLevel carrier, ServerSubLevel ship) {
        var box = ship.getPlot() == null ? null : ship.getPlot().getBoundingBox();
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (box == null || ship.getMassTracker() == null || body == null || !body.isValid()) {
            return null;
        }
        BlockPos min = new BlockPos(box.minX(), box.minY(), box.minZ()), max = new BlockPos(box.maxX(), box.maxY(), box.maxZ());
        Vec3 middle = new Vec3((min.getX() + max.getX() + 1) / 2.0, (min.getY() + max.getY() + 1) / 2.0, (min.getZ() + max.getZ() + 1) / 2.0);
        Vector3d speed = body.getLinearVelocity(new Vector3d());
        Vec3 past = HangarDraws.speedAt(carrier, ShipHistory.centreOfMass(ship)).subtract(speed.x, speed.y, speed.z);
        double spin = HangarDraws.spinOf(carrier).sub(body.getAngularVelocity(new Vector3d())).length();
        return new Visitor(min, max, carrier.logicalPose().transformPositionInverse(ship.logicalPose().transformPosition(middle)), HangarDraws.lies(carrier, ship),
                past.length() + spin * longest(min, max) / 2);
    }

    private static double longest(BlockPos min, BlockPos max) {
        BlockPos size = max.subtract(min).offset(1, 1, 1);
        return Math.max(size.getX(), Math.max(size.getY(), size.getZ()));
    }

    /** Looks for a ship over the pad, and starts drawing in the first that may be taken. */
    private Status seek(ServerLevel server, Region pad, ServerSubLevel carrier) {
        // A carrier that is itself on its way into a hangar waits until it is parked.
        if (HangarDraws.isDrawn(server, carrier.getUniqueId())) {
            return Status.EMPTY;
        }
        Status why = Status.EMPTY;
        ServerSubLevel turnedAway = null;
        for (ServerSubLevel ship : List.copyOf(SubLevelContainer.getContainer(server).getAllSubLevels())) {
            if (ship == carrier || ship.isRemoved() || com.voidreclaimer.link.ShipWrites.isRock(ship.getName()) || HangarDraws.isDrawn(server, ship.getUniqueId())) {
                continue;
            }
            Visitor visitor = visitor(carrier, ship);
            if (visitor == null) {
                continue;
            }
            HangarRules.Verdict verdict = HangarRules.judge(pad, visitor,
                    new HangarRules.Limits(Config.HANGAR_REACH.get(), Config.HANGAR_CAPTURE_SPEED.get(), Config.HANGAR_ALIGN_DEGREES.get()));
            if (verdict.status() == Status.EMPTY) {
                continue;
            }
            Status judged = StationAssembly.isStation(ship) ? Status.STATION : verdict.status();
            if (judged == Status.DRAWING) {
                if (helmsAboard(server, ship).stream().anyMatch(HelmBlockEntity::flyingAsked)) {
                    // Its pilot is flying it: it has not come to rest here yet, and may only be passing.
                    continue;
                }
                judged = held(server, ship) ? Status.HELD
                        : DockedShip.hasRoom(server, ship, verdict.berth().from(), verdict.berth().to(), verdict.berth().turns()) ? Status.DRAWING : Status.BLOCKED;
            }
            if (judged == Status.DRAWING) {
                forgetRefusal();
                drawn = ship.getUniqueId();
                HangarDraws.start(server, drawn, new HangarDraws.Draw(this, carrier.getUniqueId(), verdict.berth(), pad.facing(),
                        longest(visitor.min(), visitor.max()), server.getGameTime()));
                tell(server, ship, Status.DRAWING);
                return Status.DRAWING;
            }
            if (turnedAway == null) {
                turnedAway = ship;
                why = judged;
            }
        }
        refuse(server, turnedAway, why);
        return why;
    }

    /** Whether something else holds {@code ship}, or it holds something that would not come along: a clamp, a tug, a bay, a rope, a joint. */
    private static boolean held(ServerLevel server, ServerSubLevel ship) {
        JoinedHulls joined = JoinedHulls.of(server, ship);
        return joined.hulls().size() > 1 || !joined.ties().isEmpty() || Jumps.joined(server, ship);
    }

    /** Tells the pilot of {@code ship} why it is turned away, once it has been for the same reason for a few looks. */
    private void refuse(ServerLevel server, @Nullable ServerSubLevel ship, Status why) {
        if (ship == null) {
            forgetRefusal();
            return;
        }
        if (!ship.getUniqueId().equals(refused) || refusedFor != why) {
            refused = ship.getUniqueId();
            refusedFor = why;
            refusedLooks = 0;
        }
        if (++refusedLooks == TELL_LOOKS) {
            tell(server, ship, why);
        }
    }

    private void forgetRefusal() {
        refused = null;
        refusedFor = Status.EMPTY;
        refusedLooks = 0;
    }

    /** Says {@code what} to whoever sits at a Helm of {@code ship}. */
    private static void tell(ServerLevel server, ServerSubLevel ship, Status what) {
        helmsAboard(server, ship).forEach(helm -> tell(helm, what));
    }

    private static void tell(HelmBlockEntity helm, Status what) {
        Player pilot = helm.pilot();
        if (pilot != null) {
            pilot.displayClientMessage(Component.translatable("message.void_reclaimer.hangar.pilot." + what.name().toLowerCase(Locale.ROOT))
                    .withStyle(what.refuses() ? ChatFormatting.YELLOW : ChatFormatting.AQUA), true);
        }
    }

    /** A tick of drawing a ship in: docks it once it lies in its berth, and lets it be when its pilot flies on or it does not get there. */
    private void draw(ServerLevel server) {
        HangarDraws.Draw draw = HangarDraws.of(server, drawn);
        ServerSubLevel carrier = Ships.shipAt(server, worldPosition);
        if (draw == null || draw.cradle != this || carrier == null || !carrier.getUniqueId().equals(draw.carrier)
                || !(SubLevelContainer.getContainer(server).getSubLevel(drawn) instanceof ServerSubLevel ship) || ship.isRemoved()) {
            stopDrawing();
            return;
        }
        draw.pushTicks = BayHoldRules.pushTicks(draw.pushTicks, helmsAboard(server, ship).stream().anyMatch(HelmBlockEntity::flyingAsked));
        if (BayHoldRules.letsGo(draw.pushTicks, Config.HANGAR_LET_GO_TICKS.get())) {
            giveUp(drawn);
            return;
        }
        if (draw.arrived()) {
            stopDrawing();
            DockingClampBlockEntity.Status took = docked.take(server, carrier, ship, draw.berth.from(), draw.berth.to(), draw.berth.turns());
            if (took == DockingClampBlockEntity.Status.DOCKED) {
                show(region(), Status.PARKED);
                docked.blocks().forEach(at -> {
                    if (server.getBlockEntity(at) instanceof HelmBlockEntity helm) {
                        tell(helm, Status.PARKED);
                    }
                });
            } else {
                tell(server, ship, Status.BLOCKED);
                giveUp(ship.getUniqueId());
            }
        } else if (server.getGameTime() - draw.since > DRAW_TICKS) {
            tell(server, ship, Status.BLOCKED);
            giveUp(drawn);
        }
    }

    /** The ship is not drawn in after all, and not again until it has left the pad. */
    private void giveUp(UUID ship) {
        stopDrawing();
        letItGo(ship);
        show(region(), Status.LEAVING);
    }

    private void stopDrawing() {
        if (drawn != null && level != null) {
            HangarDraws.stop(level, drawn, this);
        }
        drawn = null;
    }

    /** The pad's first cell tells the rest, the comparators beside them and the clients what the pad does. */
    private void show(Region pad, Status now) {
        status = now;
        if (level == null) {
            return;
        }
        HangarCradleBlock.Light light = switch (now) {
            case PARKED -> HangarCradleBlock.Light.PARKED;
            case DRAWING, LEAVING -> HangarCradleBlock.Light.MOVING;
            case OFF, NOT_ON_SHIP, UNEVEN, OVERSIZE -> HangarCradleBlock.Light.OFF;
            default -> HangarCradleBlock.Light.EMPTY;
        };
        for (BlockPos at : pad.cells()) {
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof HangarCradleBlock && state.getValue(HangarCradleBlock.LIGHT) != light) {
                level.setBlock(at, state.setValue(HangarCradleBlock.LIGHT, light), Block.UPDATE_ALL);
            }
        }
        int says = 31 * goggles(pad).hashCode() + MachineGoggles.shown(lines -> fillingLines(pad, lines));
        if (says != shown) {
            shown = says;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ---- the goggles ----

    private Goggles goggles(Region pad) {
        List<HangarCradleBlockEntity> cells = cells(pad);
        DockedShip parked = cells.stream().map(cell -> cell.docked).filter(DockedShip::isDocked).findFirst().orElse(null);
        return new Goggles(status, parked == null ? 0 : parked.size(), parked == null ? "" : parked.name(), cells.stream().anyMatch(cell -> cell.off),
                level != null && pad.cells().stream().anyMatch(level::hasNeighborSignal), pad.longSide(), pad.shortSide());
    }

    /** What goes across into the parked ship, as the goggles last worked it out; null with none parked. */
    @Nullable
    private DockFill.Reading filling(Region pad) {
        HangarCradleBlockEntity holder = level instanceof ServerLevel ? cells(pad).stream().filter(cell -> cell.docked.isDocked()).findFirst().orElse(null) : null;
        return holder == null ? null : holder.docked.fill().said((ServerLevel) level);
    }

    private void outLine(List<Component> lines) {
        if (unloads()) {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "dock_fill.out");
        }
    }

    private void fillingLines(Region pad, List<Component> lines) {
        outLine(lines);
        DockFill.Reading filling = filling(pad);
        if (filling != null) {
            filling.lines(lines);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** What the pad does: on the server as it is, on a client as its first cell was told. */
    @Override
    public void addMachineLines(List<Component> lines) {
        HangarCradleBlockEntity first = first();
        if (level instanceof ServerLevel) {
            Region pad = region();
            first.goggles(pad).lines(lines);
            fillingLines(pad, lines);
        } else {
            first.seen.lines(lines);
            outLine(lines);
            if (first.fillingSeen != null) {
                first.fillingSeen.lines(lines);
            }
        }
    }

    /** The client gets what the goggles show, not the parked blocks or the ship's data. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("goggles", (level instanceof ServerLevel ? goggles(region()) : seen).save());
        tag.putBoolean(DockedShip.OUT, unloads());
        DockFill.Reading filling = level instanceof ServerLevel ? filling(region()) : fillingSeen;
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
        off = tag.getBoolean("off");
        letGo = tag.hasUUID("let_go") ? tag.getUUID("let_go") : null;
        if (tag.contains("goggles")) {
            seen = Goggles.read(tag.getCompound("goggles"));
            fillingSeen = tag.contains("filling") ? DockFill.Reading.read(tag.getCompound("filling"), registries) : null;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        docked.save(tag);
        tag.putBoolean("off", off);
        if (letGo != null) {
            tag.putUUID("let_go", letGo);
        }
    }
}
