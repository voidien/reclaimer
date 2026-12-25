package com.voidreclaimer.hull;

import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.EngineLook;
import com.voidreclaimer.ship.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * An Engine Bell's glow: a bell's first block looks at the vessel's thrusters and tells clients in {@link EngineLook}'s few steps, in its block
 * update as a thruster does. Nothing of it is saved. On a client it also keeps how far the bell can stand out.
 */
public class EngineBellBlockEntity extends BlockEntity {
    /** Ticks a client keeps what it saw behind the bell. */
    private static final int LOOK_BEHIND = 10;

    private final EngineLook look = new EngineLook();
    private int rows;
    private long rowsAt = Long.MIN_VALUE;
    private BlockState rowsFor;

    public EngineBellBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENGINE_BELL.get(), pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, EngineBellBlockEntity bell) {
        if (level.getGameTime() % BellThrust.EVERY != 0 || !(level instanceof ServerLevel server) || Ships.lingering(server, pos)) {
            return;
        }
        Direction push = state.getValue(EngineBellBlock.FACING).getOpposite();
        if (bell.look.tell(EngineLook.step(BellThrust.share(server, pos, push)), level.getGameTime())) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** How hot it is: on the server what clients were told, on a client what is drawn. */
    public EngineLook look() {
        return look;
    }

    /** On a client: the rows the bell has to stand in ({@link EngineBellBlock#rows}), looked at a few times a second. */
    public int rows() {
        long now = level == null ? 0 : level.getGameTime();
        BlockState state = getBlockState();
        if (level != null && (state != rowsFor || now < rowsAt || now - rowsAt >= LOOK_BEHIND)) {
            rows = EngineBellBlock.rows(level, worldPosition, state);
            rowsAt = now;
            rowsFor = state;
        }
        return Math.max(1, rows);
    }

    /** The whole bell, for the block that draws it. */
    public AABB box() {
        BlockState state = getBlockState();
        Direction facing = state.getValue(EngineBellBlock.FACING);
        int size = state.getValue(EngineBellBlock.SIZE);
        BlockPos far = IrisHatches.offset(worldPosition, facing.getAxis(), size - 1, size - 1);
        return AABB.encapsulatingFullBlocks(worldPosition, far).minmax(AABB.encapsulatingFullBlocks(worldPosition, far.relative(facing, BellShape.rows(size) - 1)));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("glow", look.told());
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        look.hear(tag.getInt("glow"));
    }
}
