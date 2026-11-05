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
 * An Iris Hatch segment's part in its iris: where it sits in the iris's w x h square, whether it is the one that draws the blades for
 * all, and the iris's motion, from how far open it set off toward how far open it is going, when, and how fast. The block state's
 * {@code open} says whether this block lets things through.
 */
public class IrisHatchBlockEntity extends BlockEntity {
    private int width = 1;
    private int height = 1;
    /** Its place in the square, across and up. */
    private int across;
    private int up;
    /** Whether it draws the whole iris. */
    private boolean drawer = true;
    private long movedAt = Long.MIN_VALUE / 2;
    private float from;
    private float target;
    private float speed = 1f;

    public IrisHatchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.IRIS_HATCH.get(), pos, state);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int across() {
        return across;
    }

    public int up() {
        return up;
    }

    public boolean drawer() {
        return drawer;
    }

    public float target() {
        return target;
    }

    public float speed() {
        return speed;
    }

    /** How far open the iris is at game time {@code time} (a partial tick may be added). */
    public float opennessAt(float time) {
        return DoorGroups.between(from, target, time - movedAt, DoorGroups.duration(Math.max(width, height), speed));
    }

    public boolean isMoving(long now) {
        return opennessAt(now) != target;
    }

    /** The iris sets off now toward {@code target}; this segment sits at {@code (across, up)} in its w x h square. */
    void moved(long now, float target, int width, int height, int across, int up, boolean drawer, float speed) {
        this.from = level == null ? this.target : opennessAt(now);
        this.movedAt = now;
        this.target = target;
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.across = across;
        this.up = up;
        this.drawer = drawer;
        this.speed = speed;
        changed();
    }

    void setSpeed(float speed) {
        if (level != null) {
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

    /** The whole iris, for the drawer's bounding box. */
    public AABB renderBox() {
        Direction.Axis axis = getBlockState().getValue(IrisHatchBlock.AXIS);
        BlockPos origin = IrisHatches.offset(worldPosition, axis, -across, -up);
        BlockPos far = IrisHatches.offset(origin, axis, width, height);
        return new AABB(origin.getX(), origin.getY(), origin.getZ(), far.getX() + 1, far.getY() + 1, far.getZ() + 1);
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
        tag.putInt("width", width);
        tag.putInt("height", height);
        tag.putInt("across", across);
        tag.putInt("up", up);
        tag.putBoolean("drawer", drawer);
        tag.putLong("moved_at", movedAt);
        tag.putFloat("from", from);
        tag.putFloat("target", target);
        tag.putFloat("speed", speed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        width = Math.max(1, tag.contains("width") ? tag.getInt("width") : 1);
        height = Math.max(1, tag.contains("height") ? tag.getInt("height") : 1);
        across = Math.max(0, Math.min(width - 1, tag.getInt("across")));
        up = Math.max(0, Math.min(height - 1, tag.getInt("up")));
        drawer = !tag.contains("drawer") || tag.getBoolean("drawer");
        movedAt = tag.contains("moved_at") ? tag.getLong("moved_at") : Long.MIN_VALUE / 2;
        target = DoorGroups.openness(tag.getFloat("target"));
        from = tag.contains("from") ? DoorGroups.openness(tag.getFloat("from")) : target;
        speed = tag.contains("speed") ? DoorGroups.speed(tag.getFloat("speed")) : 1f;
    }
}
