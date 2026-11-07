package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Which of a recipe's slots JEI's "+" shows red from the Fabricator: the ones the body is short of ({@link Fabricator#shortOf}). */
class FabricatorShortOfTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<ItemStack> shows(net.minecraft.world.item.Item... items) {
        return java.util.Arrays.stream(items).map(ItemStack::new).toList();
    }

    @Test
    void aSlotIsShortWhenItsIngredientIsShort() {
        List<Fabricator.Need> needs = List.of(new Fabricator.Need(Ingredient.of(Items.IRON_INGOT), 3, 1),
                new Fabricator.Need(Ingredient.of(Items.STICK), 2, 2));
        assertTrue(Fabricator.shortOf(needs, shows(Items.IRON_INGOT)), "iron: 1 of 3 held");
        assertFalse(Fabricator.shortOf(needs, shows(Items.STICK)), "sticks: both held");
    }

    @Test
    void aSlotShowingManyItemsIsShortOnlyWhenOneShortIngredientTakesThemAll() {
        // A tag of planks, short; the slot cycles through two of them.
        List<Fabricator.Need> needs = List.of(new Fabricator.Need(Ingredient.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS), 4, 0));
        assertTrue(Fabricator.shortOf(needs, shows(Items.OAK_PLANKS, Items.BIRCH_PLANKS)), "both planks belong to the short kind");
        assertFalse(Fabricator.shortOf(needs, shows(Items.OAK_PLANKS, Items.STONE)), "stone is no plank, so another kind fills that slot");
    }

    @Test
    void anEmptySlotOrNoNeedsIsNeverShort() {
        List<Fabricator.Need> needs = List.of(new Fabricator.Need(Ingredient.of(Items.IRON_INGOT), 3, 0));
        assertFalse(Fabricator.shortOf(needs, List.of()), "an empty slot");
        assertFalse(Fabricator.shortOf(List.of(), shows(Items.IRON_INGOT)), "nothing needed");
    }
}
