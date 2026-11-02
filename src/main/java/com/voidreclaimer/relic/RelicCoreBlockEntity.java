package com.voidreclaimer.relic;

import com.voidreclaimer.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Which kind of logs a wreck's core holds: an open id, kept even if no pack knows it any more. Nothing shows it until a log is decoded. */
public class RelicCoreBlockEntity extends BlockEntity {
    private static final String KIND = "kind";
    @Nullable
    private ResourceLocation kind;

    public RelicCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RELIC_CORE.get(), pos, state);
    }

    @Nullable
    public ResourceLocation kind() {
        return kind;
    }

    public void setKind(@Nullable ResourceLocation kind) {
        this.kind = kind;
        setChanged();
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
}
