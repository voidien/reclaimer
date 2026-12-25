package com.voidreclaimer.registry;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;
import org.slf4j.Logger;

/**
 * Saved item stacks read strictly, so that one that can't be read whole, such as an item from a mod that has gone or a known item with a
 * gone mod's component, is kept as it was saved and written back unchanged, never dropped or read stripped of that part (extensibility
 * rule 9). The one rule {@link ModCodecs#keepingUnread} follows too, for a block's slots: what a block keeps this way waits, unseen, until it
 * can be read again and there is room for it.
 */
public final class SavedStacks {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The list {@link ContainerHelper#saveAllItems} writes. */
    public static final String ITEMS = "Items";

    private SavedStacks() {
    }

    /** A saved stack read whole, or empty: one with any part that can't be read is not read at all. */
    public static Optional<ItemStack> readWhole(HolderLookup.Provider registries, Tag saved) {
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved).result();
    }

    /**
     * Puts the {@code saved} entries into {@code slots}, in order. A stack read whole goes in its own slot, or, when that is taken or out of
     * range, the first empty one that no stack kept here was saved in; one that can't be read, or has no room, is returned as saved, its slot
     * and all, for the caller to write back. An entry that holds nothing (an empty tag, air, a count under one) is let go, said nowhere.
     *
     * @param slotOf  an entry's slot in {@code slots}
     * @param stackOf the saved stack in an entry
     * @param what    what holds them, for the log
     */
    public static List<CompoundTag> fill(List<CompoundTag> saved, List<ItemStack> slots, ToIntFunction<CompoundTag> slotOf,
                                         Function<CompoundTag, Tag> stackOf, HolderLookup.Provider registries, String what) {
        return fill(saved, slots, slotOf, stackOf, registries, what, true);
    }

