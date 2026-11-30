package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The Matter Extractor (black holes Phase 6 PR 5): the controller of a 3 x 3 x 3 casing ({@link ExtractorCasing}), formed by a sneak-use
 * with an empty hand ({@link ExtractorAssembly}), with a Forge Energy buffer of {@code blackHoles.extractorEnergyBuffer} that takes from
 * any side. It works no black hole yet: the server pass that does, and its output, are Phase 6 PRs 6 and 7.
 */
public class MatterExtractorBlockEntity extends BlockEntity {
    private static final String FORMED = "formed";
    private static final String ENERGY = "energy";
    /** Ticks between a formed extractor's looks at its casing. */
    static final int CHECK_TICKS = 20;

    private final IEnergyStorage energy = new Energy();
    private boolean formed;
    private long stored;

    public MatterExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MATTER_EXTRACTOR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MatterExtractorBlockEntity extractor) {
        if (extractor.formed && level.getGameTime() % CHECK_TICKS == 0) {
            ExtractorAssembly.check(extractor);
        }
    }

    /** Forge Energy in, from any side, up to the buffer; none out. */
    public IEnergyStorage energy() {
        return energy;
    }

    /** Whether its casing is formed round it. */
    public boolean formed() {
        return formed;
    }

    void setFormed(boolean formed) {
        if (this.formed == formed) {
            return;
        }
        this.formed = formed;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The way it faces: its casing stands in front of it, along this. */
    public Direction facing() {
        return getBlockState().getValue(MatterExtractorBlock.FACING);
    }

    /** Forge Energy it holds. */
    public long stored() {
        return stored;
    }

    /** The most it holds. */
    public long capacity() {
        return Config.BLACK_HOLE_EXTRACTOR_BUFFER.get();
    }

    private static int clamp(long fe) {
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, fe));
    }

    /** The client gets whether it is formed and what it holds. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean(FORMED, formed);
        tag.putLong(ENERGY, stored);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        formed = tag.getBoolean(FORMED);
        stored = Math.max(0L, tag.getLong(ENERGY));
    }

    /** Takes what it has room for, from any side; gives nothing. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = (int) Math.max(0L, Math.min(maxReceive, capacity() - stored));
            if (!simulate && accepted > 0) {
                stored += accepted;
                setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return clamp(stored);
        }

        @Override
        public int getMaxEnergyStored() {
            return clamp(capacity());
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
