package com.voidreclaimer.hull;

import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * The {@link Paint} a {@link MarkingBlock} shows: its marking, its colour, and its place in a landing circle.
 */
public final class MarkingBlockEntity extends BlockEntity implements PartialSafeNBT, PaintedFace {
    /** What it shows, for the model. */
    public record Look(Marking marking, MarkRing ring) {}

    public static final ModelProperty<Look> LOOK = new ModelProperty<>();
    private Paint paint = Paint.of(Marking.LINE);

    public MarkingBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MARKING.get(), pos, state);
    }

    public Marking marking() {
        return paint.marking();
    }

    /** The name it is saved under. */
    public String savedName() {
        return paint.savedName();
    }

    public DyeColor color() {
        return paint.color();
    }

    /** Its place in its landing circle; {@link MarkRing#ALONE} for anything else. */
    public MarkRing ring() {
        return paint.ring();
    }

    @Override
    public BlockPos place() {
        return worldPosition;
    }

    @Override
    public Lying lies() {
        return Lying.of(getBlockState());
    }

    @Override
    public Paint paint() {
        return paint;
    }

    @Override
    public void paint(Paint to) {
        paint = to;
        changed();
    }

    /** The sheets on the same side as this one; only itself while it is in no level. */
    private Near near() {
        return level == null ? pos -> null : MarkingBlock.near(level, lies().facing());
    }

    /** Shows {@code to}, in the colour it had, or that marking's own if it was never dyed. A landing circle's joins those round it. */
    public void show(Marking to) {
        paint(paint.showing(to));
        if (to.circle() && level != null && !level.isClientSide) {
            PaintedFace.joinRing(this, near());
        }
    }

    /** The colour it has once it shows {@code to}: the one it was dyed, or that marking's own. */
    DyeColor colorAs(Marking to) {
        return color == marking.plain() || !marking.dyed() ? to.plain() : color;
    }

    /** Dyes it, and all of the landing circle it is in. */
    public void dye(DyeColor to) {
        PaintedFace.dye(this, near(), to);
    }

    private void changed() {
        setChanged();
        if (level != null) {
            if (level.isClientSide) {
                requestModelDataUpdate();
            }
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeSafe(tag, registries);
    }

    /** All of it: a schematic keeps the look, and it costs the one item whatever that is. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        paint.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        paint = Paint.load(tag, registries);
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(LOOK, new Look(marking(), ring())).build();
    }
}
