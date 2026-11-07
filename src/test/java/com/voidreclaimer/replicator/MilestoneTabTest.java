package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The milestone tab (ModAdvancementProvider, docs/design/ui.md "Advancements"): every built-in milestone has an advancement met by the
 * {@code void_reclaimer:milestone} trigger naming it, and the tree hangs together from its root. Reads the generated data, so it needs
 * no game; run runData after changing the provider.
 */
class MilestoneTabTest {
    private static final Path DATA = root().resolve("src/generated/resources/data/void_reclaimer");
    private static final Path MILESTONES = DATA.resolve("void_reclaimer/milestone");
    private static final Path TAB = DATA.resolve("advancement/milestones");
    private static final String ROOT = "void_reclaimer:milestones/root";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The tab's advancements by id. */
    private static Map<String, JsonObject> tab() {
        Map<String, JsonObject> tab = new HashMap<>();
        try (Stream<Path> files = Files.list(TAB)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                String name = file.getFileName().toString();
                tab.put("void_reclaimer:milestones/" + name.substring(0, name.length() - 5),
                        JsonParser.parseString(Files.readString(file)).getAsJsonObject());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return tab;
    }

    /** The milestones an advancement's criteria name through the milestone trigger. */
    private static List<String> mirrored(JsonObject advancement) {
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, JsonElement> criterion : advancement.getAsJsonObject("criteria").entrySet()) {
            JsonObject body = criterion.getValue().getAsJsonObject();
            if ("void_reclaimer:milestone".equals(body.get("trigger").getAsString())) {
                String milestone = body.getAsJsonObject("conditions").get("milestone").getAsString();
                names.add(milestone.contains(":") ? milestone : "void_reclaimer:" + milestone);
            }
        }
        return names;
    }

    @Test
    void everyMilestoneHasAnAdvancement() throws IOException {
        Set<String> mirrored = new TreeSet<>();
        tab().values().forEach(advancement -> mirrored.addAll(mirrored(advancement)));
        Set<String> missing = new TreeSet<>();
        try (Stream<Path> files = Files.list(MILESTONES)) {
            files.map(f -> f.getFileName().toString())
                    .filter(name -> name.endsWith(".json"))
                    .map(name -> "void_reclaimer:" + name.substring(0, name.length() - 5))
                    .filter(id -> !mirrored.contains(id))
                    .forEach(missing::add);
        }
        assertEquals(Set.of(), missing, "milestones with no advancement in the tab (add them to ModAdvancementProvider and run runData)");
    }

    @Test
    void theTreeHangsFromItsRootAndShowsNoToasts() {
        Map<String, JsonObject> tab = tab();
        JsonObject root = tab.get(ROOT);
        assertTrue(root != null && !root.has("parent"), "the tab's root is milestones/root, with no parent");
        assertEquals(List.of("void_reclaimer:awakening"), mirrored(root), "the root stands for Awakening");
        assertTrue(root.getAsJsonObject("display").has("background"), "the root gives the tab its background");
        List<String> broken = new ArrayList<>();
        for (Map.Entry<String, JsonObject> entry : tab.entrySet()) {
            JsonObject advancement = entry.getValue();
            String id = entry.getKey();
            // Each one reaches the root through parents in the tab, without a loop.
            String at = id;
            for (int steps = 0; at != null && !at.equals(ROOT); steps++) {
                JsonObject node = tab.get(at);
                if (node == null || !node.has("parent") || steps > tab.size()) {
                    broken.add(id + " (stops at " + at + ")");
                    break;
                }
                at = node.get("parent").getAsString();
            }
            JsonObject display = advancement.getAsJsonObject("display");
            if (display.get("show_toast").getAsBoolean() || display.get("announce_to_chat").getAsBoolean()) {
                broken.add(id + " (shows a toast or a chat line; the milestone toast already speaks)");
            }
        }
        assertEquals(List.of(), broken, "advancements in the milestone tab");
    }
}
