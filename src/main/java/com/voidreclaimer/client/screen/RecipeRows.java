package com.voidreclaimer.client.screen;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The Replicator screen's list rows for the keyboard and the narrator (UI 4.4): what a recipe row (a), a Journal row (b), a Fabricator row (c), a
 * queued job (d), a row of the body's socket tree (e) or a part's place beside it (f) says, how the arrow keys scroll a list at its ends, and where a job moves. Pure: the screen gives it the names and numbers.
 */
public final class RecipeRows {
    public static final String LOCKED = "narrator.void_reclaimer.recipe.locked";
    public static final String NEW = "narrator.void_reclaimer.recipe.new";
    public static final String COST = "narrator.void_reclaimer.recipe.cost";
    public static final String TIME = "narrator.void_reclaimer.recipe.time";
    public static final String POSITION = "narrator.void_reclaimer.recipe.position";
    public static final String JOURNAL_POSITION = "narrator.void_reclaimer.journal.position";
    public static final String FABRICATOR_POSITION = "narrator.void_reclaimer.fabricator.position";
    /** A queued job: what it makes, how far along it is, and where it is. */
    public static final String JOB = "narrator.void_reclaimer.queue.job";
    /** A row of the body's socket tree: the socket, the section in it, and where the row is. */
    public static final String SOCKET = "narrator.void_reclaimer.body.socket";
    /** Said after a socket whose details the panel shows. */
    public static final String SOCKET_OPEN = "narrator.void_reclaimer.body.open";
    /** A part's place beside the socket tree: where it is among the places shown. */
    public static final String PART = "narrator.void_reclaimer.body.part";
    /** A mount on the open section: its kind and the module on it, or {@link #EMPTY_MOUNT}. */
    public static final String MOUNT = "narrator.void_reclaimer.body.mount";
    public static final String EMPTY_MOUNT = "narrator.void_reclaimer.body.mount_empty";
    /** Said after the mount whose modules the panel lists, as Enter on it again closes the list. */
    public static final String CHOSEN = "narrator.void_reclaimer.body.chosen";
    /** A part in the inventory that fits: Enter installs it. */
    public static final String INSTALL = "narrator.void_reclaimer.body.install";
    /** A design that makes a part that fits: Enter queues it. */
    public static final String QUEUE = "narrator.void_reclaimer.body.queue";
    /** Under a queueable design's tooltip on the Body tab: one part, or a kit by its name and how many parts it makes. */
    public static final String CLICK_QUEUE = "body.void_reclaimer.click_queue";
    public static final String CLICK_QUEUE_KIT = "body.void_reclaimer.click_queue_kit";
    /** The Fabricator's own line for a recipe the body can't make now. */
    public static final String FABRICATOR_MISSING = "screen.void_reclaimer.fabricator.missing";
    /** Vanilla's own line for a focused button, in every language; ours may not name a fixed key (BoundKeysInTextTest). */
    public static final String USAGE = "narration.button.usage.focused";

    private RecipeRows() {}

