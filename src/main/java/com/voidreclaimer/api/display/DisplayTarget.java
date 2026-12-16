package com.voidreclaimer.api.display;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import javax.annotation.Nullable;

/**
 * A kind of display a program on a CC: Tweaked computer can draw on through the {@code display} global (docs/design/ui.md, "Display scene
 * API"; docs/CC_PERIPHERALS.md, "The display API"), registered in {@code void_reclaimer:display_target} (a code registry, not synced): the
 * built-in {@code void_reclaimer:world}, the placer's view of the world through a HUD Link Mk II, and whatever an addon adds (a screen, a
 * sign). A program never names the kind: {@code display.list()} gives the names of the displays a computer can reach, {@code display.get}
 * a handle, and the handle's {@code getCapabilities()} says what it draws.
 *
 * <p>Every display keeps a scene of named <b>layers</b> of named <b>objects</b>: {@code setLayer} makes or changes a layer (its frame,
 * place, turn, scale, whether it is shown) and moves every object in it at once; {@code put} adds or replaces an object, {@code remove}
 * and {@code removeLayer} take them away, and {@code clear} takes everything the computer drew on this display away. An object keeps its
 * {@code layer, id} through every change. {@code putAll} puts many objects of one layer as one change (the {@code display-putall} PR). Each target keeps its own limits and rate (no shared pool), its own lifetime (what a computer
 * drew goes when it stops, at the latest), and sends its own changes to whoever sees it.
 *
 * <p><b>Threads.</b> {@link #names}, {@link #size} and every {@link Edit#apply} run on the server thread. The edit methods themselves run
 * on the computer's thread: read the program's table there (it is the target's own copy) and touch no world; hand back an {@link Edit}
 * that does the change. Before an edit method is called, the global has refused {@code unsupported} for an object {@code kind} or layer
 * {@code frame} given as text that is not in {@link #capabilities()}.
 *
 * <p><b>Answers.</b> An edit gives null when done, or the word a program reads after {@code false}: the reach's ({@code no_player},
 * {@code player_offline}, the target's own such as {@code no_mk2}), {@code stopped}, {@code too_fast}, a limit's, a name's or a table's.
 */
public interface DisplayTarget {
    /** What it draws. The same every time it is asked. */
    DisplayCapabilities capabilities();

    /** The names of the displays of this kind {@code computer} can reach now, in the order {@code display.list()} gives them; server thread. */
    List<String> names(DisplayComputer computer);

    /** The display {@code name}'s size as a program reads it, or null where it has none (the world); server thread. */
    @Nullable Map<String, Object> size(DisplayComputer computer, String name);

    /** Its limits as a program reads them, by name (the counts a computer may draw, its rate a second). Safe on any thread. */
    Map<String, Object> limits();

    /**
     * Its limits as {@code computer} reads them on the display {@code name}: {@link #limits()}, and what a display that counts its use adds
     * (the {@code "hud"} display: how much of its rows, gauges and waypoints the player's computers use now). Server thread.
     */
    default Map<String, Object> limits(DisplayComputer computer, String name) {
        return limits();
    }

    /**
     * Why {@code computer} reaches no display of this kind by {@code name} now, a word a program reads as {@code display.get}'s third value
     * after {@code nil, "no_display"} (the built-in ones: {@code no_player}, {@code player_offline}, {@code no_link}, {@code no_mk2}); null
     * when this kind has no display by that name. Server thread.
     */
    default @Nullable String unreached(DisplayComputer computer, String name) {
        return null;
    }

    /** Makes the layer {@code layer} or changes the fields {@code options} gives (null: none); fields left out keep their values. */
    Edit setLayer(DisplayComputer computer, String name, String layer, @Nullable Map<?, ?> options);

    /** Adds {@code object} to the layer {@code layer} as {@code id}, or in place of the one of that id. */
    Edit put(DisplayComputer computer, String name, String layer, String id, Map<?, ?> object);

    /**
     * Puts every object of {@code objects} (id to the program's table, in id order; at least one, at most {@link #mostInBatch()}) in the
     * layer {@code layer}, or in place of the one of its id, as <b>one change</b> toward the display's rate, and checked whole: when one is
     * refused, nothing changes and the answer names the first refused id in id order. Read the tables here, on the computer's thread, as
     * {@link #put} does. The built-in displays do it as one change; this default makes a {@link #put} of each in id order and stops at the
     * first refused one, each counted as a put is and what came before it kept, so an addon's display takes batches as it takes puts until
     * it does them whole.
     */
    default Batch putAll(DisplayComputer computer, String name, String layer, SortedMap<String, Map<?, ?>> objects) {
        List<Map.Entry<String, Edit>> edits = new ArrayList<>();
        objects.forEach((id, object) -> edits.add(Map.entry(id, put(computer, name, layer, id, object))));
        return () -> {
            for (Map.Entry<String, Edit> edit : edits) {
                String why = edit.getValue().apply();
                if (why != null) {
                    return new Refusal(why, edit.getKey());
                }
            }
            return null;
        };
    }

    /**
     * The most objects one {@code putAll} may carry, past which the global refuses the call with {@code too_many_objects} before this
     * target sees it: by default {@link #limits()}' {@code objects} when it gives a number, else {@link #MOST_IN_BATCH}. Any thread.
     */
    default int mostInBatch() {
        return limits().get("objects") instanceof Number most ? most.intValue() : MOST_IN_BATCH;
    }

    /** {@link #mostInBatch()} of a display whose limits give no {@code objects}. */
    int MOST_IN_BATCH = 256;

    /** Takes the object {@code id} out of the layer {@code layer}. */
    Edit remove(DisplayComputer computer, String name, String layer, String id);

    /** Takes the layer {@code layer} away with its objects. */
    Edit removeLayer(DisplayComputer computer, String name, String layer);

    /** Takes everything {@code computer} drew on the display {@code name} away. */
    Edit clear(DisplayComputer computer, String name);

    /** Why a {@code putAll} was refused, and the id of the object refused: null when the whole call was ({@code too_fast}, the reach's). */
    record Refusal(String why, @Nullable String id) {}

    /** One {@code putAll}, made on the server thread: null when done, or why not. */
    @FunctionalInterface
    interface Batch {
        @Nullable Refusal apply();

        /** A batch refused whole before it reached the server's state. */
        static Batch refused(String why) {
            return () -> new Refusal(why, null);
        }
    }

    /** One change, made on the server thread: null when done, or why not. */
    @FunctionalInterface
    interface Edit {
        @Nullable String apply();

        /** An edit refused before it reached the server's state. */
        static Edit refused(String why) {
            return () -> why;
        }
    }
}
