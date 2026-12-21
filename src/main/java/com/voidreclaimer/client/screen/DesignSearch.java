package com.voidreclaimer.client.screen;

import java.util.Locale;

/**
 * What the Replicator's search box lets through (idea n1121b-replicator-search): with nothing typed, every design of the open
 * category; with something typed, the unlocked designs whose name has every typed word in it, in any order and any case. A locked
 * design is drawn as "???", so a search never shows one: it would give its name away. Pure, for the unit test.
 */
final class DesignSearch {
    private DesignSearch() {}

    /** Whether a design named {@code name} stays in the list with {@code typed} in the box. */
    static boolean shows(String typed, boolean unlocked, String name) {
        String wanted = typed.trim();
        if (wanted.isEmpty()) {
            return true;
        }
        if (!unlocked) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String word : wanted.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!lower.contains(word)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Where a searched design sits, lower first (idea n1220c-idea-replicator-search-rank, the owner's Build it of 2026-12-20): the
     * Fabricator's order ({@link RecipeRows#searchRank}), the name that is the typed text first, then names starting with it, then names with
     * it as a whole word. With nothing typed every design ranks the same, so the list keeps its own order.
     */
    static int rank(String typed, String name) {
        return RecipeRows.searchRank(name.toLowerCase(Locale.ROOT), typed.trim().toLowerCase(Locale.ROOT));
    }
}
