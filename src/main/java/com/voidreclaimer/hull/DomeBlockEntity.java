package com.voidreclaimer.hull;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.simibubi.create.api.schematic.requirement.SpecialBlockEntityItemRequirement;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** Which block of which dome a {@link DomeBlock} is, as it stands facing north, and the dome's tint. A schematic keeps both and asks for its Viewports. */
public final class DomeBlockEntity extends BlockEntity implements PartialSafeNBT, SpecialBlockEntityItemRequirement, TransformableBlockEntity {
    /** The piece as it stands in the world, and its tint, for the model. */
    public static final ModelProperty<Look> LOOK = new ModelProperty<>();
    static final String SAVED = "dome";
    static final String TINT = "tint";

    public record Look(DomePiece piece, GlassTint tint) {}

    @Nullable
    private DomePiece piece;
    /** A saved piece it can't read, to save again as it was. */
    @Nullable
    private Tag unread;
    private GlassTint tint = GlassTint.CLEAR;
    /** What a body bumps into, until the piece or its facing changes: asked for at every step beside it. */
    @Nullable
    private VoxelShape shape;

    public DomeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DOME_GLASS.get(), pos, state);
    }

    /** The piece as it stands in the world; null until it is known, as a client's is for a moment. */
    @Nullable
    public DomePiece standing() {
        return piece == null ? null : piece.turned(getBlockState().getValue(DomeBlock.FACING));
    }

    public GlassTint tint() {
        return tint;
    }

    /** What a body bumps into; null until the piece is known. */
    @Nullable
    VoxelShape shape() {
        if (shape == null && piece != null) {
            shape = standing().shape();
        }
        return shape;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        shape = null;
    }

    /** Is this piece now, as it stands in the world. */
    void be(DomePiece now, GlassTint tint) {
        piece = now;
        shape = null;
        unread = null;
        this.tint = tint;
        setChanged();
        if (level != null) {
            BlockState state = state(now);
            if (state != level.getBlockState(worldPosition)) {
                level.setBlock(worldPosition, state, Block.UPDATE_ALL);
            }
            if (getBlockState() != state) {
                setBlockState(state); // a schematic's plan sets the block and does not tell its block entity
            }
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    void tint(GlassTint now) {
        tint = now;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    static BlockState state(DomePiece piece) {
        return ModBlocks.DOME_GLASS.get().defaultBlockState().setValue(DomeBlock.HALVES, piece.halves());
    }

    private void write(CompoundTag tag) {
        if (piece != null) {
            tag.put(SAVED, DomePiece.CODEC.encodeStart(NbtOps.INSTANCE, piece).getOrThrow());
        }
        if (tint != GlassTint.CLEAR) {
            tag.putString(TINT, tint.getSerializedName());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
        if (unread != null) {
            tag.put(SAVED, unread.copy());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        DomePiece was = piece;
        GlassTint had = tint;
        Tag saved = tag.get(SAVED);
        piece = saved == null ? null : DomePiece.CODEC.parse(NbtOps.INSTANCE, saved).result().orElse(null);
        shape = null;
        unread = saved != null && piece == null ? saved.copy() : null;
        tint = GlassTint.byName(tag.getString(TINT));
        if (level != null && level.isClientSide && (!Objects.equals(was, piece) || had != tint)) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        // The tint always goes, clear too: a client skips an empty update (onDataPacket).
        tag.putString(TINT, tint.getSerializedName());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        write(tag);
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state) {
        if (piece == null) {
            return ItemRequirement.INVALID;
        }
        int glass = standing().cell().glass();
        return glass == 0 ? ItemRequirement.NONE : new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, new ItemStack(ModBlocks.VIEWPORT.get(), glass));
    }

    /**
     * A contraption that stops tipped over has tipped the dome with it, and a print can mirror it. A turn about the vertical is in the block's state
     * already ({@link DomeBlock#transform}).
     */
    @Override
    public void transform(BlockEntity self, StructureTransform transform) {
        boolean mirrored = transform.mirror != null && transform.mirror != Mirror.NONE;
        boolean flat = transform.rotationAxis == null || transform.rotationAxis == Direction.Axis.Y;
        if (piece == null || flat && !mirrored || level == null) {
            return;
        }
        Direction was = getBlockState().getValue(DomeBlock.FACING);
        if (transform.rotationAxis == Direction.Axis.Y) {
            was = Rotation.values()[(4 - transform.rotation.ordinal()) % 4].rotate(was); // the way it faced before the turn
        }
        DomePiece stood = piece.turned(was);
        Vec3 up = transform.applyWithoutOffsetUncentered(Vec3.atLowerCornerOf(stood.up().getNormal()));
        Vec3 at = transform.applyWithoutOffsetUncentered(Vec3.atLowerCornerOf(stood.at()));
        be(new DomePiece(stood.width(), Direction.getNearest(up), new BlockPos((int) Math.round(at.x), (int) Math.round(at.y), (int) Math.round(at.z))), tint);
    }

    @Override
    public ModelData getModelData() {
        DomePiece standing = standing();
        return standing == null ? ModelData.EMPTY : ModelData.builder().with(LOOK, new Look(standing, tint)).build();
    }
}
