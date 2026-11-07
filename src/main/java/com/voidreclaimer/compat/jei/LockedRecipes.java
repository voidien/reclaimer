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
    /** The milestones and game mode the hidden set was last brought up to date for; null: not yet. */
    private List<?> seenUnlocked;
    private boolean seenCreative;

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

    /** Whether JEI hides a Replicator recipe: one not unlocked, except in creative, where every recipe shows (the owner's answer of 2026-11-07). */
    static boolean hides(boolean creative, boolean unlocked) {
        return !creative && !unlocked;
    }

    /**
     * Whether the player's milestones or game mode differ from the ones {@link #seen} was last told, so the hidden set needs an update;
     * true before the first. A sync brings a new list each time, so the same list is skipped without comparing its contents.
     */
    boolean changed(List<?> unlocked, boolean creative) {
        return seenUnlocked == null || creative != seenCreative || unlocked != seenUnlocked && !unlocked.equals(seenUnlocked);
    }

    /** Remembers the milestones and game mode an update was made for. */
    void seen(List<?> unlocked, boolean creative) {
        seenUnlocked = unlocked;
        seenCreative = creative;
    }

    /** Forgets every hidden recipe, for a new JEI runtime, which starts with none hidden, and what it was hidden for. */
    void clear() {
        hidden.clear();
        seenUnlocked = null;
    }

    /** How many recipes are hidden now. */
    int size() {
        return hidden.size();
    }
}
