package com.voidreclaimer.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** The Blueprint Printer counts blocks: "1 block left" and "1 block printed", not "1 blocks". */
class BlueprintPrinterTextTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");
    private static final String LEFT = "status.void_reclaimer.blueprint_printer.printing";
    private static final String PRINTED = "goggles.void_reclaimer.blueprint_printer.printed";
    private static final String STATE = "message.void_reclaimer.blueprint_printer.state";

    /** The repository's root, whatever folder the test task runs in: the build's `test` task does not run in it, `fastTest` does. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void oneBlockChoosesTheSingularLineAndNoneOrManyTheCountedOne() {
        assertEquals(LEFT + "_one", BlueprintPrinterBlockEntity.oneKey(LEFT, 1));
        assertEquals(LEFT, BlueprintPrinterBlockEntity.oneKey(LEFT, 0));
        assertEquals(LEFT, BlueprintPrinterBlockEntity.oneKey(LEFT, 2));
        assertEquals(PRINTED + "_one", BlueprintPrinterBlockEntity.oneKey(PRINTED, 1));
        assertEquals(STATE, BlueprintPrinterBlockEntity.oneKey(STATE, 25));
    }

    @Test
    void theThreeLinesTheBlockEntityBuildsChooseByTheCountAndKeepTheirArguments() {
        MutableComponent status = Component.literal("Printing");
        assertEquals(LEFT + "_one", key(BlueprintPrinterBlockEntity.printingLine(1)));
        assertEquals(LEFT, key(BlueprintPrinterBlockEntity.printingLine(7)));
        assertEquals(7, BlueprintPrinterBlockEntity.printingLine(7).getContents() instanceof TranslatableContents t ? t.getArgs()[0] : null);
        assertEquals(PRINTED + "_one", key(BlueprintPrinterBlockEntity.printedLine(1)));
        assertEquals(PRINTED, key(BlueprintPrinterBlockEntity.printedLine(0)));
        assertEquals(STATE + "_one", key(BlueprintPrinterBlockEntity.readoutLine(status, 500, 4000, 1)));
        assertEquals(STATE, key(BlueprintPrinterBlockEntity.readoutLine(status, 500, 4000, 26)));
        // The singular line reads the status, the stored energy and the capacity by position, so it is given all four, as the plural line is.
        Object[] args = ((TranslatableContents) BlueprintPrinterBlockEntity.readoutLine(status, 500, 4000, 1).getContents()).getArgs();
        assertEquals(List.of(status, 500, 4000, 1), List.of(args));
    }

    private static String key(MutableComponent line) {
        return ((TranslatableContents) line.getContents()).getKey();
    }

    @Test
    void everyLineIsInTheLangFileAndTheSingularsNameNoCount() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("Printing, 1 block left", lang.get(BlueprintPrinterBlockEntity.oneKey(LEFT, 1)).getAsString());
        assertEquals("1 block printed", lang.get(BlueprintPrinterBlockEntity.oneKey(PRINTED, 1)).getAsString());
        assertTrue(lang.get(BlueprintPrinterBlockEntity.oneKey(STATE, 1)).getAsString().endsWith(", 1 block printed"));
        // The state line's singular reads the status, the stored energy and the capacity by position: the same arguments as the plural one.
        assertTrue(lang.get(BlueprintPrinterBlockEntity.oneKey(STATE, 1)).getAsString().contains("%1$s")
                && lang.get(BlueprintPrinterBlockEntity.oneKey(STATE, 1)).getAsString().contains("%3$s"));
        for (String key : new String[] {LEFT, PRINTED, STATE}) {
            assertTrue(lang.get(key).getAsString().contains("blocks"), key + " is the plural line");
        }
    }
}
