package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.RepairBayEvent;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipCatchUp;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A Repair Bay's state: whether its frame is formed, the box it closes, and why not. It looks again when it loads, when a frame or bay
 * block near it is placed or broken ({@link RepairBays#changed}), and every {@link #UNLOADED_LOOK} ticks while part of its frame is
 * not loaded; then it keeps what it was. Built aboard a vessel it does not form (the default of n1218k-q-bay-on-ship).
 * Formed, it holds still the one vessel wholly inside its box ({@link BayHoldRules}, {@link BayHolds}; crash plan PR 7), until its flyer
 * thrusts or its work is done: the bay puts back its ghosts and mends its cracks ({@link BayWork}; crash plan PR 8), paid from the storage
 * round the bay block and its own Forge Energy ({@link BayEnergy}).
 * Taking hold of a vessel takes its copy, or marks what broke off it from the copy as ghosts ({@link BayCopies}; PR 9).
 * A client is sent its box, what it shows and the held vessel's name ({@link #getUpdateTag}) whenever they change, for the formed frame's
 * outline and the screen (crash plan PR 11, bay-look); its screen is {@link RepairBayMenu}. A vessel repaired gets its copy taken again. A
 * computer lets the held vessel go ({@link #stop}) or takes hold of the one inside again ({@link #start}); each hold taken, let go and
 * done is told ({@link RepairBayEvent}; crash plan PR 10).
 */
public class RepairBayBlockEntity extends BlockEntity implements net.minecraft.world.MenuProvider {
    /** Ticks between looks while part of the frame is not loaded. */
    static final int UNLOADED_LOOK = 40;

    /** What the bay found last. */
    public enum Status {
        FORMED,
        /** A gap in the frame, or no box round the bay at all. */
        OPEN,
        TOO_SMALL,
        TOO_BIG,
        /** Part of the frame is not loaded: the bay keeps what it was. */
        UNLOADED,
        /** Built aboard a vessel: not in v1. */
        ON_SHIP,
        /** Formed, holding the one vessel wholly inside still. */
        HOLDING,
        /** Formed, with two or more vessels wholly inside: it holds none. */
        CROWDED,
        /** Formed, the one vessel inside let go: it is not held again until it has left the box. */
        LET_GO,
        /** Holding a vessel and repairing it. */
        WORKING,
        /** Holding a vessel with work left the bay can't pay for: {@link #lack} or {@link #energyShort} says what. */
        SHORT,
        /** Formed, the one vessel inside repaired and let go: it is not held again until it has left the box. */
        DONE
    }

    private boolean formed;
    @Nullable
    private BayShape.Box box;
    private Status status = Status.OPEN;
    /** Where the gap is, or the cell not loaded, when known. Not saved: each load looks again. */
    @Nullable
    private BlockPos at;
    private boolean lookAgain = true;
    /** What the hold does now, judged each tick while formed (not saved: a bay that loads judges again). */
    private BayHoldRules.Kind hold = BayHoldRules.Kind.EMPTY;
    /** The vessel held, and its name ("" for none), or null. */
    @Nullable
    private UUID held;
    private String heldName = "";
    /** On a client, what the work lacks as its server's copy last sent it ({@link #LACK}); the server reads its work instead. */
    private java.util.Optional<com.voidreclaimer.helper.RepairWork.Lack> shownLack = java.util.Optional.empty();
    /** The vessels let go that are still inside: not held again until they have left the box. Saved with the block (bay-save-done). */
    private Set<UUID> letGo = new HashSet<>();
    /** What the last hold taken did with the vessel's copy (bay-copy), for {@code debug bay}; not saved. */
    @Nullable
    private BayCopies.Outcome copied;
    /** The names of the vessels wholly inside at the last judging, for {@code debug bay}. */
    private List<String> inside = List.of();
    /** What a client was last sent ({@link #shown}), so an update goes out only when it changes. Not saved. */
    @Nullable
    private String sent;
    /** Their ids, in the same order. */
    private List<UUID> insideIds = List.of();
    /** The vessels themselves, in the same order. */
    private List<ServerSubLevel> insideShips = List.of();
    /** The vessels inside too fast to take at the last look, with their speeds, for {@code debug bay} and {@link #statusLine}. */
    private List<String> tooFast = List.of();
    /** The vessel held, as Sable has it this tick, or null. */
    @Nullable
    private ServerSubLevel heldShip;
    /** The vessels let go because their work was done, while they are still inside. Saved with the block (bay-save-done). */
    private Set<UUID> done = new HashSet<>();
    /** {@link #letGo} and {@link #done} as last marked for saving, to mark the chunk again only when they change. */
    private int keptHash;
    private final BayEnergy energy = new BayEnergy(this);
    private final BayWork work = new BayWork();
    /** Whether the done look of this hold has marked blocks the copy owed already: it marks at most once a hold (review, 2026-12-19). */
    private boolean remarked;
    /**
     * What the bay told it lacked ({@link #shortKey}) since it last worked {@link #SHORT_QUIET} ticks without going short, all of them, so
     * two wants that take turns (dust, then energy, then dust) are each told once; emptied when the vessel it was told for is no longer held.
     */
    private final Set<String> toldShort = new HashSet<>();
    /** The vessel {@link #toldShort} was told for. */
    @javax.annotation.Nullable
    private UUID toldFor;
    /** The game time the bay was last short, for {@link #SHORT_QUIET}. */
    private long lastShort;
    /**
     * Ticks of work without going short before the same want is told again: a bay on a trickle of power goes short after every block, and
     * a script waiting on the event wants to hear it once.
     */
    static final int SHORT_QUIET = 20;

    public RepairBayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REPAIR_BAY.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RepairBayBlockEntity bay) {
        if (bay.lookAgain || (bay.status == Status.UNLOADED && level.getGameTime() % UNLOADED_LOOK == 0)) {
            bay.recheck();
        }
        if (level instanceof ServerLevel server) {
            if (bay.status == Status.FORMED && bay.box != null) {
                bay.judgeHold(server);
                if (bay.held != null && bay.heldShip != null && bay.work.tick(server, bay, bay.heldShip)) {
                    bay.workDone(server);
                }
            } else if (bay.status == Status.UNLOADED && bay.formed && bay.box != null) {
                // Part of its frame not loaded: the bay stays formed as it was, so it keeps the vessel it holds (held still each physics
                // step by BayHolds) and the ones it let go, and does no work until it sees its whole frame again (bay-unloaded-hold).
                // A vessel gone meanwhile is let go, lost, at its next look.
            } else {
                bay.endHold(true);
            }
            if (bay.held == null) {
                bay.work.release();
            }
            bay.tellShort(server);
            bay.sendIfChanged(server, pos, state);
            // The vessels let go and done are saved with the block: its chunk is marked for saving when they change.
            int kept = bay.letGo.hashCode() * 31 + bay.done.hashCode();
            if (kept != bay.keptHash) {
                bay.keptHash = kept;
                bay.setChanged();
            }
        }
    }

    /** Sends the client an update when its box, what it shows or the held vessel's name changed since the last one. */
    private void sendIfChanged(ServerLevel server, BlockPos pos, BlockState state) {
        String now = shown();
        if (!now.equals(sent)) {
            sent = now;
            server.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    /** What the bay lacks while {@link Status#SHORT}, in one string to tell a change by ({@code energy:<FE>}, {@code dust:<kind>}, {@code item:<id>}); "" otherwise. */
    private String shortKey() {
        if (status() != Status.SHORT) {
            return "";
        }
        int fe = energyShort();
        return fe > 0 ? "energy:" + fe : lack().map(com.voidreclaimer.helper.RepairWork.Lack::synced).orElse("");
    }

    /** Tells {@link RepairBayEvent.WentShort} as the bay goes short of something it has not told since it last worked a while unshort. */
    private void tellShort(ServerLevel server) {
        String now = shortKey();
        long time = server.getGameTime();
        if (held == null || !held.equals(toldFor)) {
            toldShort.clear();
            toldFor = held;
        }
        if (now.isEmpty()) {
            if (time - lastShort >= SHORT_QUIET) {
                toldShort.clear();
            }
            return;
        }
        lastShort = time;
        if (held == null || !toldShort.add(now)) {
            return;
        }
        int fe = energyShort();
        java.util.Optional<com.voidreclaimer.helper.RepairWork.Lack> lack = fe > 0 ? java.util.Optional.empty() : lack();
        NeoForge.EVENT_BUS.post(new RepairBayEvent.WentShort(server, worldPosition, held, heldName,
                lack.filter(com.voidreclaimer.helper.RepairWork.Lack::dust).map(com.voidreclaimer.helper.RepairWork.Lack::id).orElse(null),
                lack.filter(l -> !l.dust()).map(com.voidreclaimer.helper.RepairWork.Lack::id).orElse(null), fe));
    }

    /** What a client is shown, in one string to tell a change by: the box, the status and the held vessel's name. */
    private String shown() {
        return (box == null ? "-" : box.min().asLong() + ":" + box.max().asLong()) + "/" + status().name() + "/" + heldName + "/"
                + work.lack().map(com.voidreclaimer.helper.RepairWork.Lack::synced).orElse("");
    }

    /**
     * The work on the held vessel is done: its copy is taken again, so a vessel that came in damaged has one now (bay-copy); one whose copy
     * still owed blocks has them marked as ghosts instead and stays held for them. Otherwise the bay says it is done and lets it go.
     */
    private void workDone(ServerLevel server) {
        UUID repaired = held;
        ServerSubLevel ship = heldShip;
        // Marks at most once a hold: a mark the next look drops as cut off would otherwise be made again at every done look, for ever.
        copied = BayCopies.taken(server, ship, !remarked);
        if (copied.kind() == BayCopies.Kind.MARKED && copied.blocks() > 0) {
            remarked = true;
            return;
        }
        String name = heldName;
        int putBack = work.filled();
        int mended = work.mended();
        done.add(repaired);
        releaseEverywhere(server, ship, RepairBayEvent.LetGo.Reason.DONE);
        // Told once the bay has let go: a listener reads it done, and a stop() from one finds nothing held.
        NeoForge.EVENT_BUS.post(new RepairBayEvent.Done(server, worldPosition, repaired, name, putBack, mended));
        NeoForge.EVENT_BUS.post(new RepairBayEvent.LetGo(server, worldPosition, repaired, name, RepairBayEvent.LetGo.Reason.DONE));
    }

    /** Lets {@code ship} go, and every other bay it is wholly inside too, as on thrust (BayHolds), or one round this would take it next tick. */
    private void letGoEverywhere(ServerLevel server, ServerSubLevel ship, RepairBayEvent.LetGo.Reason reason) {
        String name = heldName;
        if (releaseEverywhere(server, ship, reason)) {
            NeoForge.EVENT_BUS.post(new RepairBayEvent.LetGo(server, worldPosition, ship.getUniqueId(), name, reason));
        }
    }

    /** Lets {@code ship} go here and in every other bay it is wholly inside, telling nothing yet; whether this bay held it. */
    private boolean releaseEverywhere(ServerLevel server, ServerSubLevel ship, RepairBayEvent.LetGo.Reason reason) {
        boolean was = release(ship.getUniqueId());
        for (RepairBayBlockEntity other : RepairBays.loaded(server)) {
            if (other != this) {
                other.letGoIfInside(ship, reason);
            }
        }
        return was;
    }

    /**
     * A computer's {@code stop()}, and the Let go button of the bay's screen ({@link RepairBayMenu#LET_GO}): lets the held vessel go, and it is not held again until it has left the box (or {@link #start}). False
     * when the bay holds nothing.
     */
    public boolean stop() {
        if (held == null || heldShip == null || !(level instanceof ServerLevel server)) {
            return false;
        }
        letGoEverywhere(server, heldShip, RepairBayEvent.LetGo.Reason.COMPUTER);
        return true;
    }

    /**
     * Whether a computer's {@code start()} finds the one vessel inside let go and moving faster than {@code repairBay.captureSpeed}: it
     * stays let go, as the bay takes no vessel that fast (bay-capture-speed).
     */
    public boolean tooFastToStart() {
        if (!(level instanceof ServerLevel server) || status != Status.FORMED || box == null || held != null) {
            return false;
        }
        judgeHold(server);
        return held == null && insideIds.size() == 1 && letGo.contains(insideIds.get(0)) && !insideShips.get(0).isRemoved()
                && speedOf(insideShips.get(0), Ships.shipAt(server, worldPosition)) > Config.REPAIR_BAY_CAPTURE_SPEED.get();
    }

    /**
     * A computer's {@code start()}: the one vessel wholly inside, let go and not yet gone out, is held again now, its work counted afresh (a
     * vessel repaired already stays held, as one that came in whole).
     * False, and it stays let go, while its pilot (or with nobody seated a Helm script) thrusts: the hold would let it go again at once.
     * It also stays let go while it moves faster than {@code repairBay.captureSpeed} ({@link #tooFastToStart}).
     * True otherwise, whatever the bay does: {@link #status} says that (holding, crowded, an empty box, or not formed).
     */
    public boolean start() {
        if (!(level instanceof ServerLevel server) || status != Status.FORMED || box == null || held != null) {
            return true;
        }
        // Who is inside, looked at afresh before the let-go mark goes: one come in since the last tick makes it crowded, and the first
        // stays let go (the mark kept, this takes nothing).
        judgeHold(server);
        if (held != null || insideIds.size() != 1) {
            return true;
        }
        UUID one = insideIds.get(0);
        if (!letGo.contains(one) || insideShips.get(0).isRemoved()) {
            return true;
        }
        if (BayHolds.flyerAsks(server, insideShips.get(0))) {
            return false;
        }
        if (speedOf(insideShips.get(0), Ships.shipAt(server, worldPosition)) > Config.REPAIR_BAY_CAPTURE_SPEED.get()) {
            // Faster than the bay takes: it stays let go (taken off the list it would be judged too fast, neither held nor let go).
            return true;
        }
        letGo.remove(one);
        done.remove(one);
        // Out of the tick: the last hold's work would read on until the next one starts it afresh.
        work.restart();
        judgeHold(server);
        return true;
    }

    /** Which vessel the bay holds this tick: the one wholly inside, unless it was let go and has not left, or others are inside too. */
    private void judgeHold(ServerLevel server) {
        AABB room = BayHoldRules.box(box);
        ServerSubLevel carrier = Ships.shipAt(server, worldPosition);
        UUID own = carrier == null ? null : carrier.getUniqueId();
        List<UUID> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<ServerSubLevel> ships = new ArrayList<>();
        Set<UUID> fast = new HashSet<>();
        List<String> fastNow = new ArrayList<>();
        double most = Config.REPAIR_BAY_CAPTURE_SPEED.get();
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(server, new BoundingBox3d(BayRoom.worldBounds(room, BayRoom.toWorld(carrier))))) {
            if (!(access instanceof ServerSubLevel ship) || ship.isRemoved() || ship.getUniqueId().equals(own)) {
                continue;
            }
            // Held by another bay round it (one bay inside another, or two boxes that overlap): the first holder keeps it, or the two
            // would take it from each other every tick and its flyer's thrust would never count up to the grace.
            RepairBayBlockEntity holder = BayHolds.holder(server, ship.getUniqueId());
            if (holder != null && holder != this && !holder.isRemoved()) {
                continue;
            }
            if (BayHoldRules.inside(room, BayRoom.hull(ship, carrier))) {
                ids.add(ship.getUniqueId());
                names.add(ship.getName() == null ? "" : ship.getName());
                ships.add(ship);
                // One held already is held still; a new one is taken only once it is slow (bay-capture-speed), so the bay is no free brake.
                double speed = speedOf(ship, carrier);
                if (!ship.getUniqueId().equals(held) && !BayHoldRules.slowEnough(speed, most)) {
                    fast.add(ship.getUniqueId());
                    fastNow.add(String.format(java.util.Locale.ROOT, "%s at %.1f blocks a second", ship.getName() == null ? "an unnamed vessel" : ship.getName(), speed));
                }
            }
        }
        tooFast = List.copyOf(fastNow);
        BayHoldRules.Verdict verdict = BayHoldRules.judge(ids, letGo, fast);
        Set<UUID> stillLetGo = new HashSet<>(verdict.letGo());
        // A vessel let go that Sable has not loaded yet (its chunk loads after the bay's frame, or is queued for the next tick) is kept
        // let go, or a bay loading before the vessel it repaired would forget it and take it again (bay-save-done).
        for (UUID id : letGo) {
            if (!stillLetGo.contains(id) && notLoadedYet(server, id)) {
                stillLetGo.add(id);
            }
        }
        letGo = stillLetGo;
        UUID was = held;
        String wasName = heldName;
        if (was != null && !was.equals(verdict.held())) {
            BayHolds.letGo(server, was, this);
        }
        boolean taken = false;
        if (verdict.held() != null) {
            BayHolds.take(server, ships.get(ids.indexOf(verdict.held())), this, carrier);
            if (!verdict.held().equals(was)) {
                // Taken hold of just now: its copy is taken, or what broke off it is marked from the copy (bay-copy).
                copied = BayCopies.taken(server, ships.get(ids.indexOf(verdict.held())));
                taken = true;
                remarked = false;
            }
        }
        held = verdict.held();
        heldName = held == null ? "" : names.get(ids.indexOf(held));
        heldShip = held == null ? null : ships.get(ids.indexOf(held));
        hold = verdict.kind();
        inside = List.copyOf(names);
        insideIds = List.copyOf(ids);
        insideShips = List.copyOf(ships);
        done.retainAll(letGo);
        if (was != null && !was.equals(held)) {
            NeoForge.EVENT_BUS.post(new RepairBayEvent.LetGo(server, worldPosition, was, wasName, RepairBayEvent.LetGo.Reason.LOST));
        }
        if (taken) {
            NeoForge.EVENT_BUS.post(new RepairBayEvent.Taken(server, worldPosition, held, heldName));
        }
    }

    /**
     * A vessel's speed in blocks a second, as Sable's body has it; 0 with no body. Aboard a ship ({@code carrier} not null) it is the speed
     * against the carrier at the vessel's centre, the carrier's own and its turning's share there taken away (bay-on-ship-hold), so a bay
     * on a flying carrier takes a vessel that keeps pace with it.
     */
    static double speedOf(ServerSubLevel ship, @Nullable ServerSubLevel carrier) {
        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            return 0;
        }
        org.joml.Vector3d speed = body.getLinearVelocity(new org.joml.Vector3d());
        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle under = carrier == null || carrier.isRemoved() ? null
                : dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(carrier);
        if (under != null && under.isValid()) {
            org.joml.Vector3d arm = new org.joml.Vector3d(ship.logicalPose().position()).sub(carrier.logicalPose().position());
            org.joml.Vector3d there = under.getAngularVelocity(new org.joml.Vector3d()).cross(arm).add(under.getLinearVelocity(new org.joml.Vector3d()));
            speed.sub(there);
        }
        return speed.length();
    }

    /** The vessels wholly inside at the last look that were too fast to take, each with its speed ({@code debug bay}). */
    public List<String> tooFast() {
        return tooFast;
    }

    /** Holds nothing, forgets the vessels let go: the frame opened ({@code tell}: a {@link RepairBayEvent.LetGo} is told), or the bay is gone. */
    private void endHold(boolean tell) {
        UUID ended = held;
        String endedName = heldName;
        if (held != null && level != null) {
            BayHolds.letGo(level, held, this);
        }
        held = null;
        heldName = "";
        heldShip = null;
        hold = BayHoldRules.Kind.EMPTY;
        letGo = new HashSet<>();
        inside = List.of();
        insideIds = List.of();
        insideShips = List.of();
        tooFast = List.of();
        done = new HashSet<>();
        // Told once the hold has ended, as every other let-go.
        if (ended != null && tell && level instanceof ServerLevel server) {
            NeoForge.EVENT_BUS.post(new RepairBayEvent.LetGo(server, worldPosition, ended, endedName, RepairBayEvent.LetGo.Reason.LOST));
        }
    }

    /**
     * Lets {@code ship} go now, for {@code reason}; it is not held again until it has left the box. Its flyer's thrust lets go this way
     * ({@link BayHolds}), the bay's work being done (crash plan PR 8, bay-work) and a computer's {@link #stop}.
     */
    public void letGo(UUID ship, RepairBayEvent.LetGo.Reason reason) {
        String named = heldName;
        if (release(ship) && level instanceof ServerLevel server) {
            // Told once the bay has let go: a listener reads its new status, and a stop() from one finds nothing held.
            NeoForge.EVENT_BUS.post(new RepairBayEvent.LetGo(server, worldPosition, ship, named, reason));
        }
    }

    /** Lets {@code ship} go, telling nothing; whether the bay held it. It is not held again until it has left the box. */
    private boolean release(UUID ship) {
        letGo.add(ship);
        if (!ship.equals(held)) {
            return false;
        }
        if (level != null) {
            BayHolds.letGo(level, ship, this);
        }
        held = null;
        heldName = "";
        heldShip = null;
        hold = BayHoldRules.Kind.LET_GO;
        return true;
    }

    /**
     * Another bay let {@code ship} go by its flyer's thrust: if its hull is wholly inside this bay's formed box too (read in this bay's
     * frame, a carrier's plot for a bay aboard one), this bay lets it go as well, so it does not take it the next tick ({@link BayHolds}).
     */
    void letGoIfInside(ServerSubLevel ship, RepairBayEvent.LetGo.Reason reason) {
        if (formed && box != null && level instanceof ServerLevel server && !ship.isRemoved()
                && BayHoldRules.inside(BayHoldRules.box(box), BayRoom.hull(ship, Ships.shipAt(server, worldPosition)))) {
            letGo(ship.getUniqueId(), reason);
        }
    }

    /**
     * Whether this bay would take hold of {@code ship} at its next judgement, as saved: formed, {@code ship} not its own carrier, wholly
     * inside its box and not let go ({@link BayHolds#heldOrKept}). Its speed and any other vessel inside are left out: the catch-up only
     * needs to know a bay may keep it, and staying where it woke is the safe side.
     */
    public boolean wouldHold(ServerLevel server, ServerSubLevel ship) {
        if (isRemoved() || !formed || box == null || letGo.contains(ship.getUniqueId())) {
            return false;
        }
        ServerSubLevel carrier = Ships.shipAt(server, worldPosition);
        if (carrier != null && carrier.getUniqueId().equals(ship.getUniqueId())) {
            return false;
        }
        return BayHoldRules.inside(BayHoldRules.box(box), BayRoom.hull(ship, carrier));
    }

    /** The vessel held now, or null. */
    @Nullable
    public UUID held() {
        return held;
    }

    /** The held vessel's name, "" for none or an unnamed one. */
    public String heldName() {
        return heldName;
    }

    /** The bay's Forge Energy: its buffer, filled from any side, and the batteries touching it. */
    public BayEnergy energy() {
        return energy;
    }

    /** What the held vessel's work lacks, while {@link Status#SHORT} for an item or dust; none otherwise. */
    public java.util.Optional<com.voidreclaimer.helper.RepairWork.Lack> lack() {
        return work.lack();
    }

    /** What the work lacks as a client's copy of the bay was last sent it; on the server, {@link #lack}. */
    public java.util.Optional<com.voidreclaimer.helper.RepairWork.Lack> shownLack() {
        return level != null && level.isClientSide ? shownLack : work.lack();
    }

    /** The Forge Energy a block costs, while {@link Status#SHORT} of energy; 0 otherwise. */
    public int energyShort() {
        return work.energyShort();
    }

    /** Blocks mended a stage, and ghosts put back, on the vessel worked last (since it was held). */
    public int mended() {
        return work.mended();
    }

    public int filled() {
        return work.filled();
    }

    /** What was left on that vessel at the last look at whether it is done; -1 before one. */
    public int left() {
        return work.left();
    }

    /** How often this hold the bay counted what is left to see whether it is done (bay-idle-census): for tests and readouts. */
    public int doneLooks() {
        return work.looks();
    }

    /** Places the bay could not work and leaves a while (a mod refused it, a player stood there). */
    public int skipped() {
        return work.skipped();
    }

    /** The Forge Energy a block costs this bay, for its size ({@link BayWorkRules#fePerBlock}). */
    public int fePerBlock() {
        return BayWorkRules.fePerBlock(Config.REPAIR_BAY_FE_PER_BLOCK.get(), box == null ? 0 : box.longestSide());
    }

    /**
     * The work left on the held vessel, or null when the bay holds none: its worn blocks from a look at most a second old, as the Helm's
     * readout has them ({@link com.voidreclaimer.blockwear.WearCensus#READOUT_TICKS}), so a script asking every tick walks the vessel once
     * a second.
     */
    @Nullable
    public com.voidreclaimer.helper.RepairWork.Count leftNow() {
        return held != null && heldShip != null && level instanceof ServerLevel server && !heldShip.isRemoved()
                ? com.voidreclaimer.helper.RepairWork.count(server, heldShip, com.voidreclaimer.blockwear.WearCensus.READOUT_TICKS,
                        BayWork.leftOut(server, box, Ships.shipAt(server, worldPosition), heldShip)) : null;
    }

    /**
     * What the rest of the work on the held vessel wants, against the storage beside the bay ({@link com.voidreclaimer.helper.RepairWork#bill}),
     * or null when the bay holds none; reads only (`debug bay bill`).
     */
    @Nullable
    public com.voidreclaimer.helper.RepairWork.Bill bill() {
        return held != null && heldShip != null && level instanceof ServerLevel server && !heldShip.isRemoved()
                ? com.voidreclaimer.helper.RepairWork.bill(server, worldPosition, heldShip,
                        BayWork.leftOut(server, box, Ships.shipAt(server, worldPosition), heldShip)) : null;
    }

    /** What the last hold this bay took did with the vessel's copy, or null (none taken since it loaded). */
    @Nullable
    public BayCopies.Outcome copied() {
        return copied;
    }

    /** The names of the vessels wholly inside at the last look ("" for an unnamed one). */
    public List<String> inside() {
        return inside;
    }

    /** Look at the frame again on the next tick. */
    void lookAgain() {
        lookAgain = true;
    }

    /** Looks at the frame now. */
    public void recheck() {
        lookAgain = false;
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean wasFormed = formed;
        BayShape.Box wasBox = box;
        if (Ships.inPlots(server, worldPosition) && Ships.shipAt(server, worldPosition) == null) {
            // A plot with no ship there (one removed, its plot lingering): nothing to form on.
            formed = false;
            box = null;
            status = Status.ON_SHIP;
            at = null;
        } else {
            // Aboard a ship the box is in the carrier's plot, and judged through its pose (bay-on-ship).
            BayShape.Result result = BayShape.find(RepairBays.cells(server, worldPosition), worldPosition, RepairBays.maxSide(), formed ? box : null);
            at = result.at();
            if (result.formed()) {
                formed = true;
                box = result.box();
                status = Status.FORMED;
            } else if (result.problem() == BayShape.Problem.UNLOADED) {
                status = Status.UNLOADED;
            } else {
                formed = false;
                box = null;
                status = Status.valueOf(result.problem().name());
            }
        }
        if (wasFormed != formed || !java.util.Objects.equals(wasBox, box)) {
            setChanged();
        }
    }

    public boolean isFormed() {
        return formed;
    }

    /** The formed box, or the last one while part of it is not loaded; null when not formed. */
    @Nullable
    public BayShape.Box box() {
        return box;
    }

    /** What the bay found last: its frame's state, and once formed what its hold does. */
    public Status status() {
        if (status != Status.FORMED) {
            return status;
        }
        return switch (hold) {
            case EMPTY -> Status.FORMED;
            case HOLDING -> switch (work.state()) {
                case IDLE -> Status.HOLDING;
                case WORKING -> Status.WORKING;
                case SHORT -> Status.SHORT;
            };
            case CROWDED -> Status.CROWDED;
            case LET_GO -> insideIds.size() == 1 && done.contains(insideIds.get(0)) ? Status.DONE : Status.LET_GO;
        };
    }

    /** The gap, or the cell not loaded, when the last look found one. */
    @Nullable
    public BlockPos at() {
        return at;
    }

    /** What the bay says on use: formed and its size, the vessel inside too fast to hold, or why not. */
    public MutableComponent statusLine() {
        Status now = status();
        String key = "message.void_reclaimer.repair_bay." + now.name().toLowerCase(Locale.ROOT);
        return switch (now) {
            case FORMED -> tooFast.isEmpty() ? Component.translatable(key, box.sizeX(), box.sizeY(), box.sizeZ())
                    : Component.translatable("message.void_reclaimer.repair_bay.too_fast", BayHoldRules.speedWords(Config.REPAIR_BAY_CAPTURE_SPEED.get()));
            case OPEN -> at == null ? Component.translatable(key + "_nowhere")
                    : Component.translatable(key, at.getX(), at.getY(), at.getZ());
            case TOO_SMALL -> Component.translatable(key, BayShape.MIN_SIDE);
            case TOO_BIG -> Component.translatable(key, RepairBays.maxSide());
            case UNLOADED -> Component.translatable(key + (formed ? "_formed" : "_open"));
            case ON_SHIP, CROWDED, LET_GO, DONE -> Component.translatable(key);
            case HOLDING -> withCopy(heldName.isEmpty() ? Component.translatable(key + "_unnamed" + noHelm()) : Component.translatable(key + noHelm(), heldName));
            case WORKING -> Component.translatable(key + noHelm(), work.filled(), work.mended());
            case SHORT -> shortLine();
        };
    }

    /** The end of a use line's key for a held vessel that has none of our Helms, which no thrust lets go; "" for one that has. */
    private String noHelm() {
        return held != null && level != null && BayHolds.helmless(level, held) ? "_no_helm" : "";
    }

    /** What the work lacks: Forge Energy for a block, dust of a kind, or an item to put a block back with. */
    private MutableComponent shortLine() {
        String key = "message.void_reclaimer.repair_bay.short";
        if (work.energyShort() > 0) {
            return Component.translatable(key + "_energy", work.energyShort());
        }
        com.voidreclaimer.helper.RepairWork.Lack lack = work.lack().orElse(null);
        if (lack == null) {
            return Component.translatable(key + "_nothing");
        }
        if (lack.dust()) {
            return Component.translatable(key + "_dust", level == null ? Component.literal(lack.id().toString())
                    : com.voidreclaimer.dust.DustKinds.name(level.registryAccess(), lack.id()));
        }
        net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(lack.id());
        return Component.translatable(key + "_item", item == net.minecraft.world.item.Items.AIR ? Component.literal(lack.id().toString()) : item.getDescription());
    }

    /** The holding line, and how many blocks the held vessel's copy keeps when it has one (bay-copy). */
    private MutableComponent withCopy(MutableComponent line) {
        if (held != null && level instanceof ServerLevel server) {
            BayCopies.of(server, held).ifPresent(copy -> line.append(" ").append(copy.size() == 1
                    ? Component.translatable("message.void_reclaimer.repair_bay.copy_one")
                    : Component.translatable("message.void_reclaimer.repair_bay.copy", copy.size())));
        }
        return line;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        RepairBays.add(this);
        lookAgain = true;
    }

    @Override
    public void setRemoved() {
        endHold(false);
        super.setRemoved();
        RepairBays.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        endHold(false);
        super.onChunkUnloaded();
        RepairBays.remove(this);
    }

    /** A client's copy: the box, what the bay shows and the held vessel's name, for the outline and the screen. Never saved. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("bay_formed", formed);
        if (box != null) {
            tag.putLong("bay_min", box.min().asLong());
            tag.putLong("bay_max", box.max().asLong());
        }
        tag.putString(SHOWN, status().name());
        tag.putString(VESSEL, heldName);
        work.lack().ifPresent(lack -> tag.putString(LACK, lack.synced()));
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** The update tag's keys for what the bay shows and the held vessel's name: only a client's copy has them. */
    public static final String SHOWN = "bay_shown";
    public static final String VESSEL = "bay_vessel";
    /** What the work lacks, for the screen: {@link com.voidreclaimer.helper.RepairWork.Lack#synced}. */
    public static final String LACK = "bay_lack";

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** No screen for a spectator. */
    @Override
    @Nullable
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
            net.minecraft.world.entity.player.Player player) {
        return player.isSpectator() ? null : new RepairBayMenu(id, inventory, this);
    }

    /** Tells the client's menu where the bay is. */
    @Override
    public void writeClientSideData(net.minecraft.world.inventory.AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        formed = tag.getBoolean("bay_formed");
        box = formed && tag.contains("bay_min") && tag.contains("bay_max")
                ? new BayShape.Box(BlockPos.of(tag.getLong("bay_min")), BlockPos.of(tag.getLong("bay_max"))) : null;
        if (box != null && !box.onEdge(worldPosition)) {
            // Data copied to another place (a schematic, a blueprint): the box was the old place's.
            box = null;
            tag = tag.copy();
            tag.remove("bay_let_go");
            tag.remove("bay_done");
        }
        formed = box != null;
        status = formed ? Status.FORMED : Status.OPEN;
        if (tag.contains(SHOWN)) {
            // A client's copy (getUpdateTag): what the server's bay shows, holding and its vessel's name included.
            try {
                status = Status.valueOf(tag.getString(SHOWN));
            } catch (IllegalArgumentException unknown) {
                status = formed ? Status.FORMED : Status.OPEN;
            }
            heldName = tag.getString(VESSEL);
            shownLack = com.voidreclaimer.helper.RepairWork.Lack.read(tag.getString(LACK));
        }
        energy.load(tag.getInt("bay_energy"));
        // Saved so a vessel let go, or repaired and let go, still inside when the level loads again is not held again (bay-save-done).
        letGo = readIds(tag, "bay_let_go");
        done = readIds(tag, "bay_done");
        done.retainAll(letGo);
    }

    /** Whether Sable knows {@code id} as a sub-level saved in a chunk that is not loaded yet (or loaded but not yet read). */
    private static boolean notLoadedYet(ServerLevel server, UUID id) {
        dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(server);
        return container != null && container.getSubLevel(id) == null && container.getHoldingChunkMap().getHoldingSubLevel(id) != null;
    }

    private static Set<UUID> readIds(CompoundTag tag, String key) {
        Set<UUID> ids = new HashSet<>();
        for (net.minecraft.nbt.Tag id : tag.getList(key, net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
            if (id instanceof net.minecraft.nbt.IntArrayTag array && array.size() == 4) {
                ids.add(net.minecraft.nbt.NbtUtils.loadUUID(array));
            }
        }
        return ids;
    }

    private static void putIds(CompoundTag tag, String key, Set<UUID> ids) {
        if (ids.isEmpty()) {
            return;
        }
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        ids.stream().sorted().forEach(id -> list.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
        tag.put(key, list);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("bay_formed", formed);
        if (box != null) {
            tag.putLong("bay_min", box.min().asLong());
            tag.putLong("bay_max", box.max().asLong());
        }
        tag.putInt("bay_energy", energy.stored());
        putIds(tag, "bay_let_go", letGo);
        putIds(tag, "bay_done", done);
    }
}
