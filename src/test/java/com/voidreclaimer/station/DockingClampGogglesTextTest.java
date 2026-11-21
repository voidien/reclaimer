package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.station.DockingClampBlockEntity.Goggles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** A Docking Clamp's goggles count what it holds in blocks: "1 block", not "1 blocks". */
class DockingClampGogglesTextTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");
    private static final String PREFIX = "goggles.void_reclaimer.";

    /** The repository's root, whatever folder the test task runs in: the build's `test` task does not run in it, `fastTest` does. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The first line the goggles say, which is the one that counts the blocks. */
    private static TranslatableContents first(Goggles goggles) {
        List<Component> lines = new ArrayList<>();
        goggles.lines(lines);
        return (TranslatableContents) lines.get(0).getContents();
    }

    private static String key(Goggles goggles) {
        return first(goggles).getKey().substring(PREFIX.length());
    }

    @Test
    void aVesselOfOneBlockUsesTheSingularLineAndOtherSizesTheCountedOne() {
        assertEquals("clamp.holding_one", key(new Goggles(true, 1, "Skiff", false, DockingClampBlockEntity.Status.IDLE, false, 0)));
        assertEquals("clamp.holding", key(new Goggles(true, 2, "Skiff", false, DockingClampBlockEntity.Status.IDLE, false, 0)));
        assertEquals("clamp.holding_unnamed_one", key(new Goggles(true, 1, "", false, DockingClampBlockEntity.Status.IDLE, false, 0)));
        assertEquals("clamp.holding_unnamed", key(new Goggles(true, 12, "", false, DockingClampBlockEntity.Status.IDLE, false, 0)));
    }

    @Test
    void aRockOfOneBlockUsesTheSingularLineToo() {
        assertEquals("clamp.keeping_rock_one", key(new Goggles(true, 0, "", false, DockingClampBlockEntity.Status.IDLE, true, 1)));
        assertEquals("clamp.keeping_rock", key(new Goggles(true, 0, "", false, DockingClampBlockEntity.Status.IDLE, true, 3)));
    }

    @Test
    void theNamedLineStillGetsTheNameFirstAndTheCountSecond() {
        Object[] args = first(new Goggles(true, 5, "Skiff", false, DockingClampBlockEntity.Status.IDLE, false, 0)).getArgs();
        assertEquals("Skiff", args[0]);
        assertEquals(5, args[1]);
    }

    @Test
    void everyLineIsInTheLangFileAndTheSingularsNameOneBlockAndNoCount() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : new String[] {"clamp.holding", "clamp.holding_unnamed", "clamp.keeping_rock"}) {
            assertTrue(lang.has(PREFIX + key), "no line for " + key);
            assertTrue(lang.has(PREFIX + key + "_one"), "no singular line for " + key);
            String many = lang.get(PREFIX + key).getAsString();
            String one = lang.get(PREFIX + key + "_one").getAsString();
            assertTrue(many.endsWith("%s blocks"), "the plural line takes the count: " + many);
            assertTrue(one.endsWith(", 1 block") || one.endsWith("lies, 1 block"), "the singular line says 1 block: " + one);
            assertTrue(!one.contains("blocks"), one);
        }
        // The named line gives the name by position, so the singular takes the same two arguments and shows only the name.
        assertEquals("Holding %1$s, 1 block", lang.get(PREFIX + "clamp.holding_one").getAsString());
    }
}
