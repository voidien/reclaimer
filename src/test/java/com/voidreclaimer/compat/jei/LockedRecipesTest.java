package com.voidreclaimer.compat.jei;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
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

    @Test
    void anUpdateIsDueOnlyWhenTheMilestonesOrTheGameModeChange() {
        LockedRecipes<String> recipes = new LockedRecipes<>();
        List<String> unlocked = List.of("first_light");
        assertTrue(recipes.changed(unlocked, false), "never brought up to date");
        recipes.seen(unlocked, false);
        assertFalse(recipes.changed(unlocked, false), "the same list");
        assertFalse(recipes.changed(new ArrayList<>(unlocked), false), "a new sync with the same milestones");
        assertTrue(recipes.changed(List.of("first_light", "drill"), false), "a milestone arrived");
        assertTrue(recipes.changed(unlocked, true), "creative shows every recipe");
        recipes.clear();
        assertTrue(recipes.changed(unlocked, false), "a new JEI runtime starts over");
    }

    @Test
    void creativeShowsEveryRecipe() {
        assertTrue(LockedRecipes.hides(false, false), "locked in survival");
        assertFalse(LockedRecipes.hides(false, true), "unlocked");
        assertFalse(LockedRecipes.hides(true, false), "locked, but in creative");
        LockedRecipes<String> recipes = new LockedRecipes<>();
        Set<String> unlocked = Set.of("thruster");
        recipes.update(List.of("thruster", "drill"), recipe -> LockedRecipes.hides(false, unlocked.contains(recipe)));
        LockedRecipes.Change<String> change = recipes.update(List.of("thruster", "drill"), recipe -> LockedRecipes.hides(true, unlocked.contains(recipe)));
        assertEquals(List.of("drill"), change.unhide(), "turning creative shows the locked drill");
        assertEquals(0, recipes.size());
    }
}
