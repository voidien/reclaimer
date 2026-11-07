package com.voidreclaimer.codex;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.codex.CodexEntry;
import com.voidreclaimer.api.milestone.Milestone;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;

/**
 * Which Codex pages a player has (docs/design/ui.md, "The Codex"): those whose milestone is reached, or that need none, by {@code order}
 * and then id. Both sides use it: the server for the {@code codex list} command, the client for the screen, from the synced registry
 * and the synced milestones. A page naming a milestone no pack has any more never shows, as that milestone is never reached.
 */
public final class Codex {
    static final Comparator<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> ORDER =
            Comparator.<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>>comparingInt(e -> e.getValue().order())
                    .thenComparing(e -> e.getKey().location());

    private Codex() {}

    /** Every page, in order, whether the player has it or not. */
    public static List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> ordered(RegistryAccess access) {
        return access.registry(VoidReclaimerRegistries.CODEX).map(registry -> registry.entrySet().stream().sorted(ORDER).toList())
                .orElse(List.of());
    }

    /** The pages a player with these milestones has, in order. */
    public static List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> visible(RegistryAccess access, Predicate<ResourceKey<Milestone>> reached) {
        return ordered(access).stream().filter(entry -> open(entry.getValue(), reached)).toList();
    }

    /** Whether a player with these milestones has the page. */
    public static boolean open(CodexEntry entry, Predicate<ResourceKey<Milestone>> reached) {
        return entry.after().map(reached::test).orElse(true);
    }
}
