package com.voidreclaimer.client.input;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nullable;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;

/**
 * Which keys the Codex's Controls marks as clashing (the UI redo, plan step 3; docs/design/ui.md, "Redo (2026-12)"): two keys on the same
 * key and modifier whose contexts can be active together, so one press fires both. NeoForge's own Controls screen marks any two keys on one
 * key red whatever their contexts; this asks the contexts, so Q rolling the body ({@link SeatKeyContext#BODY}) and Q rolling the ship
 * ({@link SeatKeyContext#HELM}) don't clash. A pair still on the defaults this mod ships, between its own keys and vanilla's, is left out:
 * those shares are meant, each listed with why in {@code KeyDefaultsTest}. Plain values, so a unit test checks it.
 */
public final class KeyClashes {
    /** Vanilla's key categories (1.21.1's {@code KeyMapping}): keys there and this mod's are the ones whose default shares are vetted. */
    public static final Set<String> VANILLA_CATEGORIES = Set.of("key.categories.movement", "key.categories.misc", "key.categories.multiplayer",
            "key.categories.gameplay", "key.categories.ui", "key.categories.inventory", "key.categories.creative");

    /**
     * A key as bound now: its name, where it acts, its modifier and key (each compared with {@code equals}; a null key is unbound), whether
     * it is on its default, and whether its default shares are vetted (this mod's keys and vanilla's).
     */
    public record Bound(String name, IKeyConflictContext context, @Nullable Object modifier, @Nullable Object key, boolean onDefault,
                        boolean vetted) {}

    private KeyClashes() {}

    /** Whether keys in these two contexts can both be active at once (either says it conflicts with the other). */
    public static boolean together(IKeyConflictContext first, IKeyConflictContext second) {
        return first.conflicts(second) || second.conflicts(first);
    }

    /** Whether one press of {@code first}'s key would also fire {@code second}, and the share is not one of the vetted defaults. */
    public static boolean clash(Bound first, Bound second) {
        if (first.key() == null || !first.key().equals(second.key()) || !Objects.equals(first.modifier(), second.modifier())
                || !together(first.context(), second.context())) {
            return false;
        }
        return !(first.onDefault() && second.onDefault() && first.vetted() && second.vetted());
    }

    /** For each key that clashes with any other, the names of those it clashes with, in the order given. */
    public static Map<String, List<String>> of(List<Bound> keys) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (int i = 0; i < keys.size(); i++) {
            for (int j = i + 1; j < keys.size(); j++) {
                Bound first = keys.get(i);
                Bound second = keys.get(j);
                if (clash(first, second)) {
                    out.computeIfAbsent(first.name(), name -> new ArrayList<>()).add(second.name());
                    out.computeIfAbsent(second.name(), name -> new ArrayList<>()).add(first.name());
                }
            }
        }
        return out;
    }

    /** The short tag a key's row carries: "helm" for a key that acts only at a Helm, "body" for one that acts only away from it, else none. */
    public static String where(IKeyConflictContext context) {
        return context == SeatKeyContext.HELM ? "helm" : context == SeatKeyContext.BODY ? "body" : "";
    }
}
