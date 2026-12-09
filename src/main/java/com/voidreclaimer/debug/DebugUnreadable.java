package com.voidreclaimer.debug;

import com.voidreclaimer.body.Blueprint;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.SavedStacks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * {@code /void_reclaimer debug unreadable <pos>} and {@code debug unreadable hand}: read-only, what a block keeps as saved because a stack
 * could not go back in a slot, list by list, with each stack it can't read now and why, and what the held item carries of what its block
 * could not read (L134; the owner's answer of 2026-11-28, {@code n1128q-debug-unreadable-block}), and a held Body Blueprint's parts no
 * loaded mod registers ({@link #goneLines}). It reads the lists every such block
 * names ({@link KeepsUnread}), so a new one is covered without a line here.
 */
public final class DebugUnreadable {
    private DebugUnreadable() {
    }

    /** One stack kept as saved: its item id, count and slot (-1 when the entry names none), and why it can't be read, or null when it can. */
    public record Entry(String id, int count, int slot, String why) {
    }

    /** One list as read: its key and its entries. */
    public record Read(String key, List<Entry> entries) {
        public long unreadable() {
            return entries.stream().filter(entry -> entry.why() != null).count();
        }
    }

    /**
     * Why the saved {@code stack} can't be read, from what is registered: its item is unknown, or it has components no mod registers
     * ({@code "!"} marks one removed), or else a part whose value does not read.
     */
    static String why(CompoundTag stack, Predicate<ResourceLocation> knownItem, Predicate<ResourceLocation> knownComponent) {
        ResourceLocation item = ResourceLocation.tryParse(stack.getString("id"));
        if (item == null || !knownItem.test(item)) {
            return "item unknown";
        }
        List<String> gone = new ArrayList<>();
        for (String key : stack.getCompound("components").getAllKeys()) {
            ResourceLocation component = ResourceLocation.tryParse(key.startsWith("!") ? key.substring(1) : key);
            if (component == null || !knownComponent.test(component)) {
                gone.add(key);
            }
        }
        return gone.isEmpty() ? "a part that does not read" : "components " + String.join(", ", gone.stream().sorted().toList());
    }

    /** The saved stack in {@code entry} by {@code stackOf}, as an entry of the read-out; {@code why} is null for one that reads. */
    static Entry entry(CompoundTag entry, Tag stack, String why) {
        CompoundTag item = stack instanceof CompoundTag tag ? tag : new CompoundTag();
        int slot = entry.contains("Slot") ? entry.getByte("Slot") & 255 : entry.contains("slot") ? entry.getInt("slot") : -1;
        return new Entry(item.getString("id"), Math.max(1, item.getInt("count")), slot, why);
    }

    /** The read-out's lines for {@code what} (a block at a place, or the held item), list by list. */
    static List<String> lines(String what, List<Read> lists, boolean carried) {
        List<String> lines = new ArrayList<>();
        int all = lists.stream().mapToInt(list -> list.entries().size()).sum();
        long unreadable = lists.stream().mapToLong(Read::unreadable).sum();
        if (all == 0) {
            lines.add(what + (carried ? ": carries nothing its block could not read" : ": keeps nothing as saved"));
            return lines;
        }
        lines.add(what + (carried ? ": carries " + all + " its block could not read, in " : ": keeps " + all + " as saved, " + unreadable
                + " it can't read now, in ") + lists.stream().filter(list -> !list.entries().isEmpty()).count() + " list(s)");
        for (Read list : lists) {
            if (list.entries().isEmpty()) {
                continue;
            }
            lines.add("  " + list.key() + ": " + list.entries().size() + (carried ? "" : ", " + list.unreadable() + " can't be read"));
            for (Entry entry : list.entries()) {
                lines.add("    " + entry.id() + " x" + entry.count() + (entry.slot() < 0 ? "" : " in slot " + entry.slot()) + ": "
                        + (entry.why() == null ? "reads now (it waits for room)" : entry.why()));
            }
        }
        return lines;
    }

    private static String why(ServerLevel level, Tag stack) {
        if (SavedStacks.readWhole(level.registryAccess(), stack).isPresent()) {
            return null;
        }
        return stack instanceof CompoundTag tag ? why(tag, BuiltInRegistries.ITEM::containsKey, BuiltInRegistries.DATA_COMPONENT_TYPE::containsKey)
                : "not a stack";
    }

    /** What the block at {@code pos} keeps as saved, list by list; null for a block that keeps none ({@link KeepsUnread}). */
    public static List<Read> read(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof KeepsUnread keeps)) {
            return null;
        }
        List<Read> lists = new ArrayList<>();
        for (KeepsUnread.KeptList list : keeps.keptLists()) {
            List<Entry> entries = new ArrayList<>();
            for (CompoundTag saved : list.kept().get()) {
                Tag stack = list.stackOf().apply(saved);
                entries.add(entry(saved, stack, why(level, stack)));
            }
            lists.add(new Read(list.key(), entries));
        }
        return lists;
    }

    /** What {@code stack} carries of what its block could not read, list by list ({@link ModDataComponents#KEPT_UNREAD}). */
    public static List<Read> carried(ServerLevel level, ItemStack stack) {
        return carried(level, stack.get(ModDataComponents.KEPT_UNREAD.get()));
    }

    /**
     * What the block at {@code pos} left untaken of what its item carried when it was set down, list by list: a Blueprint Printer that
     * held or kept a schematic takes none, and its item's component waits among the block's components, to be carried on when it breaks
     * (the kept-unread-helper review); any other block takes its own lists and leaves the keys it has no list for there
     * ({@code SavedStacks.keepOtherKeys}). Empty for a block that took it all, or keeps none.
     */
    public static List<Read> untaken(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof KeepsUnread ? carried(level, be.components().get(ModDataComponents.KEPT_UNREAD.get())) : List.of();
    }

    private static List<Read> carried(ServerLevel level, @javax.annotation.Nullable CustomData carried) {
        List<Read> lists = new ArrayList<>();
        if (carried == null) {
            return lists;
        }
        CompoundTag tag = carried.copyTag();
        for (String key : tag.getAllKeys().stream().sorted().toList()) {
            List<Entry> entries = new ArrayList<>();
            for (CompoundTag saved : SavedStacks.entries(tag.getList(key, Tag.TAG_COMPOUND))) {
                // A Station Core's far slots keep the stack under "item" beside its slot; the others are the stack itself.
                Tag item = saved.contains("id") ? saved : saved.get("item");
                entries.add(entry(saved, item, why(level, item == null ? new CompoundTag() : item)));
            }
            lists.add(new Read(key, entries));
        }
        return lists;
    }

    public static int block(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        String what = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()) + " at " + pos.toShortString();
        List<Read> lists = read(level, pos);
        if (lists == null) {
            source.sendFailure(Component.literal(what + " is not a block that keeps what it can't read"));
            return 0;
        }
        lines(what, lists, false).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        List<Read> untaken = untaken(level, pos);
        if (!untaken.isEmpty()) {
            lines("  and, left untaken from the item it was set down from, it", untaken, true)
                    .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        }
        return lists.stream().mapToInt(list -> list.entries().size()).sum();
    }

    /**
     * A held Body Blueprint's parts that no loaded mod registers (idea n1201c-unreadable-blueprint): one line each, by socket or by
     * mount, in the design's order, sections first. Empty when every part reads, so a Blueprint that reads adds nothing. The design
     * keeps such a part as saved; building passes over it, and only a core's tooltip said so before.
     */
    static List<String> goneLines(Blueprint blueprint, Predicate<ResourceLocation> knownItem) {
        List<String> gone = new ArrayList<>();
        blueprint.sections().forEach((socket, id) -> {
            if (!knownItem.test(id)) {
                gone.add("    socket " + socket + ": " + id + ": item unknown");
            }
        });
        blueprint.modules().forEach((mount, id) -> {
            if (!knownItem.test(id)) {
                gone.add("    " + mount.kind().getSerializedName() + " " + mount.index() + " on " + mount.socket() + ": " + id + ": item unknown");
            }
        });
        if (gone.isEmpty()) {
            return gone;
        }
        List<String> lines = new ArrayList<>();
        lines.add("  Its Body Blueprint keeps " + gone.size() + " part(s) no loaded mod registers; building passes over them:");
        lines.addAll(gone);
        return lines;
    }

    public static int hand(CommandSourceStack source, ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        String what = "The held " + BuiltInRegistries.ITEM.getKey(held.getItem());
        List<Read> lists = carried(source.getLevel(), held);
        lines(what, lists, true).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        int found = lists.stream().mapToInt(list -> list.entries().size()).sum();
        Blueprint blueprint = held.get(ModDataComponents.BLUEPRINT.get());
        if (blueprint != null) {
            List<String> gone = goneLines(blueprint, id -> BuiltInRegistries.ITEM.getOptional(id).isPresent());
            gone.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
            found += Math.max(0, gone.size() - 1);
        }
        return found;
    }
}
