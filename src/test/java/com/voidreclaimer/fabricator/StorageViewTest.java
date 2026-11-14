package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What the Storage tab shows of the storage: every item merged by item and data, with its count, most first ({@link StorageView}). */
class StorageViewTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static ItemStack of(net.minecraft.world.item.Item item, int count) {
        return new ItemStack(item, count);
    }

    @Test
    void anEmptyStorageHoldsNothing() {
        var view = StorageView.of(List.of(ItemStack.EMPTY, ItemStack.EMPTY));
        assertTrue(view.entries().isEmpty());
        assertEquals(0, view.kinds());
        assertFalse(view.truncated());
    }

    @Test
    void sameItemsInSeveralSlotsAreOneEntryWithTheirTotal() {
        var view = StorageView.of(List.of(of(Items.OAK_PLANKS, 64), of(Items.STICK, 3), of(Items.OAK_PLANKS, 20)));
        assertEquals(2, view.entries().size());
        assertEquals(Items.OAK_PLANKS, view.entries().get(0).stack().getItem());
        assertEquals(84L, view.entries().get(0).count());
        assertEquals(3L, view.entries().get(1).count());
    }

    @Test
    void itemsWithDifferentDataAreSeparateEntries() {
        ItemStack named = of(Items.OAK_PLANKS, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
        var view = StorageView.of(List.of(of(Items.OAK_PLANKS, 10), named));
        assertEquals(2, view.entries().size());
        assertEquals(10L, view.entries().get(0).count());
        assertFalse(view.entries().get(0).stack().has(DataComponents.CUSTOM_NAME));
        assertTrue(view.entries().get(1).stack().has(DataComponents.CUSTOM_NAME), "a named item is shown on its own, not left out as a job would");
    }

    @Test
    void theMostNumerousComeFirstAndTiesGoByItemId() {
        var view = StorageView.of(List.of(of(Items.STICK, 5), of(Items.APPLE, 5), of(Items.COBBLESTONE, 9)));
        assertEquals(Items.COBBLESTONE, view.entries().get(0).stack().getItem());
        assertEquals(Items.APPLE, view.entries().get(1).stack().getItem(), "minecraft:apple before minecraft:stick");
        assertEquals(Items.STICK, view.entries().get(2).stack().getItem());
    }

    @Test
    void manyFullStacksAddUp() {
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            slots.add(of(Items.COBBLESTONE, 64));
        }
        var view = StorageView.of(slots);
        assertEquals(1, view.entries().size());
        assertEquals(2560L, view.entries().get(0).count());
    }

    @Test
    void aCountPastAnIntIsKept() {
        // A big storage's slot can hold far more than a stack, and two of them more than an int: the count is a long all the way.
        var view = StorageView.of(List.of(of(Items.COBBLESTONE, Integer.MAX_VALUE), of(Items.COBBLESTONE, Integer.MAX_VALUE), of(Items.COBBLESTONE, 7)));
        assertEquals(1, view.entries().size());
        assertEquals(2L * Integer.MAX_VALUE + 7L, view.entries().get(0).count());
    }

    @Test
    void aCountFitsACellInFiveCharacters() {
        assertEquals(null, StorageView.countText(0));
        assertEquals(null, StorageView.countText(1));
        assertEquals("2", StorageView.countText(2));
        assertEquals("999", StorageView.countText(999));
        assertEquals("1k", StorageView.countText(1_000));
        assertEquals("1.2k", StorageView.countText(1_234));
        assertEquals("9.9k", StorageView.countText(9_999));
        assertEquals("10k", StorageView.countText(10_000));
        assertEquals("999k", StorageView.countText(999_999));
        assertEquals("1M", StorageView.countText(1_000_000));
        assertEquals("1.5M", StorageView.countText(1_550_000));
        assertEquals("12M", StorageView.countText(12_345_678));
        assertEquals("3000M", StorageView.countText(3_000_000_000L));
    }

    @Test
    void anEntryHoldsATemplateOfOne() {
        var entry = new StorageView.Entry(of(Items.OAK_PLANKS, 64), 640L);
        assertEquals(1, entry.stack().getCount());
        assertEquals(640L, entry.count());
    }
}
