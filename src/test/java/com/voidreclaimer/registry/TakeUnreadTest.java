package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.Test;

/** {@link SavedStacks#takeUnread} (L134): a block set down from its item keeps what the item carried, each entry it did not keep already. */
class TakeUnreadTest {
    private static CompoundTag entry(String id, int slot) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putByte("Slot", (byte) slot);
        return tag;
    }

    private static CustomData carrying(String key, CompoundTag... entries) {
        ListTag list = new ListTag();
        for (CompoundTag entry : entries) {
            list.add(entry.copy());
        }
        CompoundTag carried = new CompoundTag();
        carried.put(key, list);
        return CustomData.of(carried);
    }

    @Test
    void anEntryTheBlockKeptAlreadyIsNotAddedTwice() {
        CompoundTag part = entry("gone_mod:part", 3);
        CompoundTag far = entry("gone_mod:far", 5);
        assertEquals(List.of(part, far), SavedStacks.takeUnread(carrying("Items", part, far), "Items", List.of(part)));
    }

    @Test
    void twoEqualEntriesTheItemCarriesAreBothKept() {
        CompoundTag part = entry("gone_mod:part", 3);
        assertEquals(List.of(part, part), SavedStacks.takeUnread(carrying("Items", part, part), "Items", List.of()));
    }

    @Test
    void anItemThatCarriesNothingOrOnlyOtherListsChangesNothing() {
        List<CompoundTag> kept = List.of(entry("gone_mod:part", 1));
        assertSame(kept, SavedStacks.takeUnread(null, "Items", kept));
        assertEquals(kept, SavedStacks.takeUnread(carrying("more_items", entry("gone_mod:far", 2)), "Items", kept));
    }
}
