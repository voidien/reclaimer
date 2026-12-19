package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import java.util.Locale;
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

/**
 * A Repair Bay's state: whether its frame is formed, the box it closes, and why not. It looks again when it loads, when a frame or bay
 * block near it is placed or broken ({@link RepairBays#changed}), and every {@link #UNLOADED_LOOK} ticks while part of its frame is
 * not loaded; then it keeps what it was. Built aboard a vessel it does not form (the default of n1218k-q-bay-on-ship).
 * Holding and repairing ships come later (the crash plan's PRs 7 and 8).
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
        ON_SHIP
    }

    private boolean formed;
    @Nullable
    private BayShape.Box box;
    private Status status = Status.OPEN;
    /** Where the gap is, or the cell not loaded, when known. Not saved: each load looks again. */
    @Nullable
    private BlockPos at;
    private boolean lookAgain = true;

    public RepairBayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REPAIR_BAY.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RepairBayBlockEntity bay) {
        if (bay.lookAgain || (bay.status == Status.UNLOADED && level.getGameTime() % UNLOADED_LOOK == 0)) {
            bay.recheck();
        }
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

    public Status status() {
        return status;
    }

    /** The gap, or the cell not loaded, when the last look found one. */
    @Nullable
    public BlockPos at() {
        return at;
    }

    /** What the bay says on use: formed and its size, or why not. */
    public MutableComponent statusLine() {
        String key = "message.void_reclaimer.repair_bay." + status.name().toLowerCase(Locale.ROOT);
        return switch (status) {
            case FORMED -> Component.translatable(key, box.sizeX(), box.sizeY(), box.sizeZ());
            case OPEN -> at == null ? Component.translatable(key + "_nowhere")
                    : Component.translatable(key, at.getX(), at.getY(), at.getZ());
            case TOO_SMALL -> Component.translatable(key, BayShape.MIN_SIDE);
            case TOO_BIG -> Component.translatable(key, RepairBays.maxSide());
            case UNLOADED -> Component.translatable(key + (formed ? "_formed" : "_open"));
            case ON_SHIP -> Component.translatable(key);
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
        super.setRemoved();
        RepairBays.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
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