    /**
     * As {@link #fill(List, List, ToIntFunction, Function, HolderLookup.Provider, String)}; without {@code overflow}, a stack read whole whose
     * own slot is taken is kept rather than moved, for slots whose place means something, such as a pattern's cells.
     */
    public static List<CompoundTag> fill(List<CompoundTag> saved, List<ItemStack> slots, ToIntFunction<CompoundTag> slotOf,
                                         Function<CompoundTag, Tag> stackOf, HolderLookup.Provider registries, String what, boolean overflow) {
        saved = saved.stream().filter(entry -> !holdsNothing(stackOf.apply(entry))).toList();
        List<Optional<ItemStack>> read = saved.stream().map(entry -> readWhole(registries, stackOf.apply(entry))).toList();
        java.util.Set<Integer> claimed = new java.util.HashSet<>();
        for (int i = 0; i < saved.size(); i++) {
            if (read.get(i).isEmpty()) {
                claimed.add(slotOf.applyAsInt(saved.get(i)));
            }
        }
        List<CompoundTag> kept = new ArrayList<>();
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag entry = saved.get(i);
            int slot = read.get(i).isPresent() ? roomFor(slots, slotOf.applyAsInt(entry), claimed, overflow) : -1;
            if (slot >= 0) {
                slots.set(slot, read.get(i).get());
            } else {
                String id = stackOf.apply(entry) instanceof CompoundTag item ? item.getString("id") : "?";
                LOGGER.warn("{} keeps {} as saved: {}", what, id, read.get(i).isPresent() ? "no room for it" : "it can't be read (a missing mod?)");
                kept.add(entry.copy());
            }
        }
        return kept;
    }

    /**
     * Reads the {@code Items} list in {@code tag} as {@link ContainerHelper#loadAllItems} would, but strictly, into {@code slots}; returns what
     * it keeps as saved ({@link #fill}).
     */
    public static List<CompoundTag> loadItems(CompoundTag tag, List<ItemStack> slots, HolderLookup.Provider registries, String what) {
        return loadItems(tag, slots, registries, what, true);
    }

    /** As {@link #loadItems(CompoundTag, List, HolderLookup.Provider, String)}, moving a stack whose slot is taken only with {@code overflow}. */
    public static List<CompoundTag> loadItems(CompoundTag tag, List<ItemStack> slots, HolderLookup.Provider registries, String what, boolean overflow) {
        return fill(entries(tag.getList(ITEMS, Tag.TAG_COMPOUND)), slots, SavedStacks::slotByte, entry -> entry, registries, what, overflow);
    }

    /**
     * Reads {@code saved}, as {@link net.neoforged.neoforge.items.ItemStackHandler#serializeNBT} writes it, into {@code handler} strictly,
     * where its {@code deserializeNBT} would skip a stack it can't read and lose it at the next save. The handler keeps its own size (a saved
     * {@code Size} is not read): a stack saved past its end goes into the first free slot. The stacks read whole are handed, at their final
     * slots and with the handler's own {@code Size}, to the handler's own {@code deserializeNBT}, so the load behaves exactly as NeoForge's:
     * no {@code onContentsChanged} for each slot, and {@code onLoad} once at the end. Returns what it keeps as saved ({@link #fill}), for
     * {@link #saveHandler} to write back.
     */
    public static List<CompoundTag> loadHandler(CompoundTag saved, net.neoforged.neoforge.items.ItemStackHandler handler,
                                                HolderLookup.Provider registries, String what) {
        return loadHandler(saved, handler, registries, what, true);
    }

    /**
     * As {@link #loadHandler(CompoundTag, net.neoforged.neoforge.items.ItemStackHandler, HolderLookup.Provider, String)}; without
     * {@code overflow}, a stack read whole whose own slot is taken, or past the handler's end, is kept as saved rather than moved, for slots
     * whose place means something, such as a machine's input and output: it drops when the block breaks.
     */
    public static List<CompoundTag> loadHandler(CompoundTag saved, net.neoforged.neoforge.items.ItemStackHandler handler,
                                                HolderLookup.Provider registries, String what, boolean overflow) {
        List<ItemStack> slots = net.minecraft.core.NonNullList.withSize(handler.getSlots(), ItemStack.EMPTY);
        List<CompoundTag> kept = loadItems(saved, slots, registries, what, overflow);
        ListTag items = new ListTag();
        for (int slot = 0; slot < slots.size(); slot++) {
            if (!slots.get(slot).isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("Slot", slot);
                items.add(slots.get(slot).save(registries, entry));
            }
        }
        CompoundTag cleaned = new CompoundTag();
        cleaned.put(ITEMS, items);
        cleaned.putInt("Size", slots.size());
        handler.deserializeNBT(registries, cleaned);
        return List.copyOf(kept);
    }

    /** {@code handler} as its {@code serializeNBT} writes it, with {@code kept} after its stacks, as saved ({@link #loadHandler}). */
    public static CompoundTag saveHandler(net.neoforged.neoforge.items.ItemStackHandler handler, List<CompoundTag> kept, HolderLookup.Provider registries) {
        CompoundTag tag = handler.serializeNBT(registries);
        if (!kept.isEmpty()) {
            ListTag items = tag.getList(ITEMS, Tag.TAG_COMPOUND);
            kept.forEach(entry -> items.add(entry.copy()));
            tag.put(ITEMS, items);
        }
        return tag;
    }

    /**
     * What a block that is breaking kept as saved, as stacks to drop: those that can be read whole now (kept for want of room, or their mod
     * back). The rest can't become an item and go with the block; that is logged, with how many.
     *
     * @param stackOf the saved stack in an entry
     * @param what    what held them, for the log
     */
    public static List<ItemStack> keptToDrop(List<CompoundTag> kept, Function<CompoundTag, Tag> stackOf, HolderLookup.Provider registries,
                                             String what, BlockPos pos) {
        List<ItemStack> drops = new ArrayList<>();
        int lost = 0;
        for (CompoundTag entry : kept) {
            Optional<ItemStack> stack = readWhole(registries, stackOf.apply(entry));
            if (stack.isPresent()) {
                drops.add(stack.get());
            } else {
                lost++;
            }
        }
        if (lost > 0) {
            LOGGER.warn("{} at {} broke with {} stack(s) it kept as saved that can't be read (a missing mod?): they are lost", what, pos.toShortString(), lost);
        }
        return drops;
    }

    /**
     * Drops at {@code pos} those of {@code kept} that can be read now, as a container's contents drop, and gives back the rest as saved, for
     * the block to keep until its own item carries them away ({@link #carryUnread}, L134). A block's loot is rolled after this when a player
     * breaks it and before it otherwise ({@code Level.destroyBlock}), so what can't be read stays with the block either way.
     */
    public static List<CompoundTag> dropKept(Level level, BlockPos pos, List<CompoundTag> kept, Function<CompoundTag, Tag> stackOf, String what) {
        List<CompoundTag> unread = new ArrayList<>();
        for (CompoundTag entry : kept) {
            Optional<ItemStack> stack = readWhole(level.registryAccess(), stackOf.apply(entry));
            if (stack.isPresent()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack.get());
            } else {
                unread.add(entry.copy());
            }
        }
        if (!unread.isEmpty()) {
            LOGGER.warn("{} at {} broke with {} stack(s) it kept as saved that can't be read (a missing mod?): its own item carries them if it drops; if nothing drops (a creative break), they are lost",
                    what, pos.toShortString(), unread.size());
        }
        return List.copyOf(unread);
    }

    /** Of {@code kept}, those that can be read now, as {@link #dropKept} would drop them. */
    public static List<ItemStack> readable(List<CompoundTag> kept, Function<CompoundTag, Tag> stackOf, HolderLookup.Provider registries) {
        return kept.stream().flatMap(entry -> readWhole(registries, stackOf.apply(entry)).stream()).toList();
    }

    /** Of {@code kept}, those that can't be read now, as saved; none without a level to read them by. */
    public static List<CompoundTag> unreadable(List<CompoundTag> kept, Function<CompoundTag, Tag> stackOf, @Nullable HolderLookup.Provider registries) {
        return registries == null ? List.of() : kept.stream().filter(entry -> readWhole(registries, stackOf.apply(entry)).isEmpty()).map(CompoundTag::copy).toList();
    }

    /**
     * Sets on a broken block's item ({@code BlockEntity.collectImplicitComponents}, copied by its loot) what each of its lists kept and
     * can't read now, under the list's key (L134), on top of what its {@code own} components carry already: a block set down with what it
     * could not take (a Blueprint Printer that held a schematic already) passes that on with the rest, every key of it, its own lists' after
     * what it keeps. A block that took the item's component ({@link #keepCarried}) has in {@code own} only the keys it has no list for
     * ({@link #keepOtherKeys}), passed on the same way. Lists that hold nothing set nothing.
     */
    public static void carryUnread(DataComponentMap.Builder components, KeepsUnread block, DataComponentMap own,
            @Nullable HolderLookup.Provider registries) {
        CustomData already = own.get(ModDataComponents.KEPT_UNREAD.get());
        CompoundTag carried = already == null ? new CompoundTag() : already.copyTag();
        for (KeepsUnread.KeptList list : block.keptLists()) {
            List<CompoundTag> entries = takeUnread(already, list.key(), unreadable(list.kept().get(), list.stackOf(), registries));
            if (!entries.isEmpty()) {
                ListTag tag = new ListTag();
                entries.forEach(entry -> tag.add(entry.copy()));
                carried.put(list.key(), tag);
            }
        }
        if (!carried.isEmpty()) {
            components.set(ModDataComponents.KEPT_UNREAD.get(), CustomData.of(carried));
        }
    }

    /**
     * Set down from the item of a broken block ({@code BlockEntity.applyImplicitComponents}, with the item's
     * {@link ModDataComponents#KEPT_UNREAD} as {@code carried}): each of its lists keeps again what the item carried under the list's key,
     * after what it keeps already ({@link #takeUnread}).
     */
    public static void keepCarried(@Nullable CustomData carried, KeepsUnread block) {
        for (KeepsUnread.KeptList list : block.keptLists()) {
            list.keep().accept(takeUnread(carried, list.key(), list.kept().get()));
        }
    }

    /**
     * What an item {@code carried} under keys {@code block} has no list for (put there by a command, an addon or a later version that added
     * a list), or empty when there is none: rule 9 keeps what it does not know (known issue kept-unread-other-keys).
     */
    public static Optional<CustomData> otherKeys(@Nullable CustomData carried, KeepsUnread block) {
        if (carried == null) {
            return Optional.empty();
        }
        CompoundTag rest = carried.copyTag();
        for (KeepsUnread.KeptList list : block.keptLists()) {
            // Only what the block took (takeUnread reads a list of entries): a value of another shape under its key is kept as it is.
            if (rest.get(list.key()) instanceof ListTag taken && (taken.isEmpty() || taken.getElementType() == Tag.TAG_COMPOUND)) {
                rest.remove(list.key());
            }
        }
        // A list that holds nothing is let go, as fill and carryUnread let go of one: kept, it would mark the item as carrying for good.
        for (String key : List.copyOf(rest.getAllKeys())) {
            if (rest.get(key) instanceof ListTag other && other.isEmpty()) {
                rest.remove(key);
            }
        }
        return rest.isEmpty() ? Optional.empty() : Optional.of(CustomData.of(rest));
    }

    /**
     * After {@code block} was set down from an item that {@code carried} what it kept: when it took that component ({@link #keepCarried},
     * through {@code input.get}, which makes a block entity forget it), the keys it has no list for go back into its own components
     * ({@link #otherKeys}), which the game saves with the block and its item carries again ({@link #carryUnread} starts from them). A block
     * that left the component untaken (a Blueprint Printer holding a schematic) has it whole already. Called by {@code BlockEntityKeptKeysMixin}.
     */
    public static void keepOtherKeys(net.minecraft.world.level.block.entity.BlockEntity block, KeepsUnread keeps, @Nullable CustomData carried) {
        if (block.components().has(ModDataComponents.KEPT_UNREAD.get())) {
            return;
        }
        otherKeys(carried, keeps).ifPresent(other -> block.setComponents(DataComponentMap.builder().addAll(block.components())
                .set(ModDataComponents.KEPT_UNREAD.get(), other).build()));
    }

    /**
     * {@code kept} with what an item {@code carried} under {@code key} added (its {@link ModDataComponents#KEPT_UNREAD}, read in
     * {@code BlockEntity.applyImplicitComponents} as the block is set down): the entries not in it already, as for an item given its
     * block's saved data too, by a command or an addon.
     */
    public static List<CompoundTag> takeUnread(@Nullable CustomData carried, String key, List<CompoundTag> kept) {
        if (carried == null) {
            return kept;
        }
        List<CompoundTag> all = new ArrayList<>(kept);
        for (CompoundTag entry : entries(carried.copyTag().getList(key, Tag.TAG_COMPOUND))) {
            if (!kept.contains(entry)) {
                all.add(entry);
            }
        }
        return List.copyOf(all);
    }

    /**
     * Whether {@code stack} carries stacks its block kept and could not read: such an item is never used up as a plain one of its kind, by
     * a print that places the block without the item's components ({@link #paysAsPlain}), or what it carries would be lost.
     */
    public static boolean carriesUnread(ItemStack stack) {
        return stack.has(ModDataComponents.KEPT_UNREAD.get());
    }

    /** How many stacks {@code stack} carries that its block kept and could not read: none for an item that carries none. */
    public static int carriedUnread(ItemStack stack) {
        CustomData carried = stack.get(ModDataComponents.KEPT_UNREAD.get());
        if (carried == null) {
            return 0;
        }
        // Read, not copied: a tooltip asks every frame, and what a gone mod's stacks hold can be large.
        @SuppressWarnings("deprecation")
        CompoundTag tag = carried.getUnsafe();
        return tag.getAllKeys().stream().mapToInt(key -> tag.getList(key, Tag.TAG_COMPOUND).size()).sum();
    }

    /**
     * The only components an item may carry and still be used up as a plain one: a name, lore and an anvil's cost, which no block keeps.
     * In a class of its own, so this one loads without the game's registries (the unit tests of its other helpers run without them).
     */
    private static final class Plain {
        static final java.util.Set<net.minecraft.core.component.DataComponentType<?>> TYPES = java.util.Set.of(
                net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.core.component.DataComponents.LORE,
                net.minecraft.core.component.DataComponents.REPAIR_COST);
    }

    /**
     * Whether {@code stack} may be used up as a plain one of its item, by a print that places its block without the item's components (a
     * nanite schematic print, the Swarm's refill, the Blueprint Printer): only when it carries nothing but a name, lore or an anvil's
     * cost. Anything else may be contents the placed block would not get, so is never paid away: an Electrolyzer's or Greenhouse's tanks,
     * a Dust Tank's dust, a container's slots, a block's saved data, what its block could not read ({@link #carriesUnread}), or a component
     * of another mod's (the owner's answers of 2026-11-28, {@code n1128q-pays-as-plain} and {@code n1128q-print-keeps-components}).
     */
    public static boolean paysAsPlain(ItemStack stack) {
        for (var entry : stack.getComponentsPatch().entrySet()) {
            if (!Plain.TYPES.contains(entry.getKey())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether {@code stack} pays for {@code one} of a Create item requirement, as every print asks it: Create's own match (by item alone,
     * or by item and components for a strict one), and for a plain match an item that {@link #paysAsPlain}. A use that only wears the item
     * (shears, say) takes no components away, so wears any that match.
     */
    public static boolean pays(com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement one, ItemStack stack) {
        return one.matches(stack) && (one.usage == com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType.DAMAGE
                || one instanceof com.simibubi.create.content.schematics.requirement.ItemRequirement.StrictNbtStackRequirement || paysAsPlain(stack));
    }

    /**
     * A print, refill or repair paid with {@code paid} has just set down the block at {@code pos}: a name the item carries goes onto the
     * block, as setting the item down by hand gives it (the owner's answer {@code n1205c-names-print-named-item}, 2026-12-05). The block
     * entity's other components go back as it gives them ({@code collectComponents}), so only the name changes. A block with no block
     * entity keeps no name, as by hand.
     */
    public static void namePrinted(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, ItemStack paid) {
        net.minecraft.network.chat.Component name = paid.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        net.minecraft.world.level.block.entity.BlockEntity be = name == null ? null : level.getBlockEntity(pos);
        if (be == null) {
            return;
        }
        net.minecraft.core.component.DataComponentPatch.Builder patch = net.minecraft.core.component.DataComponentPatch.builder();
        for (net.minecraft.core.component.TypedDataComponent<?> component : be.collectComponents()) {
            put(patch, component);
        }
        patch.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, name);
        be.applyComponents(net.minecraft.core.component.DataComponentMap.EMPTY, patch.build());
        be.setChanged();
        level.sendBlockUpdated(pos, be.getBlockState(), be.getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    private static <T> void put(net.minecraft.core.component.DataComponentPatch.Builder patch, net.minecraft.core.component.TypedDataComponent<T> component) {
        patch.set(component.type(), component.value());
    }

    /** Writes {@code slots} as {@link ContainerHelper#saveAllItems} does, then {@code kept} after them, as saved. */
    public static void saveItems(CompoundTag tag, net.minecraft.core.NonNullList<ItemStack> slots, List<CompoundTag> kept, HolderLookup.Provider registries) {
        ContainerHelper.saveAllItems(tag, slots, registries);
        ListTag items = tag.getList(ITEMS, Tag.TAG_COMPOUND);
        kept.forEach(entry -> items.add(entry.copy()));
        tag.put(ITEMS, items);
    }

    /**
     * The entries of {@code list} that hold something, copied, all kept as saved: what a block loads beside a loot table not yet rolled
     * (the Relic Locker, L134), to be read once it loads without one. As {@link #fill}, an entry that holds nothing is not kept.
     */
    public static List<CompoundTag> keptAsSaved(ListTag list) {
        return entries(list).stream().filter(entry -> !holdsNothing(entry)).map(CompoundTag::copy).toList();
    }

    /** The compound entries of {@code list}. */
    public static List<CompoundTag> entries(ListTag list) {
        List<CompoundTag> entries = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            entries.add(list.getCompound(i));
        }
        return entries;
    }

    /** A {@code Slot} as a container saves it: a byte, read 0 to 255. */
    private static int slotByte(CompoundTag entry) {
        return entry.get("Slot") instanceof ByteTag slot ? slot.getAsByte() & 255 : entry.getInt("Slot");
    }

    /** A saved stack that holds nothing: an empty tag, no id or air, or a count under one. Never kept: there is nothing to keep. */
    private static boolean holdsNothing(Tag saved) {
        if (!(saved instanceof CompoundTag item)) {
            return false;
        }
        String id = item.getString("id");
        return item.isEmpty() || id.isEmpty() || id.equals("minecraft:air") || id.equals("air")
                || item.contains("count", Tag.TAG_ANY_NUMERIC) && item.getInt("count") <= 0;
    }

    private static int roomFor(List<ItemStack> slots, int wanted, java.util.Set<Integer> claimed, boolean overflow) {
        if (wanted >= 0 && wanted < slots.size() && slots.get(wanted).isEmpty()) {
            return wanted;
        }
        if (!overflow) {
            return -1;
        }
        for (int slot = 0; slot < slots.size(); slot++) {
            if (slots.get(slot).isEmpty() && !claimed.contains(slot)) {
                return slot;
            }
        }
        return -1;
    }
}
