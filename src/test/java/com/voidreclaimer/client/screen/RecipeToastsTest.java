package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Which toasts the recipe toast rule drops (idea n1121h-recipe-toast). */
class RecipeToastsTest {
    @Test
    void theRecipeToastIsDroppedUnlessTheOptionShowsIt() {
        assertTrue(RecipeToasts.hides(true, false), "the recipe toast is hidden by default");
        assertFalse(RecipeToasts.hides(true, true), "the option shows it again");
    }

    @Test
    void noOtherToastIsDropped() {
        assertFalse(RecipeToasts.hides(false, false), "an advancement or milestone toast is not ours to hide");
        assertFalse(RecipeToasts.hides(false, true));
    }
}
