package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A Sliding Hatch's place in its door's motion: how far open the door is going ({@link #target()}, 0 shut to 1 open, which a computer
 * may set partway), where it set off from and when, how far it slides (its door's width that way) and how fast. The block state's
 * {@code open} says whether this block lets things through; this says where the panel is drawn. On the client it also keeps whether the
 * chunk mesh draws the panel ({@link HatchMesh}): while its door is shut and still ({@link #isShutAndStill}), not its renderer.
 */
public class SlidingHatchBlockEntity extends BlockEntity {
    private static final String TRAVEL = "travel";
    private static final String MOVED_AT = "moved_at";
    private static final String FROM = "from";
    private static final String TARGET = "target";
    private static final String SPEED = "speed";

    private int travel = 1;
    /** The game time its door last set off; long ago means at rest. */
    private long movedAt = Long.MIN_VALUE / 2;
    private float from;
    private float target;
    private float speed = 1f;
    private final HatchMesh mesh = new HatchMesh();
    /** Its renderer's boxes, kept rather than made each frame: its own block, and as far as it slides. */
    private AABB ownBox;
    private AABB slideBox;
    private int slideBoxTravel;
    /** Client: the blocks of its door between it and the frame, and the tick they were counted; counted again after {@link #COUNT_AGAIN}. */
    private int beyond;
    private long beyondAt = Long.MIN_VALUE / 2;
    private static final int COUNT_AGAIN = 20;
    private Direction slideBoxWay;

    public SlidingHatchBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.SLIDING_HATCH.get(), pos, state);
    }

    protected SlidingHatchBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** How many blocks its panel slides: its door's width along the slide. */
    public int travel() {
        return travel;
    }

    public long movedAt() {
        return movedAt;
    }

    /** How far open its door is going, 0 shut to 1 open. */
    public float target() {
        return target;
    }

    /** Its door's speed, as a share of the usual. */
    public float speed() {
        return speed;
    }

    /** Ticks since its door set off at game tick {@code tick} plus {@code partial}: a difference of whole ticks first, so a late game keeps its fractions. */
    public float elapsed(long tick, float partial) {
        return (float) (tick - movedAt) + partial;
    }

    /** How far open the panel is {@code elapsed} ticks after its door set off, on its way from where it set off. */
    public float opennessAfter(float elapsed) {
        return DoorGroups.between(from, target, elapsed, DoorGroups.duration(travel, speed));
    }

    /** How far open the panel is at game tick {@code tick} plus {@code partial}. */
    public float opennessAt(long tick, float partial) {
        return opennessAfter(elapsed(tick, partial));
    }

    /** Whether its door is shut and its panel at rest {@code elapsed} ticks after the door set off. */
    public boolean shutAndStillAfter(float elapsed) {
        return DoorGroups.shutAndStill(from, target, elapsed, DoorGroups.duration(travel, speed));
    }

    /** Whether its door is shut and its panel at rest at game tick {@code tick}: then the chunk mesh draws it on the client. */
    public boolean isShutAndStill(long tick) {
        return shutAndStillAfter(elapsed(tick, 0f));
    }

    /** Whether its panel is still on its way at game time {@code now}. */
    public boolean isMoving(long now) {
        return opennessAt(now, 0f) != target;
    }

    /** How many blocks of its door lie between it and the frame it slides into ({@link SlidingHatches#beyond}), kept a second. For its renderer. */
    public int beyond(long tick) {
        if (level != null && (tick - beyondAt >= COUNT_AGAIN || tick < beyondAt)) {
            beyond = SlidingHatches.beyond(level, worldPosition, getBlockState());
            beyondAt = tick;
        }
        return beyond;
    }

    /** Where its panel is drawn on the client: in the chunk mesh or by its renderer. */
    public HatchMesh mesh() {
        return mesh;
    }

    /** What its block model in the chunk mesh reads: whether to draw the panel. Client only. */
    @Override
    public ModelData getModelData() {
        return ModelData.of(HatchMesh.PROPERTY, mesh.snapshot());
    }

    /**
     * Its panel went into the chunk mesh or came out of it: its model data is read again and its section built again, at once where the
     * game allows. Client only.
     */
    public void meshChanged() {
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_IMMEDIATE);
        }
    }

    /** Its door sets off now toward {@code target}, sliding {@code travel} blocks; the client is told, to draw it. */
    void moved(long now, int travel, float target) {
        this.from = level == null ? this.target : opennessAt(now, 0f);
        this.movedAt = now;
        this.travel = Math.max(1, travel);
        this.target = target;
        changed();
    }

    void setSpeed(float speed) {
        if (level != null) {
            // Carry on from where it is, at the new speed.
            long now = level.getGameTime();
            this.from = opennessAt(now, 0f);
            this.movedAt = now;
        }
        this.speed = speed;
        changed();
    }

    protected void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Where the panel can be drawn: as far as it slides, or in the chunk mesh only its own block (its renderer draws it shut until that
     * mesh is on screen). For the renderer's bounding box, asked each frame, so kept.
     */
    public AABB renderBox() {
        if (mesh.meshed()) {
            if (ownBox == null) {
                ownBox = new AABB(worldPosition);
            }
            return ownBox;
        }
        Direction slide = getBlockState().getValue(SlidingHatchBlock.SLIDE);
        if (slideBox == null || slideBoxTravel != travel || slideBoxWay != slide) {
            int reach = travel + 1;
            slideBox = new AABB(worldPosition).expandTowards(slide.getStepX() * reach, slide.getStepY() * reach, slide.getStepZ() * reach);
            slideBoxTravel = travel;
            slideBoxWay = slide;
        }
        return slideBox;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(TRAVEL, travel);
        tag.putLong(MOVED_AT, movedAt);
        tag.putFloat(FROM, from);
        tag.putFloat(TARGET, target);
        tag.putFloat(SPEED, speed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        travel = Math.max(1, tag.contains(TRAVEL) ? tag.getInt(TRAVEL) : 1);
        movedAt = tag.contains(MOVED_AT) ? tag.getLong(MOVED_AT) : Long.MIN_VALUE / 2;
        target = DoorGroups.openness(tag.getFloat(TARGET));
        from = tag.contains(FROM) ? DoorGroups.openness(tag.getFloat(FROM)) : target;
        speed = tag.contains(SPEED) ? DoorGroups.speed(tag.getFloat(SPEED)) : 1f;
        // The door may have grown or shrunk: count again when next drawn.
        beyondAt = Long.MIN_VALUE / 2;
        // On the client this is the server's word on the door's motion: a door that set off leaves the chunk mesh.
        if (level != null && level.isClientSide() && mesh.leave(isShutAndStill(level.getGameTime()), level.getGameTime())) {
            meshChanged();
        }
    }
}
