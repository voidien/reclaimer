package com.voidreclaimer.client.screen;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The Replicator screen's list rows for the keyboard and the narrator (UI 4.4): what a recipe row (a), a Journal row (b) or a Fabricator row (c) says, and how
 * the arrow keys scroll a list at its ends. Pure: the screen gives it the names and numbers.
 */
public final class RecipeRows {
    public static final String LOCKED = "narrator.void_reclaimer.recipe.locked";
    public static final String NEW = "narrator.void_reclaimer.recipe.new";
    public static final String COST = "narrator.void_reclaimer.recipe.cost";
    public static final String TIME = "narrator.void_reclaimer.recipe.time";
    public static final String POSITION = "narrator.void_reclaimer.recipe.position";
    public static final String JOURNAL_POSITION = "narrator.void_reclaimer.journal.position";
    public static final String FABRICATOR_POSITION = "narrator.void_reclaimer.fabricator.position";
    /** The Fabricator's own line for a recipe the body can't make now. */
    public static final String FABRICATOR_MISSING = "screen.void_reclaimer.fabricator.missing";
    /** Vanilla's own line for a focused button, in every language; ours may not name a fixed key (BoundKeysInTextTest). */
    public static final String USAGE = "narration.button.usage.focused";

    private RecipeRows() {}

    /**
     * What the narrator reads for the row at {@code index} of {@code count}: an unlocked design's name, whether it is new, its cost
     * (each part as {@link #COST} gives it) and its time; a locked one ({@code name} null) says it is locked and what unlocks it, never
     * the "???" the row shows. Where the row is in the list comes last, as the name matters most.
     */
    public static Component narration(int index, int count, @Nullable Component name, boolean fresh, List<Component> cost, int seconds,
                                      Component hint) {
        MutableComponent line;
        if (name == null) {
            line = Component.translatable(LOCKED, hint);
        } else {
            line = name.copy();
            if (fresh) {
                line.append(". ").append(Component.translatable(NEW));
            }
            for (Component part : cost) {
                line.append(", ").append(part);
            }
            line.append(", ").append(Component.translatable(TIME, seconds));
        }
        return line.append(". ").append(Component.translatable(POSITION, index + 1, count));
    }

    /**
     * What the narrator reads for the Journal's row at {@code index} of {@code count}: the log's title, then where it is. The open log's
     * text the screen adds as the row's hint.
     */
    public static Component journal(int index, int count, Component title) {
        return title.copy().append(". ").append(Component.translatable(JOURNAL_POSITION, index + 1, count));
    }

    /**
     * What the narrator reads for the Fabricator's row at {@code index} of {@code count}: the lines its tooltip shows ({@code lines}, the
     * result first, without the line on what a click does), that the body can't make it when {@code can} is false, then where it is.
     */
    public static Component fabricator(int index, int count, List<Component> lines, boolean can) {
        MutableComponent line = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                line.append(", ");
            }
            line.append(lines.get(i));
        }
        if (!can) {
            line.append(". ").append(Component.translatable(FABRICATOR_MISSING));
        }
        return line.append(". ").append(Component.translatable(FABRICATOR_POSITION, index + 1, count));
    }

    /**
     * The list's scroll after an arrow key on visible row {@code slot} of {@code visible}: down from the last row scrolls one on while
     * there are more, up from the first scrolls one back; anywhere else it stays, and the key moves the focus instead.
     */
    public static int scrollAfter(int slot, int scroll, int visible, int count, boolean down) {
        if (down && slot == visible - 1 && scroll + visible < count) {
            return scroll + 1;
        }
        if (!down && slot == 0 && scroll > 0) {
            return scroll - 1;
        }
        return scroll;
    }

    /** Where a list shows an entry: its scroll, and the visible row the entry is on. */
    public record Place(int scroll, int slot) {}

    /**
     * Where the list scrolls when the entry the keyboard was on, on visible row {@code slot}, has moved to {@code index} of {@code count}
     * after a sort: on the same row if the list can scroll that far, else as near as its ends allow, so the focus moves with the entry.
     */
    public static Place follow(int index, int slot, int visible, int count) {
        int scroll = Math.clamp(index - slot, 0, Math.max(0, count - visible));
        return new Place(scroll, index - scroll);
    }
}
