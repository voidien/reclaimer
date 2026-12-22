package com.voidreclaimer.fabricator;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.api.storage.StorageLabel;
import com.voidreclaimer.compat.create.GoggleNames;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * A {@link StorageLabelBlock}'s filter, in Create's own slot ({@link FilteringBehaviour}): a plain item is a ghost, nothing taken from the
 * hand, and a List, Attribute or Package Filter is the real item, taken, given back when it is replaced and dropped once when the plate is
 * broken. Clearable, since Sable copies a block into a ship and clears the old one before removing it: without it the filter would drop as
 * well as move. A filter that can't be read whole (a gone mod's) is kept as saved until it can (extensibility rule 9); meanwhile the slot is
 * empty, but the label is not blank ({@link #filterUnread}): it takes nothing, marked as an overflow or not.
 */
public class StorageLabelBlockEntity extends SmartBlockEntity implements StorageLabel, KeepsUnread, Clearable, IHaveGoggleInformation, MachineGoggles.Readout {
    /** Where Create's filter behaviour saves the stack in its slot. */
    private static final String FILTER = "Filter";
    private static final String KEPT_FILTER = "kept_filter";
    /** Only in what a client is sent: that the server keeps a filter it can't read. */
    private static final String UNREAD = "filter_unread";

    private FilteringBehaviour filtering;
    /** The saved filter stacks it can't read, as saved; never sent to a client. */
    private List<CompoundTag> keptFilter = List.of();
    /** On the client: that the server said it keeps one. */
    private boolean unreadSeen;

    public StorageLabelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STORAGE_LABEL.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        filtering = new FilteringBehaviour(this, new StorageLabelSlot()) {
            /** A wrench's click goes on to the block, which flips the overflow mark, and not into the slot. */
            @Override
            public boolean bypassesInput(ItemStack held) {
                return held.is(Tags.Items.TOOLS_WRENCH);
            }

            /** Set or cleared, by a hand or a computer, it is what was asked for: a kept ghost, which was no item, is let go of. A kept filter item stays. */
            @Override
            public boolean setFilter(ItemStack stack) {
                if (!super.setFilter(stack)) {
                    return false;
                }
                keptFilter = keptItems();
                return true;
            }

            /** Broken or picked up, its filter item is left at rest where it was: Create's own drop is tossed, and in zero-G it would drift off. */
            @Override
            public void destroy() {
                ItemStack held = getFilter();
                if (isFilterItem(held) && getWorld() != null) {
                    Vec3 at = Vec3.atCenterOf(getPos());
                    getWorld().addFreshEntity(new ItemEntity(getWorld(), at.x, at.y, at.z, held.copy(), 0.0, 0.0, 0.0));
                    setFilter(ItemStack.EMPTY);
                }
                super.destroy();
            }
        };
        behaviours.add(filtering);
    }

    /** What the label shows: a plain item, one of Create's filters, or empty for a blank one. A copy. */
    public ItemStack filter() {
        return filtering.getFilter().copy();
    }

    /** Whether the slot holds a filter item, which is a real item, and not a plain item's ghost. */
    public boolean holdsFilterItem() {
        return isFilterItem(filtering.getFilter());
    }

    public static boolean isFilterItem(ItemStack stack) {
        return stack.getItem() instanceof FilterItem;
    }

    /** The side its back is on ({@link StorageLabelBlock#labelled}). */
    @Override
    public Direction labelledSide() {
        return getBlockState().getValue(StorageLabelBlock.FACING).getOpposite();
    }

    /**
     * Whether the slot is empty only because the filter saved for it can't be read now. What its container is for is then not known: the
     * label still counts as one, so the container is not taken for an unlabelled one, and matches nothing. A filter set since is read as any.
     */
    public boolean filterUnread() {
        return filtering.getFilter().isEmpty() && (!keptFilter.isEmpty() || unreadSeen);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /**
     * What the goggles and Jade show: the storage it labels, or that there is none behind it; what it is for, with a filter item's own
     * summary; and whether it is the overflow. One whose filter can't be read looks blank, so it says that it takes nothing.
     */
    @Override
    public void addMachineLines(List<Component> lines) {
        BlockPos behind = worldPosition.relative(labelledSide());
        if (level != null && level.isLoaded(behind)) {
            BlockState container = level.getBlockState(behind);
            if (StorageLinks.counts(container)) {
                MachineGoggles.say(lines, ChatFormatting.GRAY, "storage_label.on", container.getBlock().getName());
            } else {
                MachineGoggles.say(lines, ChatFormatting.GOLD, "storage_label.no_storage");
            }
        }
        ItemStack filter = filtering.getFilter();
        if (filterUnread()) {
            MachineGoggles.say(lines, ChatFormatting.RED, "storage_label.unread");
        } else if (!filter.isEmpty()) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "storage_label.for", filter.getHoverName());
            if (filter.getItem() instanceof FilterItem item) {
                lines.addAll(item.makeSummary(filter));
            }
        } else if (!overflow()) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "storage_label.blank");
        }
        if (overflow()) {
            MachineGoggles.say(lines, ChatFormatting.GOLD, filterUnread() ? "storage_label.overflow" : filter.isEmpty() ? "storage_label.overflow_all" : "storage_label.overflow_for");
        }
    }

    /** A plate with nothing in its slot says nothing, unless it is marked as an overflow or its filter can't be read. */
    @Override
    public boolean isBlank() {
        return filtering.getFilter().isEmpty() && !overflow() && !filterUnread();
    }

    /** Create's own test of its slot: the same item, whatever its data, or what the filter item lets through; everything for an empty one, and nothing for an unread one. */
    @Override
    public boolean matches(ItemStack stack) {
        return !filterUnread() && filtering.test(stack);
    }

    /** Whether the label is marked as an overflow. */
    @Override
    public boolean overflow() {
        return getBlockState().getValue(StorageLabelBlock.OVERFLOW);
    }

    /**
     * Shows {@code stack}'s item as a ghost, or nothing for an empty stack, as a computer does. False, changing nothing, while the slot holds a
     * filter item, which only a hand takes out, and for a filter item, which only a hand puts in; and for an empty stack while the label keeps
     * a filter item it can't read, as it would not be blank after.
     */
    public boolean setPlain(ItemStack stack) {
        return !(stack.isEmpty() && !keptItems().isEmpty()) && !holdsFilterItem() && !isFilterItem(stack) && filtering.setFilter(stack.copyWithCount(1));
    }

    /** Emptied without a drop: its copy aboard a ship has it all. */
    @Override
    public void clearContent() {
        filtering.setFilter(ItemStack.EMPTY);
        keptFilter = List.of();
    }

    /**
     * Broken: the filter item in its slot drops ({@link FilteringBehaviour#destroy}), and one kept as saved that can be read now. A plain
     * item kept so was only ever a ghost, so it goes; what can't be read stays for the label's own item to carry (L134).
     */
    @Override
    public void destroy() {
        super.destroy();
        if (level != null) {
            keptFilter = SavedStacks.dropKept(level, worldPosition, withoutGhosts(keptFilter, level.registryAccess()), entry -> entry, "A Storage Label");
        }
    }

    /** {@code kept} without the plain items that can be read: a ghost is no item, so it is never kept beside another filter nor dropped. */
    private static List<CompoundTag> withoutGhosts(List<CompoundTag> kept, HolderLookup.Provider registries) {
        return kept.stream().filter(entry -> SavedStacks.readWhole(registries, entry).map(StorageLabelBlockEntity::isFilterItem).orElse(true)).toList();
    }

    /**
     * Whether a kept entry is a plain item's ghost though it can't be read (an item we know with a gone mod's data on it): the label itself
     * keeps it, so that it stays unread and not blank, but it was never an item, so the plate's own item does not carry it.
     */
    private static boolean unreadGhost(CompoundTag entry) {
        ResourceLocation id = ResourceLocation.tryParse(entry.getString("id"));
        return id != null && BuiltInRegistries.ITEM.getOptional(id).filter(item -> !(item instanceof FilterItem)).isPresent();
    }

    /** The kept filter items, and an item of a gone mod, which may have been one: {@link #keptFilter} without the ghosts. */
    private List<CompoundTag> keptItems() {
        return keptFilter.stream().filter(entry -> !unreadGhost(entry)).toList();
    }

    /** What its own item carries when it breaks. */
    @Override
    public List<KeptList> keptLists() {
        return List.of(new KeptList(KEPT_FILTER, entry -> entry, this::keptItems, list -> keptFilter = list));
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

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!clientPacket && !keptFilter.isEmpty()) {
            ListTag kept = new ListTag();
            keptFilter.forEach(entry -> kept.add(entry.copy()));
            tag.put(KEPT_FILTER, kept);
        }
        if (clientPacket && filterUnread()) {
            tag.putBoolean(UNREAD, true);
        }
    }

    /** Reads the filter strictly: Create's own load would blank one it can't read, or read it stripped, and the next save would lose it. */
    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        if (clientPacket) {
            super.read(tag, registries, true);
            unreadSeen = tag.getBoolean(UNREAD);
            return;
        }
        List<CompoundTag> saved = new ArrayList<>();
        saved.add(tag.getCompound(FILTER));
        ListTag kept = tag.getList(KEPT_FILTER, Tag.TAG_COMPOUND);
        for (int i = 0; i < kept.size(); i++) {
            saved.add(kept.getCompound(i));
        }
        NonNullList<ItemStack> slot = NonNullList.withSize(1, ItemStack.EMPTY);
        List<CompoundTag> left = SavedStacks.fill(saved, slot, entry -> 0, entry -> entry, registries, "A Storage Label");
        CompoundTag readable = tag.copy();
        readable.put(FILTER, slot.get(0).saveOptional(registries));
        super.read(readable, registries, false);
        keptFilter = List.copyOf(withoutGhosts(left, registries));
    }
}
