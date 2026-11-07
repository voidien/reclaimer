package com.voidreclaimer.codex;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.codex.CodexCategory;
import com.voidreclaimer.api.codex.CodexEntry;
import com.voidreclaimer.api.milestone.Milestone;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;

/**
 * Which Codex pages a player has (docs/design/ui.md, "The Codex"): those whose milestone is reached, or that need none, by {@code order}
 * and then id. Both sides use it: the server for the {@code codex list} command, the client for the screen, from the synced registry
 * and the synced milestones. A page naming a milestone no pack has any more never shows, as that milestone is never reached. The Systems
 * list groups the pages under their categories ({@link #sections}).
 */
public final class Codex {
    static final Comparator<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> ORDER =
            Comparator.<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>>comparingInt(e -> e.getValue().order())
                    .thenComparing(e -> e.getKey().location());

    /** The lang key of the heading over pages with no category, or one no pack has. */
    public static final String OTHER = CodexCategory.key(VoidReclaimer.id("other"));

    /**
     * A heading in the Systems list and its pages, in their order.
     *
     * @param category the category, none for "Other"
     * @param title    what the heading says
     */
    public record Section(Optional<ResourceKey<CodexCategory>> category, Component title,
                          List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> pages) {
        public Section {
            pages = List.copyOf(pages);
        }
    }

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

    /** These pages, in their order, under the categories they name: by category order and then id, "Other" last; a heading with none of them is left out. */
    public static List<Section> sections(RegistryAccess access, List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> pages) {
        Map<ResourceKey<CodexCategory>, CodexCategory> categories = access.registry(VoidReclaimerRegistries.CODEX_CATEGORY)
                .map(registry -> registry.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)))
                .orElse(Map.of());
        return sections(categories, pages);
    }

    static List<Section> sections(Map<ResourceKey<CodexCategory>, CodexCategory> categories,
                                  List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> pages) {
        Map<ResourceKey<CodexCategory>, List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>>> grouped = new LinkedHashMap<>();
        List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> other = new ArrayList<>();
        for (Map.Entry<ResourceKey<CodexEntry>, CodexEntry> page : pages) {
            page.getValue().category().filter(categories::containsKey).ifPresentOrElse(
                    category -> grouped.computeIfAbsent(category, key -> new ArrayList<>()).add(page), () -> other.add(page));
        }
        List<Section> sections = new ArrayList<>();
        grouped.keySet().stream()
                .sorted(Comparator.<ResourceKey<CodexCategory>>comparingInt(key -> categories.get(key).order()).thenComparing(ResourceKey::location))
                .forEach(key -> sections.add(new Section(Optional.of(key), categories.get(key).title(key.location()), grouped.get(key))));
        if (!other.isEmpty()) {
            sections.add(new Section(Optional.empty(), Component.translatable(OTHER), other));
        }
        return List.copyOf(sections);
    }

    /** Whether a player with these milestones has the page. */
    public static boolean open(CodexEntry entry, Predicate<ResourceKey<Milestone>> reached) {
        return entry.after().map(reached::test).orElse(true);
    }
}
