package com.voidreclaimer.compat.jei;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LockedRecipesTest {
    @Test
    void hidesEachLockedRecipeOnce() {
        LockedRecipes<String> recipes = new LockedRecipes<>();
        Set<String> locked = Set.of("drill", "frame");
        LockedRecipes.Change<String> first = recipes.update(List.of("thruster", "drill", "frame"), locked::contains);
        assertEquals(List.of("drill", "frame"), first.hide());
        assertTrue(first.unhide().isEmpty());
        assertTrue(recipes.update(List.of("thruster", "drill", "frame"), locked::contains).isEmpty(), "nothing changed, so JEI is told nothing");
        assertEquals(2, recipes.size());
    }

    @Test
    void showsARecipeAgainOnceUnlocked() {
        LockedRecipes<String> recipes = new LockedRecipes<>();
        recipes.update(List.of("drill", "frame"), recipe -> true);
        LockedRecipes.Change<String> change = recipes.update(List.of("drill", "frame"), "frame"::equals);
        assertTrue(change.hide().isEmpty());
        assertEquals(List.of("drill"), change.unhide());
        assertEquals(1, recipes.size());
    }

    @Test
    void showsARecipeThatIsGoneAndForgetsAllOnClear() {
        LockedRecipes<String> recipes = new LockedRecipes<>();
        recipes.update(List.of("drill", "frame"), recipe -> true);
        assertEquals(List.of("drill"), recipes.update(List.of("frame"), recipe -> true).unhide());
        recipes.clear();
        assertEquals(List.of("frame"), recipes.update(List.of("frame"), recipe -> true).hide(), "a new runtime hides everything again");
    }
}
