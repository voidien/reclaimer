package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.Test;

/** Known issue kept-unread-other-keys: what an item carried under keys a block has no list for is kept, and only that. */
class SavedStacksOtherKeysTest {
    private static final KeepsUnread TWO_LISTS = () -> List.of(
            new KeepsUnread.KeptList("Items", entry -> entry, List::of, list -> {}),
            new KeepsUnread.KeptList("more_items", entry -> entry.getCompound("item"), List::of, list -> {}));

    private static ListTag one(String id) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        item.putInt("count", 1);
        ListTag list = new ListTag();
        list.add(item);
        return list;
    }

    @Test
    void theKeysABlockHasNoListForAreKeptWithWhatTheyHold() {
        CompoundTag carried = new CompoundTag();
        carried.put("Items", one("gone_mod:part"));
        carried.put("more_items", one("gone_mod:gear"));
        carried.put("kept_by_a_later_version", one("gone_mod:plate"));
        carried.put("an_addons_list", one("gone_mod:rod"));
        CompoundTag other = SavedStacks.otherKeys(CustomData.of(carried), TWO_LISTS).orElseThrow().copyTag();
        assertEquals(Set.of("kept_by_a_later_version", "an_addons_list"), other.getAllKeys());
        assertEquals(one("gone_mod:plate"), other.getList("kept_by_a_later_version", 10));
    }

    @Test
    void onlyTheBlocksOwnKeysOrNothingCarriedKeepNothing() {
        CompoundTag own = new CompoundTag();
        own.put("Items", one("gone_mod:part"));
        assertTrue(SavedStacks.otherKeys(CustomData.of(own), TWO_LISTS).isEmpty());
        assertTrue(SavedStacks.otherKeys(null, TWO_LISTS).isEmpty());
        assertTrue(SavedStacks.otherKeys(CustomData.of(new CompoundTag()), TWO_LISTS).isEmpty());
    }

    @Test
    void anEmptyListUnderAnotherKeyIsLetGo() {
        CompoundTag carried = new CompoundTag();
        carried.put("Items", one("gone_mod:part"));
        carried.put("kept_by_a_later_version", new ListTag());
        assertTrue(SavedStacks.otherKeys(CustomData.of(carried), TWO_LISTS).isEmpty());
    }

    @Test
    void aValueOfAnotherShapeUnderTheBlocksOwnKeyIsKeptAsItIs() {
        CompoundTag carried = new CompoundTag();
        CompoundTag notAList = new CompoundTag();
        notAList.putString("id", "gone_mod:part");
        carried.put("Items", notAList);
        carried.put("more_items", one("gone_mod:gear"));
        CompoundTag other = SavedStacks.otherKeys(CustomData.of(carried), TWO_LISTS).orElseThrow().copyTag();
        assertEquals(Set.of("Items"), other.getAllKeys());
        assertEquals(notAList, other.getCompound("Items"));
    }
}
