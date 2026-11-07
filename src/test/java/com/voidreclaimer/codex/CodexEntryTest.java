package com.voidreclaimer.codex;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.codex.CodexEntry;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The Codex registry's data: how a page reads, its default texts, which pages a player has, and that the built-in pages are whole
 * (docs/design/ui.md, "The Codex"). Text components need the game's registries, so this is off the {@code fastTest} list.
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

    /** Each built-in page reads back, opens at a milestone, has its title and text lines and a scene for its Ponder link, and no two share an order. */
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
        // Twelve built in; BuiltinCodex itself isn't loaded here, as its milestone keys would load every built-in milestone's items.
        assertTrue(files.size() >= 12, "codex files: " + files);
        Set<Integer> orders = new java.util.HashSet<>();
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
            page.ponder().filter(id -> !scenes.contains("ModBlocks." + id.getPath().toUpperCase(java.util.Locale.ROOT) + ".getId()"))
                    .ifPresent(id -> problems.add(name + ": no Ponder scene for " + id));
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
}
