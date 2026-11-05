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

/**
 * A Sliding Hatch's place in its door's motion: how far open the door is going ({@link #target()}, 0 shut to 1 open, which a computer
 * may set partway), where it set off from and when, how far it slides (its door's width that way) and how fast. The block state's
 * {@code open} says whether this block lets things through; this says where the panel is drawn.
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

    public SlidingHatchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SLIDING_HATCH.get(), pos, state);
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

    /** How far open the panel is at game time {@code time} (a partial tick may be added), on its way from where it set off. */
    public float opennessAt(float time) {
        return DoorGroups.between(from, target, time - movedAt, DoorGroups.duration(travel, speed));
    }

    /** Whether its panel is still on its way at game time {@code now}. */
    public boolean isMoving(long now) {
        return opennessAt(now) != target;
    }

    /** Its door sets off now toward {@code target}, sliding {@code travel} blocks; the client is told, to draw it. */
    void moved(long now, int travel, float target) {
        this.from = level == null ? this.target : opennessAt(now);
        this.movedAt = now;
        this.travel = Math.max(1, travel);
        this.target = target;
        changed();
    }

    void setSpeed(float speed) {
        if (level != null) {
            // Carry on from where it is, at the new speed.
            long now = level.getGameTime();
            this.from = opennessAt(now);
            this.movedAt = now;
        }
        this.speed = speed;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Where the panel can be drawn: as far as it slides. For the renderer's bounding box. */
    public AABB renderBox() {
        Direction slide = getBlockState().getValue(SlidingHatchBlock.SLIDE);
        AABB block = new AABB(worldPosition);
        int reach = travel + 1;
        return block.expandTowards(slide.getStepX() * reach, slide.getStepY() * reach, slide.getStepZ() * reach);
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
    }
}
