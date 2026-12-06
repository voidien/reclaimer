package com.voidreclaimer.probe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** The Probe Launcher's goggles count its coils and its casings: "with 1 coil", not "with 1 coils"; "1 casing", not "1 casings". */
class ProbeGogglesTextTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");
    private static final String RANGE = "goggles.void_reclaimer.probe.range";

    /** The repository's root, whatever folder the test task runs in: the build's `test` task does not run in it, `fastTest` does. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static TranslatableContents line(long range, int coils) {
        return (TranslatableContents) ProbeLauncherBlockEntity.rangeLine(range, coils).getContents();
    }

    @Test
    void oneCoilSaysOneCoilAndNoneOrManySayHowMany() {
        assertEquals(RANGE + "_one", line(2000, 1).getKey());
        assertEquals(RANGE, line(1000, 0).getKey());
        assertEquals(RANGE, line(3000, 3).getKey());
    }

    @Test
    void bothLinesAreGivenTheRangeThenTheCoils() {
        assertEquals(List.of(2000L, 1), List.of(line(2000, 1).getArgs()));
        assertEquals(List.of(3000L, 3), List.of(line(3000, 3).getArgs()));
    }

    @Test
    void oneCasingSaysOneCasingAndNoneOrManySayHowMany() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (int casings : new int[] {0, 1, 2, 16}) {
            TranslatableContents line = (TranslatableContents) ProbeLauncherBlockEntity.casingsLine(casings).getContents();
            assertEquals(List.of(casings), List.of(line.getArgs()));
            String words = lang.get(line.getKey()).getAsString().replace("%s", String.valueOf(casings));
            assertEquals(casings + (casings == 1 ? " casing" : " casings"), words);
        }
    }

    @Test
    void bothLinesAreInTheLangFileAndTheSingularReadsTheRangeByPosition() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("Range: %1$s blocks, with 1 coil", lang.get(line(0, 1).getKey()).getAsString());
        assertTrue(lang.get(line(0, 2).getKey()).getAsString().contains("%s coils"), "the plural line takes the count");
    }
}
