package com.voidreclaimer.compat.jei;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The recipes JEI has been told to hide because the player has not unlocked them, so each check only tells JEI what changed (UI 4.6b).
 * It holds no JEI types, so it is tested without JEI.
 *
 * @param <T> the recipe JEI shows
 */
final class LockedRecipes<T> {
    private final Set<T> hidden = new HashSet<>();

    /** What to tell JEI: the recipes to hide now, and the ones to show again. */
    record Change<T>(List<T> hide, List<T> unhide) {
        boolean isEmpty() {
            return hide.isEmpty() && unhide.isEmpty();
        }
    }

    /**
     * Brings the hidden set up to date: every recipe in {@code all} that is {@code locked} is hidden, and every other recipe that was hidden
     * is shown again, including one that is gone from {@code all}.
     */
    Change<T> update(Collection<T> all, Predicate<T> locked) {
        List<T> hide = new ArrayList<>();
        Set<T> nowLocked = new HashSet<>();
        for (T recipe : all) {
            if (locked.test(recipe)) {
                nowLocked.add(recipe);
                if (hidden.add(recipe)) {
                    hide.add(recipe);
                }
            }
        }
        List<T> unhide = new ArrayList<>();
        hidden.removeIf(recipe -> {
            if (nowLocked.contains(recipe)) {
                return false;
            }
            unhide.add(recipe);
            return true;
        });
        return new Change<>(hide, unhide);
    }

    /** Forgets every hidden recipe, for a new JEI runtime, which starts with none hidden. */
    void clear() {
        hidden.clear();
    }

    /** How many recipes are hidden now. */
    int size() {
        return hidden.size();
    }
}
