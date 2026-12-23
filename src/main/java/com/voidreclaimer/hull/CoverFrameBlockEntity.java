package com.voidreclaimer.hull;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.simibubi.create.api.schematic.requirement.SpecialBlockEntityItemRequirement;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * What a {@link CoverFrame} looks like, and the one item it took for it. Clearable, since Sable copies a block into a ship and clears the old
 * one before removing it. A cover whose block or item can't be read (a gone mod's) is kept as saved until it can (extensibility rule 9), and
 * meanwhile the frame is bare. A schematic keeps the look and asks for the block beside the frame's own.
 */
public final class CoverFrameBlockEntity extends BlockEntity implements KeepsUnread, Clearable, PartialSafeNBT, SpecialBlockEntityItemRequirement, TransformableBlockEntity, DropsWhole {
    /** The look, for the model; absent for a bare frame. */
    public static final ModelProperty<BlockState> COVER = new ModelProperty<>();
    private static final String SAVED = "cover";
    private static final String STATE = "state";
    private static final String ITEM = "item";
    private static final String KEPT = "kept_covers";
    private static final String BARE = "bare";

    @Nullable
    private BlockState cover;
    private ItemStack item = ItemStack.EMPTY;
    /** Saved covers it can't read, as saved; never sent to a client. */
    private List<CompoundTag> kept = List.of();

