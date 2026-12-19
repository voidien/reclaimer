package com.voidreclaimer.station;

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

/**
 * A Repair Bay's state: whether its frame is formed, the box it closes, and why not. It looks again when it loads, when a frame or bay
 * block near it is placed or broken ({@link RepairBays#changed}), and every {@link #UNLOADED_LOOK} ticks while part of its frame is
 * not loaded; then it keeps what it was. Built aboard a vessel it does not form (the default of n1218k-q-bay-on-ship).
 * Formed, it holds still the one vessel wholly inside its box ({@link BayHoldRules}, {@link BayHolds}; crash plan PR 7), until its flyer
 * thrusts or {@link #letGo} is called; repairing it comes later (PR 8).
 */
public class RepairBayBlockEntity extends BlockEntity {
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
        LET_GO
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
    /** The vessels let go that are still inside: not held again until they have left the box. */
    private Set<UUID> letGo = new HashSet<>();
    /** The names of the vessels wholly inside at the last judging, for {@code debug bay}. */
    private List<String> inside = List.of();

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
            } else {
                bay.endHold();
            }
        }
    }

    /** Which vessel the bay holds this tick: the one wholly inside, unless it was let go and has not left, or others are inside too. */
    private void judgeHold(ServerLevel server) {
        AABB room = BayHoldRules.box(box);
        UUID own = Ships.idAt(server, worldPosition);
        List<UUID> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(server, new BoundingBox3d(room))) {
            if (!(access instanceof ServerSubLevel ship) || ship.isRemoved() || ship.getUniqueId().equals(own)) {
                continue;
            }
            // Held by another bay round it (one bay inside another, or two boxes that overlap): the first holder keeps it, or the two
            // would take it from each other every tick and its flyer's thrust would never count up to the grace.
            RepairBayBlockEntity holder = BayHolds.holder(server, ship.getUniqueId());
            if (holder != null && holder != this && !holder.isRemoved()) {
                continue;
            }
            if (BayHoldRules.inside(room, ShipCatchUp.box(ship))) {
                ids.add(ship.getUniqueId());
                names.add(ship.getName() == null ? "" : ship.getName());
            }
        }
        BayHoldRules.Verdict verdict = BayHoldRules.judge(ids, letGo);
        letGo = new HashSet<>(verdict.letGo());
        if (held != null && !held.equals(verdict.held())) {
            BayHolds.letGo(server, held, this);
        }
        if (verdict.held() != null) {
            BayHolds.take(server, verdict.held(), this);
        }
        held = verdict.held();
        heldName = held == null ? "" : names.get(ids.indexOf(held));
        hold = verdict.kind();
        inside = List.copyOf(names);
    }

    /** Holds nothing, forgets the vessels let go: the frame opened, or the bay is gone. */
    private void endHold() {
        if (held != null && level != null) {
            BayHolds.letGo(level, held, this);
        }
        held = null;
        heldName = "";
        hold = BayHoldRules.Kind.EMPTY;
        letGo = new HashSet<>();
        inside = List.of();
    }

    /**
     * Lets {@code ship} go now; it is not held again until it has left the box. Its flyer's thrust lets go this way ({@link BayHolds}), and
     * the hook for the bay's work being done (crash plan PR 8, bay-work).
     */
    public void letGo(UUID ship) {
        letGo.add(ship);
        if (ship.equals(held)) {
            if (level != null) {
                BayHolds.letGo(level, ship, this);
            }
            held = null;
            heldName = "";
            hold = BayHoldRules.Kind.LET_GO;
        }
    }

    /**
     * Another bay let {@code ship} go by its flyer's thrust: if its hull ({@code hull}, in the world now) is wholly inside this bay's
     * formed box too, this bay lets it go as well, so it does not take it the next tick ({@link BayHolds}).
     */
    void letGoIfInside(UUID ship, AABB hull) {
        if (formed && box != null && BayHoldRules.inside(BayHoldRules.box(box), hull)) {
            letGo(ship);
        }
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
        if (Ships.inPlots(server, worldPosition)) {
            formed = false;
            box = null;
            status = Status.ON_SHIP;
            at = null;
        } else {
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
            case HOLDING -> Status.HOLDING;
            case CROWDED -> Status.CROWDED;
            case LET_GO -> Status.LET_GO;
        };
    }

    /** The gap, or the cell not loaded, when the last look found one. */
    @Nullable
    public BlockPos at() {
        return at;
    }

    /** What the bay says on use: formed and its size, or why not. */
    public MutableComponent statusLine() {
        Status now = status();
        String key = "message.void_reclaimer.repair_bay." + now.name().toLowerCase(Locale.ROOT);
        return switch (now) {
            case FORMED -> Component.translatable(key, box.sizeX(), box.sizeY(), box.sizeZ());
            case OPEN -> at == null ? Component.translatable(key + "_nowhere")
                    : Component.translatable(key, at.getX(), at.getY(), at.getZ());
            case TOO_SMALL -> Component.translatable(key, BayShape.MIN_SIDE);
            case TOO_BIG -> Component.translatable(key, RepairBays.maxSide());
            case UNLOADED -> Component.translatable(key + (formed ? "_formed" : "_open"));
            case ON_SHIP, CROWDED, LET_GO -> Component.translatable(key);
            case HOLDING -> heldName.isEmpty() ? Component.translatable(key + "_unnamed") : Component.translatable(key, heldName);
        };
    }

    @Override
    public void onLoad() {
        super.onLoad();
        RepairBays.add(this);
        lookAgain = true;
    }

    @Override
    public void setRemoved() {
        endHold();
        super.setRemoved();
        RepairBays.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        endHold();
        super.onChunkUnloaded();
        RepairBays.remove(this);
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
        }
        formed = box != null;
        status = formed ? Status.FORMED : Status.OPEN;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("bay_formed", formed);
        if (box != null) {
            tag.putLong("bay_min", box.min().asLong());
            tag.putLong("bay_max", box.max().asLong());
        }
    }
}