    /**
     * Whether a key press on a focused design row is the Replicate key (i173, 2026-11-12; a binding since 2026-11-19): the press the
     * binding matches ({@code bound}), or, while the binding is still Ctrl+Enter ({@code unchanged}), Ctrl and the keypad's Enter too.
     * Plain Enter only chooses the design, and R is the key that closes the screen.
     */
    public static boolean replicateKey(boolean bound, boolean unchanged, int key, boolean control) {
        return bound || unchanged && control && key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER;
    }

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
            line.append(", ").append(Component.translatable(seconds == 1 ? TIME + "_one" : TIME, seconds));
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
     * What the narrator reads for the queued job at {@code index} of {@code count}: what it makes, how much of it is made
     * ({@code fraction}, 0 to 1, as a whole percent), and where it is in the queue (job 1 is being made). It says nothing of the key that
     * cancels it ({@link #cancels}), as our text may not name a fixed key.
     */
    public static Component job(int index, int count, Component name, float fraction) {
        return Component.translatable(JOB, name, Math.round(Math.clamp(fraction, 0f, 1f) * 100), index + 1, count);
    }

    /**
     * Where a searched list puts a row, lower first, both texts in lower case: 0 when the name is the typed text, 1 when the name starts
     * with it as whole words, 2 when it is a whole word elsewhere in the name, 3 when the name starts with it as part of a word, 4 for any
     * other match, or when nothing was typed (so an empty search keeps the list's own order). The Fabricator sorts by this before "can make
     * it". Replay of 2026-11-24 (n1124f-fab-search-whole-word): "press" listed five wooden Pressure Plates the body could make and no
     * Mechanical Press. Survival playthrough of 2026-12-20 (n1220c-da-fab-search-exact-first): "shaft" put Shaft fourth, under Auger
     * Shaft and Gantry Shaft, and "iron nugget" put Cast Iron Nugget over Iron Nugget.
     */
    public static int searchRank(String name, String typed) {
        if (typed.isEmpty()) {
            return 4;
        }
        if (name.equals(typed)) {
            return 0;
        }
        int rank = 4;
        for (int at = name.indexOf(typed); at >= 0; at = name.indexOf(typed, at + 1)) {
            int end = at + typed.length();
            boolean starts = at == 0 || !Character.isLetterOrDigit(name.charAt(at - 1));
            boolean ends = end == name.length() || !Character.isLetterOrDigit(name.charAt(end));
            if (at == 0 && ends) {
                return 1;
            }
            if (starts && ends) {
                rank = 2;
            } else if (at == 0) {
                rank = Math.min(rank, 3);
            }
        }
        return rank;
    }

    /**
     * Whether a key pressed on a focused job cancels it, as its "x" does: Delete or Backspace (the owner's answer of 2026-11-07). Enter
     * does nothing there, so a stray Enter can't lose a running job's progress.
     */
    public static boolean cancels(int key) {
        return key == org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE || key == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE;
    }

    /**
     * How long after a cancel the queue takes no other, in ms. The server's new queue is usually back between the two clicks of a
     * double-click (a frame or a tick, against 100 to 300 ms), so the second click would land on the job that moved up under the "x" and
     * name it rightly; only a pause stops it.
     */
    public static final long CANCEL_GAP_MS = 300;
    /** {@link #cancelTooSoon}'s "no cancel yet". */
    public static final long NO_CANCEL = Long.MIN_VALUE;

    /** Whether a cancel at {@code now} comes too soon after the one at {@code last} ({@link #NO_CANCEL} for none), both in ms. */
    public static boolean cancelTooSoon(long last, long now) {
        return last != NO_CANCEL && now >= last && now - last < CANCEL_GAP_MS;
    }

    /**
     * What the narrator reads for the socket tree's row at {@code index} of {@code count} (UI 4.4e): the socket's name, the section in it
     * ({@code section}, the panel's "no section" line when empty), that its details are shown when {@code open}, then where the row is.
     */
    public static Component socket(int index, int count, Component name, Component section, boolean open) {
        MutableComponent line = Component.translatable(SOCKET, name, section, index + 1, count);
        return open ? line.append(". ").append(Component.translatable(SOCKET_OPEN)) : line;
    }

    /**
     * What the narrator reads for the mount at {@code index} of the {@code count} part places shown (UI 4.4f): its kind, the module on it
     * ({@code module} null when empty), that its modules are listed when {@code chosen}, then where it is.
     */
    public static Component mount(int index, int count, Component kind, @Nullable Component module, boolean chosen) {
        MutableComponent line = Component.translatable(MOUNT, kind, module == null ? Component.translatable(EMPTY_MOUNT) : module);
        if (chosen) {
            line.append(". ").append(Component.translatable(CHOSEN));
        }
        return at(line, index, count);
    }

    /**
     * What the narrator reads for an inventory part at {@code index} of {@code count} (UI 4.4f): "Install" and its name, or its name and
     * why it can't go in ({@code blocked}, the panel's own reason) when it can't, then where it is.
     */
    public static Component install(int index, int count, Component name, @Nullable Component blocked) {
        return at(blocked == null ? Component.translatable(INSTALL, name) : name.copy().append(". ").append(blocked), index, count);
    }

    /** What the narrator reads for a design that makes a part that fits, at {@code index} of {@code count} (UI 4.4f). */
    public static Component queue(int index, int count, Component name) {
        return at(Component.translatable(QUEUE, name), index, count);
    }

    /**
     * The line under a queueable design's tooltip on the Body tab. A design that makes several items (a kit) is drawn as its first
     * part, so the line names the design and counts what it makes: a click on what looks like a Colossus Torso queues the Colossus Core
     * Kit (seen in the playtest of 2026-11-23, where the row showed each hull twice).
     */
    public static Component queueHint(Component design, int items) {
        return items > 1 ? Component.translatable(CLICK_QUEUE_KIT, design, items) : Component.translatable(CLICK_QUEUE);
    }

    private static Component at(MutableComponent line, int index, int count) {
        return line.append(". ").append(Component.translatable(PART, index + 1, count));
    }

    /**
     * Where Shift with Up ({@code down} false) or Down moves the queued job at {@code index} of {@code size}: one place, as a drag would,
     * never in front of the job being made (0), which itself never moves; -1 when it can't move that way.
     */
    public static int moveTo(int index, int size, boolean down) {
        int target = down ? index + 1 : index - 1;
        return index >= 1 && index < size && target >= 1 && target < size ? target : -1;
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
