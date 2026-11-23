package com.voidreclaimer.hint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.hint.Hint;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The hint registry's data: how a file reads, its default texts, and that the built-in hints are whole (docs/design/ui.md, "Hints").
 * Text components need the game's registries, so this is off the {@code fastTest} list.
 */
class HintTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Hint parse(String json) {
        return Hint.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void aBareConditionIsOursAndTheRestHasDefaults() {
        Hint hint = parse("{\"when\": \"tethered\"}");
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "tethered"), hint.when());
        assertEquals(Optional.empty(), hint.until());
        assertEquals(Optional.empty(), hint.after());
        assertEquals(Hint.DEFAULT_ORDER, hint.order());
        assertEquals(Hint.DEFAULT_SECONDS, hint.seconds());
    }

    @Test
    void everyFieldReads() {
        Hint hint = parse("{\"when\": \"other:a\", \"until\": \"thrusting\", \"after\": \"awakening\", \"order\": 5, \"seconds\": 9, "
                + "\"title\": \"T\", \"text\": {\"translate\": \"x\", \"with\": [{\"keybind\": \"key.jump\"}]}}");
        assertEquals(ResourceLocation.fromNamespaceAndPath("other", "a"), hint.when());
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "thrusting"), hint.until().orElseThrow());
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "awakening"), hint.after().orElseThrow().location());
        assertEquals(5, hint.order());
        assertEquals(9, hint.seconds());
        assertEquals("T", hint.title().orElseThrow().getString());
        assertEquals("x", ((TranslatableContents) hint.text().orElseThrow().getContents()).getKey());
    }

    @Test
    void aCardThatNeverGoesIsRefused() {
        assertTrue(Hint.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"when\": \"always\", \"seconds\": 0}")).isError());
    }

    @Test
    void textsDefaultToLangKeysFromTheId() {
        Hint hint = parse("{\"when\": \"always\"}");
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("pack", "first_drill");
        assertEquals("hint.pack.first_drill.title", ((TranslatableContents) hint.title(id).getContents()).getKey());
        assertEquals("hint.pack.first_drill.text", ((TranslatableContents) hint.text(id).getContents()).getKey());
    }

    /** The Dust Sensor's hint names both its keys: the pulse, and the scanner view, which is on at first and could go unexplained. */
    @Test
    void theDustSensorHintNamesThePulseAndTheScanner() throws Exception {
        JsonObject hint;
        try (Reader in = new InputStreamReader(HintTest.class.getResourceAsStream("/data/void_reclaimer/void_reclaimer/hint/dust_sensor.json"),
                StandardCharsets.UTF_8)) {
            hint = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> keys = new ArrayList<>();
        hint.getAsJsonObject("text").getAsJsonArray("with").forEach(arg -> keys.add(arg.getAsJsonObject().get("keybind").getAsString()));
        assertEquals(List.of("key.void_reclaimer.sensor_pulse", "key.void_reclaimer.cloud_scanner"), keys);
    }

    /** Each built-in hint names a built-in condition, reads back, and has its title and text lines in the lang file. */
    @Test
    void theBuiltInHintsAreWhole() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(HintTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> problems = new ArrayList<>();
        List<Path> files;
        try (var list = Files.list(Path.of(HintTest.class.getResource("/data/void_reclaimer/void_reclaimer/hint").toURI()))) {
            files = list.toList();
        }
        // Eight built in; BuiltinHints itself isn't loaded here, as its milestone key would load every built-in milestone's items.
        assertTrue(files.size() >= 8, "hint files: " + files);
        for (Path file : files) {
            String name = file.getFileName().toString().replace(".json", "");
            JsonElement json;
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(in);
            }
            Hint hint = Hint.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            for (ResourceLocation condition : hint.until().map(until -> List.of(hint.when(), until)).orElse(List.of(hint.when()))) {
                if (!condition.getNamespace().equals("void_reclaimer") || !HintConditions.NAMES.contains(condition.getPath())) {
                    problems.add(name + ": no built-in condition " + condition);
                }
            }
            for (String suffix : List.of(".title", ".text")) {
                if (!lang.has("hint.void_reclaimer." + name + suffix)) {
                    problems.add(name + ": no lang line hint.void_reclaimer." + name + suffix);
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }
}
