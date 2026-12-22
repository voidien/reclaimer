package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The Frigate, the Shuttle and the Titan are leaving the game (old-bodies-unpointed): only their own entries still name them or show their parts. */
class OldBodyWordsTest {
    private static final Path RESOURCES = root().resolve("src/generated/resources");
    private static final Pattern OLD_BODY = Pattern.compile("\\b(Frigate|Shuttle|Titan)s?\\b");
    /** The entries that go with the bodies: their pieces, kits, shells, sockets, chassis and size classes. */
    private static final Pattern OWN = Pattern.compile("[._](ship_[a-z0-9_]+|(shuttle|titan)(_[a-z0-9_]+)?|bow|bridge)(\\.tooltip)?$|\\.(chassis|size)\\.ship$");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve("assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    @Test
    void onlyTheirOwnEntriesNameTheBodiesThatLeave() throws IOException {
        JsonObject lang = lang();
        List<String> named = lang.keySet().stream().filter(key -> !OWN.matcher(key).find() && OLD_BODY.matcher(lang.get(key).getAsString()).find()).toList();
        assertEquals(List.of(), named);
    }

    @Test
    void noAdvancementShowsAPartOfTheirs() throws IOException {
        try (Stream<Path> files = Files.walk(RESOURCES.resolve("data/void_reclaimer/advancement/milestones"))) {
            List<Path> all = files.filter(file -> file.toString().endsWith(".json")).toList();
            assertTrue(all.size() > 30, "found only " + all.size() + " advancements");
            for (Path file : all) {
                String icon = JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("display").getAsJsonObject("icon").get("id").getAsString();
                assertFalse(icon.matches("void_reclaimer:(ship|shuttle|titan)_.*"), file.getFileName() + " shows " + icon);
            }
        }
    }

    /** Core Mk III "Runs tier 3 parts, the Colossus's among them", Core Mk IV "tier 4 parts, such as Hull Plating Mk III". */
    @Test
    void theCoresNamePartsOfTheirOwnTier() throws IOException {
        JsonObject lang = lang();
        String about = "replicator.void_reclaimer.description.";
        assertTrue(lang.get(about + "core_mk3").getAsString().startsWith("Runs tier 3 parts, the Colossus's among them."));
        assertTrue(lang.get(about + "core_mk4").getAsString().startsWith("Runs tier 4 parts, such as Hull Plating Mk III."));
        String items = Files.readString(root().resolve("src/main/java/com/voidreclaimer/registry/ModItems.java"));
        assertTrue(items.contains("section(\"colossus_torso\", BuiltinBodies.COLOSSUS_TORSO, 3,"), "the Colossus's torso is no longer tier 3");
        assertTrue(items.contains("module(\"hull_plating_mk3\", ModuleStats.utility(4,"), "Hull Plating Mk III is no longer tier 4");
    }

    /** The trims' words name the Mech, whose chassis takes them. */
    @Test
    void theTrimsNameABodyThatWearsThem() throws IOException {
        JsonObject lang = lang();
        for (String trim : List.of("brass_trim", "cogwheel_crown")) {
            assertTrue(lang.get("item.void_reclaimer." + trim + ".tooltip").getAsString().contains("a Mech"));
            assertTrue(lang.get("replicator.void_reclaimer.description." + trim).getAsString().contains("a Mech's"));
        }
        assertTrue(lang.get("message.void_reclaimer.body.no_trim").getAsString().contains("A Mech does."));
        assertTrue(BuiltinBodies.CHASSIS.get(BuiltinBodies.MECH).trim(), "the Mech's chassis refuses trim");
    }
}