    public CoverFrameBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COVER_FRAME.get(), pos, state);
    }

    /** The block it looks like; null for a bare frame. */
    @Nullable
    public BlockState cover() {
        return cover;
    }

    /** The item it gives back; empty for a bare frame. A copy. */
    public ItemStack item() {
        return item.copy();
    }

    /** Takes the look of {@code state}, holding {@code from}, the one item it is of. */
    public void cover(BlockState state, ItemStack from) {
        cover = state;
        item = from.copyWithCount(1);
        changed();
    }

    /** The same block, turned another way. */
    public void turn(BlockState state) {
        cover = state;
        changed();
    }

    /** Takes the cover off and hands over its item, or nothing for a bare frame. */
    public ItemStack uncover() {
        ItemStack back = item;
        cover = null;
        item = ItemStack.EMPTY;
        changed();
        return back;
    }

    /** The frame goes: what covered it is left where it stood; what can't be read stays for the frame's own item to carry (L134). */
    void dropCover() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (!item.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), item);
        }
        cover = null;
        item = ItemStack.EMPTY;
        light();
        kept = SavedStacks.dropKept(level, worldPosition, kept, entry -> entry.getCompound(ITEM), "A Cover Frame");
    }

    /** The cover, as {@link #dropCover} leaves it, also one of which only the item can be read; what can't be read is on the frame's own item. */
    @Override
    public void dropBeside(Consumer<ItemStack> drops) {
        if (!item.isEmpty()) {
            drops.accept(item.copy());
        }
        if (level != null) {
            kept.forEach(entry -> SavedStacks.readWhole(level.registryAccess(), entry.getCompound(ITEM)).ifPresent(drops));
        }
    }

    /** Emptied without a drop: its copy aboard a ship has it all. */
    @Override
    public void clearContent() {
        cover = null;
        item = ItemStack.EMPTY;
        kept = List.of();
        light();
    }

    private void changed() {
        setChanged();
        if (level == null || level.isClientSide) {
            return;
        }
        showThrough();
        light();
        CoverFrame.sync(level, worldPosition, getBlockState());
    }

    /** Its state says whether its cover is see-through, whatever state it was put here with. */
    private void showThrough() {
        BlockState now = getBlockState().setValue(CoverFrame.SEE_THROUGH, cover != null && !cover.isSolidRender(level, worldPosition));
        if (now != getBlockState()) {
            level.setBlock(worldPosition, now, Block.UPDATE_ALL);
        }
    }

    /** Gives the chunk the cover's light to keep. A light that needs power has none here: its cover is the lamp unlit. */
    private void light() {
        KeptLight.set(level, worldPosition, cover == null ? 0 : cover.getLightEmission());
    }

    /** Also for one put here with its cover already in it, or a bare one put here in the state of a covered one (a repair that kept no cover). */
    @Override
    public void onLoad() {
        super.onLoad();
        light();
        if (level != null && !level.isClientSide) {
            if (!kept.isEmpty() && cover == null) {
                take(level.registryAccess());
            }
            showThrough();
        }
    }

    /** The first kept cover that can be read is the cover now. */
    private void take(HolderLookup.Provider registries) {
        for (CompoundTag entry : kept) {
            if (read(entry, registries)) {
                List<CompoundTag> rest = new ArrayList<>(kept);
                rest.remove(entry);
                kept = List.copyOf(rest);
                changed();
                return;
            }
        }
    }

    /** Reads a saved cover, all of it or nothing: a block by any other name, or an item with a part that can't be read, is left as saved. */
    private boolean read(CompoundTag saved, HolderLookup.Provider registries) {
        Optional<BlockState> state = BlockState.CODEC.parse(NbtOps.INSTANCE, saved.getCompound(STATE)).result();
        Optional<ItemStack> of = SavedStacks.readWhole(registries, saved.getCompound(ITEM));
        // A frame that looked like a frame would ask itself what it looks like, without end.
        if (state.isEmpty() || state.get().isAir() || Carving.Material.wearsAnother(state.get()) || of.isEmpty() || of.get().isEmpty()) {
            return false;
        }
        cover = state.get();
        item = of.get().copyWithCount(1);
        return true;
    }

    private void write(CompoundTag tag, ItemStack of, HolderLookup.Provider registries) {
        if (cover != null) {
            CompoundTag saved = new CompoundTag();
            saved.put(STATE, BlockState.CODEC.encodeStart(NbtOps.INSTANCE, cover).getOrThrow());
            saved.put(ITEM, of.save(registries));
            tag.put(SAVED, saved);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, item, registries);
        if (!kept.isEmpty()) {
            ListTag list = new ListTag();
            kept.forEach(entry -> list.add(entry.copy()));
            tag.put(KEPT, list);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        BlockState was = cover;
        cover = null;
        item = ItemStack.EMPTY;
        List<CompoundTag> unread = new ArrayList<>(SavedStacks.entries(tag.getList(KEPT, Tag.TAG_COMPOUND)));
        if (tag.contains(SAVED, Tag.TAG_COMPOUND) && !read(tag.getCompound(SAVED), registries)) {
            unread.add(tag.getCompound(SAVED).copy());
        }
        kept = List.copyOf(unread);
        if (level != null) {
            light();
            if (level.isClientSide && was != cover) {
                requestModelDataUpdate();
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.remove(KEPT);
        // A client skips an update with nothing in it, and would go on showing the cover that came off.
        tag.putBoolean(BARE, cover == null);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** What a schematic keeps: the look, with a plain item of the block, which is what a print is asked for. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        write(tag, new ItemStack(item.getItem()), registries);
    }

    /** The covering block, beside the frame itself. Read from the item, so what a print pays is what its cover gives back. */
    @Override
    public ItemRequirement getRequiredItems(BlockState state) {
        return item.isEmpty() ? ItemRequirement.NONE : new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, new ItemStack(item.getItem()));
    }

    /** A contraption that stops turned has turned its covers with it. */
    @Override
    public void transform(BlockEntity self, StructureTransform transform) {
        if (cover != null) {
            cover = transform.apply(cover);
            changed();
        }
    }

    @Override
    public ModelData getModelData() {
        return cover == null ? ModelData.EMPTY : ModelData.builder().with(COVER, cover).build();
    }

    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(KEPT, entry -> entry.getCompound(ITEM), () -> kept, list -> kept = List.copyOf(list)));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        SavedStacks.keepCarried(input.get(ModDataComponents.KEPT_UNREAD.get()), this);
    }
}
