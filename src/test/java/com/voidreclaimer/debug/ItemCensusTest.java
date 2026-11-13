package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

class ItemCensusTest {
    private static final String STONE = "minecraft:stone";
    private static final String DIRT = "minecraft:dirt";
    private static final String GOLD = "minecraft:gold_ingot";

    @Test
    void twoPlacesAddUp() {
        ItemCensus both = new ItemCensus(Map.of(STONE, 3, DIRT, 1)).plus(new ItemCensus(Map.of(STONE, 2)));
        assertEquals(Map.of(STONE, 5, DIRT, 1), both.counts());
        assertEquals(6, both.total());
    }

    @Test
    void aChangeSaysWhatAppearedAndWhatVanished() {
        ItemCensus before = new ItemCensus(Map.of(STONE, 3, DIRT, 1));
        ItemCensus after = new ItemCensus(Map.of(STONE, 5, GOLD, 2));
        assertEquals(Map.of(STONE, 2, GOLD, 2, DIRT, -1), after.since(before));
    }

    @Test
    void nothingChangedSaysNothing() {
        ItemCensus same = new ItemCensus(Map.of(STONE, 3));
        assertTrue(new ItemCensus(Map.of(STONE, 3)).since(same).isEmpty());
    }

    @Test
    void changesComeInAFixedOrder() {
        ItemCensus after = new ItemCensus(Map.of(STONE, 1, DIRT, 1, GOLD, 1));
        assertEquals(List.of(DIRT, GOLD, STONE), List.copyOf(after.since(new ItemCensus(Map.of())).keySet()));
    }

    private static CompoundTag saved(String id, int count) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        if (count != 1) {
            item.putInt("count", count);  // a stack of one is saved with no count
        }
        return item;
    }

    private static Map<String, Integer> unread(net.minecraft.nbt.Tag... tags) {
        Map<String, Integer> counts = new HashMap<>();
        for (net.minecraft.nbt.Tag tag : tags) {
            ItemCensus.addUnread(counts, tag);
        }
        return counts;
    }

    @Test
    void anUnreadStackIsCountedByItsIdBehindTheMarkAndAMissingCountIsOne() {
        assertEquals(Map.of("unread gone_mod:thing", 4), unread(saved("gone_mod:thing", 3), saved("gone_mod:thing", 1)));
        assertEquals("unread ", ItemCensus.UNREAD);
    }

    @Test
    void anEntryThatHoldsAnItemCountsTheItemOnceAndNotItsSocketOrMount() {
        CompoundTag section = new CompoundTag();
        section.putString("socket", "hull_front");
        section.put("item", saved("gone_mod:hull", 2));
        CompoundTag module = new CompoundTag();
        CompoundTag mount = new CompoundTag();
        mount.putString("socket", "rotor");
        mount.putString("kind", "thruster");
        mount.putInt("index", 0);
        module.put("mount", mount);
        module.put("item", saved("gone_mod:thruster", 1));
        assertEquals(Map.of("unread gone_mod:hull", 2), unread(section));
        assertEquals(Map.of("unread gone_mod:thruster", 1), unread(module));
    }

    @Test
    void whatAnUnreadStacksComponentsHoldIsNotCountedAgain() {
        CompoundTag crate = saved("gone_mod:crate", 1);
        CompoundTag components = new CompoundTag();
        ListTag contents = new ListTag();
        contents.add(saved("minecraft:stone", 5));
        components.put("gone_mod:contents", contents);
        crate.put("components", components);
        assertEquals(Map.of("unread gone_mod:crate", 1), unread(crate), "a stack counts once, as a readable one does");
    }

    @Test
    void aListOfUnreadItemsAddsUp() {
        ListTag list = new ListTag();
        list.add(saved("gone_mod:a", 2));
        list.add(saved("gone_mod:b", 1));
        list.add(saved("gone_mod:a", 3));
        assertEquals(Map.of("unread gone_mod:a", 5, "unread gone_mod:b", 1), unread(list));
    }

    @Test
    void aJobThatCannotBeReadCountsWhatItTookAndNotWhatItMakes() {
        CompoundTag job = new CompoundTag();
        job.putString("recipe", "Not An Id!");
        ListTag took = new ListTag();
        took.add(saved("minecraft:cobblestone", 2));
        took.add(saved("gone_mod:paid", 1));
        job.put("items", took);
        ListTag made = new ListTag();
        made.add(saved("gone_mod:made", 4));
        job.put("results", made);
        Map<String, Integer> counts = new HashMap<>();
        ItemCensus.addUnreadJob(counts, job);
        assertEquals(Map.of("unread minecraft:cobblestone", 2, "unread gone_mod:paid", 1), counts);
    }

    @Test
    void tagsWithNoItemInThemCountNothing() {
        CompoundTag entry = new CompoundTag();
        entry.putString("socket", "hull_front");
        entry.putInt("index", 3);
        assertTrue(unread(entry, StringTag.valueOf("gone_mod:thing"), new ListTag(), new CompoundTag()).isEmpty());
        ItemCensus.addUnread(new HashMap<>(), null);
    }

    @Test
    void aChangeNamesWhatAGoneModHolds() {
        ItemCensus before = new ItemCensus(Map.of(STONE, 1));
        ItemCensus after = new ItemCensus(Map.of(STONE, 1, "unread gone_mod:thing", 2));
        assertEquals(Map.of("unread gone_mod:thing", 2), after.since(before));
    }
}
