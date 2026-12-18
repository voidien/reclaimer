package com.voidreclaimer.debug;

import com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.SavedStacks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * {@code /void_reclaimer debug unreadable plant <pos> [id|component] [key]} (backlog item n1201d-debug-unreadable-plant): the Fabricator's
 * {@code fabricator unreadable} for every block that keeps what it can't read ({@link KeepsUnread}). One gone mod's stack
 * ({@link UnreadReadout#unreadableItem}) joins one of the block's lists, the first or {@code key}, in the shape that list saves an entry in, after
 * what it keeps already: what loading a save of the block with that stack in it leaves (extensibility rule 9). No save format of its own: the
 * block saves, carries and keeps it again by its own code, so breaking it and setting its item down can be looked at in a client.
 */
public final class UnreadablePlant {
    private UnreadablePlant() {
    }

    /**
     * The entry that holds {@code item} in a list read by {@code stackOf}, at {@code slot}: the stack itself with its slot as a container saves
     * it ({@code Slot}), or, for a list that keeps the stack under {@code item} beside its slot (a Station Core's far slots), that; empty when
     * neither reads back as {@code item}.
     */
    static Optional<CompoundTag> entryFor(Function<CompoundTag, Tag> stackOf, CompoundTag item, int slot) {
        CompoundTag flat = item.copy();
        flat.putByte("Slot", (byte) slot);
        if (holds(stackOf.apply(flat), item)) {
            return Optional.of(flat);
        }
        CompoundTag wrapped = new CompoundTag();
        wrapped.putInt("slot", slot);
        wrapped.put("item", item.copy());
        return holds(stackOf.apply(wrapped), item) ? Optional.of(wrapped) : Optional.empty();
    }

    private static boolean holds(@Nullable Tag stack, CompoundTag item) {
        return stack instanceof CompoundTag tag && tag.getString("id").equals(item.getString("id"))
                && tag.getCompound("components").equals(item.getCompound("components"));
    }

    /** The slot for a new entry of {@code kept}: one past the highest it names, so no two entries are alike; 0 for a list keeping none. */
    static int nextSlot(List<CompoundTag> kept) {
        int highest = -1;
        for (CompoundTag entry : kept) {
            highest = Math.max(highest, entry.contains("Slot") ? entry.getByte("Slot") & 255 : entry.contains("slot") ? entry.getInt("slot") : -1);
        }
        return Math.min(255, highest + 1);
    }

    /** The chat line for a plant into {@code what} (a block at a place) under {@code key}, which now keeps {@code unread} it can't read. */
    static String line(String what, String key, boolean component, long unread) {
        return "Planted " + (component ? "a minecraft:stick with a component no mod registers (gone_mod:mark)" : "1 gone_mod:item, an item no mod registers")
                + " in " + what + ", under " + key + ": it keeps " + unread + " there it can't read now";
    }

    public static int plant(CommandSourceStack source, BlockPos pos, boolean component, @Nullable String key) {
        ServerLevel level = source.getLevel();
        String what = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()) + " at " + pos.toShortString();
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof KeepsUnread keeps) || keeps.keptLists().isEmpty()) {
            source.sendFailure(Component.literal(what + " is not a block that keeps what it can't read"));
            return 0;
        }
        List<String> keys = keeps.keptLists().stream().map(KeepsUnread.KeptList::key).toList();
        String under = key == null ? keys.get(0) : key;
        Optional<KeepsUnread.KeptList> list = keeps.keptLists().stream().filter(one -> one.key().equals(under)).findFirst();
        if (list.isEmpty()) {
            source.sendFailure(Component.literal(what + " keeps no list " + under + "; its lists: " + String.join(", ", keys)));
            return 0;
        }
        // A printer keeps a schematic only while it holds none, as a save can't hold both (KeepsUnread.KeptList's keep).
        if (be instanceof BlueprintPrinterBlockEntity printer && !printer.schematic().isEmpty()) {
            source.sendFailure(Component.literal(what + " holds a schematic: it keeps one it can't read only while it holds none"));
            return 0;
        }
        List<CompoundTag> kept = list.get().kept().get();
        Optional<CompoundTag> entry = entryFor(list.get().stackOf(), UnreadReadout.unreadableItem(component), nextSlot(kept));
        if (entry.isEmpty()) {
            source.sendFailure(Component.literal(what + "'s list " + under + " keeps its stacks in a shape this command can't write"));
            return 0;
        }
        List<CompoundTag> after = new ArrayList<>(kept);
        after.add(entry.get());
        list.get().keep().accept(List.copyOf(after));
        if (!list.get().kept().get().contains(entry.get())) {
            source.sendFailure(Component.literal(what + " took nothing more under " + under + " (it keeps at most what it keeps already)"));
            return 0;
        }
        be.setChanged();
        long unread = SavedStacks.unreadable(list.get().kept().get(), list.get().stackOf(), level.registryAccess()).size();
        String line = line(what, under, component, unread);
        source.sendSuccess(() -> Component.literal(line), true);
        return (int) unread;
    }
}
