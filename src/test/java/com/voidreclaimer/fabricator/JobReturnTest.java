package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Where a cancelled job's items go back to: what the storage paid into the storage, the rest to whoever cancels ({@link JobReturn}). */
class JobReturnTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static ItemStack of(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @Test
    void aJobTheStorageDidNotPayGivesEverythingToTheBody() {
        var split = JobReturn.split(List.of(of(Items.OAK_PLANKS, 2)), List.of());
        assertTrue(split.storage().isEmpty());
        assertEquals(2, count(split.body(), Items.OAK_PLANKS));
    }

    @Test
    void theStoragePartGoesBackAndTheBodyKeepsTheRest() {
        var split = JobReturn.split(List.of(of(Items.OAK_PLANKS, 3), of(Items.STICK, 1)), List.of(of(Items.OAK_PLANKS, 2)));
        assertEquals(2, count(split.storage(), Items.OAK_PLANKS));
        assertEquals(0, count(split.storage(), Items.STICK));
        assertEquals(1, count(split.body(), Items.OAK_PLANKS));
        assertEquals(1, count(split.body(), Items.STICK));
    }

    @Test
    void anItemTheJobTookInSeveralStacksIsSplitAcrossThem() {
        // One plank from the body's slot, two from a chest's: the job's list has them as two stacks.
        var split = JobReturn.split(List.of(of(Items.OAK_PLANKS, 1), of(Items.OAK_PLANKS, 2)), List.of(of(Items.OAK_PLANKS, 2)));
        assertEquals(2, count(split.storage(), Items.OAK_PLANKS));
        assertEquals(1, count(split.body(), Items.OAK_PLANKS));
    }

    @Test
    void neverMoreThanTheJobTookGoesToTheStorage() {
        var split = JobReturn.split(List.of(of(Items.OAK_PLANKS, 2)), List.of(of(Items.OAK_PLANKS, 5)));
        assertEquals(2, count(split.storage(), Items.OAK_PLANKS), "a saved list that says more than the job took cannot make items");
        assertTrue(split.body().isEmpty());
        var twice = JobReturn.split(List.of(of(Items.OAK_PLANKS, 2)), List.of(of(Items.OAK_PLANKS, 2), of(Items.OAK_PLANKS, 2)));
        assertEquals(2, count(twice.storage(), Items.OAK_PLANKS), "the same stack twice is still only what the job took");
    }

    @Test
    void anItemTheJobNeverTookCannotBeNamedIntoExistence() {
        var split = JobReturn.split(List.of(of(Items.OAK_PLANKS, 2)), List.of(of(Items.DIAMOND, 3)));
        assertTrue(split.storage().isEmpty());
        assertEquals(2, count(split.body(), Items.OAK_PLANKS));
    }

    @Test
    void itemsWithDifferentDataAreNotTheSameItem() {
        ItemStack named = of(Items.OAK_PLANKS, 1);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
        var split = JobReturn.split(List.of(named, of(Items.OAK_PLANKS, 1)), List.of(of(Items.OAK_PLANKS, 1)));
        assertEquals(1, split.storage().size());
        assertTrue(split.storage().get(0).getComponentsPatch().isEmpty(), "the plain plank went back, not the named one");
        assertEquals(1, split.body().size());
        assertTrue(split.body().get(0).has(DataComponents.CUSTOM_NAME), "the named plank stays with the body");
    }

    @Test
    void whatIsSplitAddsUpAndTheArgumentsAreNotChanged() {
        List<ItemStack> paid = List.of(of(Items.OAK_PLANKS, 3), of(Items.STICK, 2), of(Items.OAK_PLANKS, 1));
        List<ItemStack> fromStorage = List.of(of(Items.OAK_PLANKS, 2), of(Items.STICK, 2));
        var split = JobReturn.split(paid, fromStorage);
        assertEquals(4, count(split.storage(), Items.OAK_PLANKS) + count(split.body(), Items.OAK_PLANKS));
        assertEquals(2, count(split.storage(), Items.STICK) + count(split.body(), Items.STICK));
        assertEquals(3, paid.get(0).getCount());
        assertEquals(2, fromStorage.get(0).getCount());
        assertTrue(split.body().stream().noneMatch(ItemStack::isEmpty), "no empty stack is left in the body's part");
    }
}
