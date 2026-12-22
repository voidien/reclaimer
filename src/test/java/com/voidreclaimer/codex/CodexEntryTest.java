package com.voidreclaimer.codex;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.codex.CodexCategory;
import com.voidreclaimer.api.codex.CodexEntry;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The Codex registry's data: how a page reads, its default texts, which pages a player has, how they group under their categories, and
 * that the built-in pages and categories are whole (docs/design/ui.md, "The Codex"). Text components need the game's registries, so this is off the {@code fastTest} list.
 */
class CodexEntryTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static CodexEntry parse(String json) {
        return CodexEntry.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void anEmptyPageHasDefaults() {
        CodexEntry page = parse("{}");
        assertEquals(Optional.empty(), page.after());
        assertEquals(CodexEntry.DEFAULT_ORDER, page.order());
        assertEquals(Optional.empty(), page.icon());
        assertEquals(List.of(), page.keys());
        assertEquals(Optional.empty(), page.ponder());
        assertEquals(Optional.empty(), page.recipes());
    }

    @Test
    void everyFieldReadsAndBareIdsAreOurs() {
        CodexEntry page = parse("{\"after\": \"first_dust\", \"order\": 7, \"icon\": \"dust_sensor\", \"keys\": [\"key.void_reclaimer.recall\"], "
                + "\"ponder\": \"other:pump\", \"recipes\": \"helm\", \"title\": \"T\", "
                + "\"text\": {\"translate\": \"x\", \"with\": [{\"keybind\": \"key.jump\"}]}}");
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "first_dust"), page.after().orElseThrow().location());
        assertEquals(7, page.order());
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "dust_sensor"), page.icon().orElseThrow());
        assertEquals(List.of("key.void_reclaimer.recall"), page.keys());
        assertEquals(ResourceLocation.fromNamespaceAndPath("other", "pump"), page.ponder().orElseThrow());
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "helm"), page.recipes().orElseThrow());
        assertEquals("T", page.title().orElseThrow().getString());
        assertEquals("x", ((TranslatableContents) page.text().orElseThrow().getContents()).getKey());
    }

    /** An item from a mod that isn't installed is kept as an id, not a failed load: the page then shows no icon or link for it. */
    @Test
    void anIdNothingHasStillLoads() {
        CodexEntry page = parse("{\"icon\": \"gone_mod:widget\", \"ponder\": \"gone_mod:widget\", \"after\": \"gone_mod:milestone\"}");
        assertEquals(ResourceLocation.fromNamespaceAndPath("gone_mod", "widget"), page.icon().orElseThrow());
        assertEquals(ResourceLocation.fromNamespaceAndPath("gone_mod", "milestone"), page.after().orElseThrow().location());
    }

    /** A page names its category, bare ids ours; none is none, and so is a page made with the constructor from before categories. */
    @Test
    void aPageNamesItsCategory() {
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "basics"),
                parse("{\"category\": \"basics\"}").category().orElseThrow().location());
        assertEquals(Optional.empty(), parse("{}").category());
        CodexEntry old = new CodexEntry(Optional.empty(), 1, Optional.empty(), List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty());
        assertEquals(Optional.empty(), old.category());
        assertEquals("codex_category.pack.pumps", ((TranslatableContents) new CodexCategory(0, Optional.empty())
                .title(ResourceLocation.fromNamespaceAndPath("pack", "pumps")).getContents()).getKey());
    }

    /** A page may name a GUI sprite, a bare id ours; none is none, and so is a page made with the constructor from before sprites. */
    @Test
    void aPageMayDrawASprite() {
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "icon/ai_core"), parse("{\"sprite\": \"icon/ai_core\"}").sprite().orElseThrow());
        assertEquals(Optional.empty(), parse("{}").sprite());
        CodexEntry old = new CodexEntry(Optional.empty(), 1, Optional.empty(), List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty());
        assertEquals(Optional.empty(), old.sprite());
    }

    /**
     * A page may name its own uses item, a bare id ours; without one, Uses opens its recipes item; the constructor from before {@code uses}
     * makes a page with none.
     */
    @Test
    void usesIsItsOwnFieldElseTheRecipesItem() {
        ResourceLocation grains = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic_grains");
        ResourceLocation thruster = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "thruster_mk1");
        assertEquals(grains, parse("{\"recipes\": \"thruster_mk1\", \"uses\": \"metallic_grains\"}").usesItem().orElseThrow());
        assertEquals(grains, parse("{\"uses\": \"metallic_grains\"}").usesItem().orElseThrow(), "Uses without Recipes");
        assertEquals(thruster, parse("{\"recipes\": \"thruster_mk1\"}").usesItem().orElseThrow());
        assertEquals(Optional.empty(), parse("{}").usesItem());
        CodexEntry old = new CodexEntry(Optional.empty(), 1, Optional.empty(), List.of(), Optional.empty(), Optional.of(thruster), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());
        assertEquals(Optional.empty(), old.uses());
        assertEquals(thruster, old.usesItem().orElseThrow());
    }

    /**
     * Pages group under their categories by the categories' order and then id, each keeping the pages' own order; a page with no
     * category, or one no pack has, goes under "Other", last; a category with none of the pages has no heading.
     */
    @Test
    void pagesGroupUnderTheirCategoriesInOrder() {
        ResourceKey<CodexCategory> late = category("late");
        ResourceKey<CodexCategory> early = category("early");
        ResourceKey<CodexCategory> tied = category("tied");
        ResourceKey<CodexCategory> empty = category("empty");
        Map<ResourceKey<CodexCategory>, CodexCategory> categories = Map.of(late, new CodexCategory(10, Optional.empty()),
                early, new CodexCategory(0, Optional.empty()), tied, new CodexCategory(10, Optional.empty()),
                empty, new CodexCategory(5, Optional.empty()));
        List<Map.Entry<ResourceKey<CodexEntry>, CodexEntry>> pages = List.of(page("a", late), page("b", early), page("c", category("gone")),
                page("d", null), page("e", late), page("f", tied));
        List<Codex.Section> sections = Codex.sections(categories, pages);
        assertEquals(List.of(Optional.of(early), Optional.of(late), Optional.of(tied), Optional.empty()),
                sections.stream().map(Codex.Section::category).toList());
        assertEquals(List.of(List.of("b"), List.of("a", "e"), List.of("f"), List.of("c", "d")),
                sections.stream().map(section -> section.pages().stream().map(page -> page.getKey().location().getPath()).toList()).toList());
        assertEquals(Codex.OTHER, ((TranslatableContents) sections.getLast().title().getContents()).getKey());
        assertEquals(List.of(), Codex.sections(categories, List.of()));
    }

    private static ResourceKey<CodexCategory> category(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.CODEX_CATEGORY, ResourceLocation.fromNamespaceAndPath("pack", name));
    }

    private static Map.Entry<ResourceKey<CodexEntry>, CodexEntry> page(String name, ResourceKey<CodexCategory> category) {
        return Map.entry(ResourceKey.create(VoidReclaimerRegistries.CODEX, ResourceLocation.fromNamespaceAndPath("pack", name)),
                new CodexEntry(Optional.empty(), 100, Optional.empty(), List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                        Optional.empty(), Optional.ofNullable(category)));
    }

    @Test
    void textsDefaultToLangKeysFromTheId() {
        CodexEntry page = parse("{}");
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("pack", "pumps");
        assertEquals("codex.pack.pumps.title", ((TranslatableContents) page.title(id).getContents()).getKey());
        assertEquals("codex.pack.pumps.text", ((TranslatableContents) page.text(id).getContents()).getKey());
    }

    /** A page with no milestone is open from the start; one with a milestone opens when it is reached, and not before. */
    @Test
    void aPageOpensAtItsMilestone() {
        CodexEntry always = parse("{}");
        CodexEntry later = parse("{\"after\": \"first_dust\"}");
        assertTrue(Codex.open(always, milestone -> false));
        assertFalse(Codex.open(later, milestone -> false));
        assertFalse(Codex.open(later, milestone -> milestone.location().getPath().equals("awakening")));
        assertTrue(Codex.open(later, milestone -> milestone.location().getPath().equals("first_dust")));
    }

    /**
     * Each built-in page reads back, opens at a milestone, sits in a built-in category, has its title and text lines and a scene for its
     * Ponder link, and no two share an order; each built-in category has its heading's lang line, and so has "Other".
     */
    @Test
    void theBuiltInPagesAreWhole() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(CodexEntryTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> problems = new ArrayList<>();
        List<Path> files;
        try (var list = Files.list(Path.of(CodexEntryTest.class.getResource("/data/void_reclaimer/void_reclaimer/codex").toURI()))) {
            files = list.toList();
        }
        // Thirteen built in; BuiltinCodex itself isn't loaded here, as its milestone keys would load every built-in milestone's items.
        assertTrue(files.size() >= 13, "codex files: " + files);
        Set<Integer> orders = new java.util.HashSet<>();
        Set<String> categories = new java.util.HashSet<>();
        try (var list = Files.list(Path.of(CodexEntryTest.class.getResource("/data/void_reclaimer/void_reclaimer/codex_category").toURI()))) {
            for (Path file : list.toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                categories.add(name);
                if (!lang.has("codex_category.void_reclaimer." + name)) {
                    problems.add("category " + name + ": no lang line");
                }
            }
        }
        if (!lang.has(Codex.OTHER)) {
            problems.add("no lang line " + Codex.OTHER);
        }
        // A page's Ponder button shows only when Ponder has scenes for its item (UI 4.2c): our scenes are registered by block id.
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        String scenes = Files.readString(root.resolve("src/main/java/com/voidreclaimer/client/ponder/VoidReclaimerPonderPlugin.java"));
        for (Path file : files) {
            String name = file.getFileName().toString().replace(".json", "");
            JsonElement json;
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(in);
            }
            CodexEntry page = CodexEntry.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            if (page.after().isEmpty()) {
                problems.add(name + ": opens before the boot");
            }
            if (!page.category().map(key -> key.location().getNamespace().equals("void_reclaimer") && categories.contains(key.location().getPath()))
                    .orElse(false)) {
                problems.add(name + ": not in a built-in category: " + page.category());
            }
            page.ponder().filter(id -> !scenes.contains("ModBlocks." + id.getPath().toUpperCase(java.util.Locale.ROOT) + ".getId()"))
                    .ifPresent(id -> problems.add(name + ": no Ponder scene for " + id));
            // Each page draws something beside its title: an item, or a sprite our resources have (the Replicator's AI core glyph).
            if (page.icon().isEmpty() && page.sprite().isEmpty()) {
                problems.add(name + ": neither an icon nor a sprite");
            }
            page.sprite().filter(id -> CodexEntryTest.class.getResource("/assets/" + id.getNamespace() + "/textures/gui/sprites/" + id.getPath() + ".png") == null)
                    .ifPresent(id -> problems.add(name + ": no sprite " + id));
            if (!orders.add(page.order())) {
                problems.add(name + ": shares order " + page.order());
            }
            for (String suffix : List.of(".title", ".text")) {
                if (!lang.has("codex.void_reclaimer." + name + suffix)) {
                    problems.add(name + ": no lang line codex.void_reclaimer." + name + suffix);
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /**
     * After the Mech the way on is a rock, and something says so (the replay of 2026-11-24, the owner's answer on n1124c-no-word-of-rocks):
     * the "Rock and ore" page opens at Expansion, where the Mech does, and gives the thread from rock to the press; the Starship
     * objective's first line names a rock.
     */
    @Test
    void theRockPageOpensWithTheMechAndGivesTheThread() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(CodexEntryTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        JsonElement json;
        try (Reader in = new InputStreamReader(CodexEntryTest.class.getResourceAsStream("/data/void_reclaimer/void_reclaimer/codex/rock.json"),
                StandardCharsets.UTF_8)) {
            json = JsonParser.parseReader(in);
        }
        CodexEntry page = CodexEntry.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals("void_reclaimer:expansion", page.after().orElseThrow().location().toString());
        String text = lang.get("codex.void_reclaimer.rock.text").getAsString();
        for (String word : List.of("andesite", "ore", "drill", "Matter Harvester", "Fabricator", "iron", "press")) {
            assertTrue(text.contains(word), "the page names " + word + ": " + text);
        }
        String hint = lang.get("milestone.void_reclaimer.starship.hint").getAsString();
        assertTrue(hint.indexOf("rock") > 0 && hint.indexOf("rock") < hint.indexOf("Coolant Frame Plate"), "the rock comes before the plates: " + hint);
        assertTrue(hint.indexOf("Fabricator") > 0 && hint.indexOf("Fabricator") < hint.indexOf("Coolant Frame Plate"),
                "the Fabricator comes before the plates (playthrough 12-20, item 57): " + hint);
    }

    /**
     * How blocks become a flying vessel, step by step (first-vessel-words): the page opens at Starship beside the Helm's, just before it, names
     * the parts in the order they are set, and its scene and recipe are the Station Anchor's, which joins a hull with no glue. What each step
     * says is tested where it happens ({@code FirstVesselGameTests}).
     */
    @Test
    void theFirstVesselPageGivesTheSteps() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(CodexEntryTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        CodexEntry page = builtIn("first_vessel");
        CodexEntry helm = builtIn("helm");
        assertEquals("void_reclaimer:starship", page.after().orElseThrow().location().toString());
        assertEquals(helm.category(), page.category());
        assertTrue(page.order() < helm.order() && page.order() > builtIn("rock").order(), "it comes just before the Helm's page: " + page.order());
        assertEquals("void_reclaimer:station_anchor", page.ponder().orElseThrow().toString());
        assertEquals("void_reclaimer:station_anchor", page.recipes().orElseThrow().toString());
        String text = lang.get("codex.void_reclaimer.first_vessel.text").getAsString();
        int at = 0;
        for (String step : List.of("\n1. The hull", "\n2. A Helm", "\n3. Thrusters", "\n4. A Reaction Wheel Gyroscope", "\n5. Power", "Solar Panel",
                "Hull Battery", "Wired Hull Plates", "\n6. The joining", "Station Anchor", "hold off", "Physics Assembler", "Super Glue", "\nThen I sit at the Helm",
                "\nStarship also gives me", "First Vessel", "still make every block", "with %s held", "Blueprint Printer", "chest of the blocks touching it", "Nanite Swarm", "Station Anchor")) {
            int next = text.indexOf(step, at);
            assertTrue(next >= 0, "the page has no \"" + step + "\" after character " + at + ": " + text);
            at = next;
        }
    }

    /** Every part the "First vessel" page names can be made by the time it opens: none of their recipes waits for a milestone after Starship. */
    @Test
    void whatTheFirstVesselPageNamesOpensByStarship() throws Exception {
        List<String> by = List.of("void_reclaimer:first_dust", "void_reclaimer:awakening", "void_reclaimer:first_structure", "void_reclaimer:diversified",
                "void_reclaimer:expansion", "void_reclaimer:starship");
        for (String part : List.of("replicator/helm", "replicator/ion_thruster", "replicator/hull_battery", "replicator/wired_hull_plate",
                "replicator/station_anchor", "replicator/hull_plating", "fabricator/solar_panel", "create/frame/rcs_thruster", "create/frame/reaction_wheel_gyroscope")) {
            try (Reader in = new InputStreamReader(CodexEntryTest.class.getResourceAsStream("/data/void_reclaimer/recipe/" + part + ".json"),
                    StandardCharsets.UTF_8)) {
                JsonObject recipe = JsonParser.parseReader(in).getAsJsonObject();
                assertTrue(!recipe.has("milestone") || by.contains(recipe.get("milestone").getAsString()), part + " opens at " + recipe.get("milestone"));
            }
        }
    }

    private static CodexEntry builtIn(String name) throws Exception {
        try (Reader in = new InputStreamReader(CodexEntryTest.class.getResourceAsStream("/data/void_reclaimer/void_reclaimer/codex/" + name + ".json"),
                StandardCharsets.UTF_8)) {
            return CodexEntry.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(in)).getOrThrow();
        }
    }
}
