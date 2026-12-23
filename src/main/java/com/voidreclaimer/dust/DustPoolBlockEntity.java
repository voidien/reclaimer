package com.voidreclaimer.dust;

import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which kind of dust a poured pool is ({@link DustPoolBlock}): an open id, kept as saved even when no pack knows it any more (CLAUDE.md,
 * "Extensibility" 9). Sent to the client too, which tints the pool in the kind's colour. A pool always holds one bucket, 10 dust.
 */
public class DustPoolBlockEntity extends BlockEntity {
    /** Never "id" (a chunk's save writes its own over it; the new-block skill, "Saved data"). */
    static final String KIND = "dust_kind";
    @Nullable
    private ResourceLocation kind;

    public DustPoolBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DUST_POOL.get(), pos, state);
    }

    /** The kind of dust here; null only for a pool that was never given one (a {@code /setblock}), which pours nothing back. */
    @Nullable
    public ResourceLocation kind() {
        return kind;
    }

    public void setKind(@Nullable ResourceLocation kind) {
        this.kind = kind;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (kind != null) {
            tag.putString(KIND, kind.toString());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        kind = tag.contains(KIND) ? ResourceLocation.tryParse(tag.getString(KIND)) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        // A client skips an update with nothing in it, and would go on showing the dust that went.
        tag.putBoolean("empty", kind == null);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
