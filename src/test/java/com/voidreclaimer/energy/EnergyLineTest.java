package com.voidreclaimer.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class EnergyLineTest {
    @Test
    void theGogglesLineGroupsItsThousandsAsTheScreensDo() {
        Component line = EnergyLine.goggles(15_000, 20_000);
        assertEquals("Energy: 15,000 / 20,000 FE", english(line));
        assertEquals(ChatFormatting.GRAY.getColor(), line.getStyle().getColor().getValue());
    }

    @Test
    void aSmallBufferReadsAsBefore() {
        assertEquals("Energy: 0 / 800 FE", english(EnergyLine.goggles(0, 800)));
    }

    @Test
    void groupingIsTheSameInEveryLocaleAndTakesALong() {
        assertEquals("98,765,432", EnergyLine.grouped(98_765_432));
        assertEquals("3,000,000,000", EnergyLine.grouped(3_000_000_000L));
    }

    /** Every block's energy line goes through EnergyLine, so none writes "15000 / 20000 FE" again: the key's text is written once. */
    @Test
    void onlyEnergyLineWritesTheKey() throws IOException {
        String key = '"' + EnergyLine.KEY + '"';
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java"))) {
            List<String> writers = files.filter(p -> p.toString().endsWith(".java")).filter(p -> {
                try {
                    return Files.readString(p).contains(key);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }).map(p -> p.getFileName().toString()).toList();
            assertEquals(List.of("EnergyLine.java"), writers);
        }
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String english(Component line) {
        TranslatableContents contents = (TranslatableContents) line.getContents();
        return String.format(LANG.get(contents.getKey()).getAsString(), contents.getArgs());
    }

    private static final JsonObject LANG = lang();

    private static JsonObject lang() {
        try (Reader reader = new InputStreamReader(EnergyLineTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
