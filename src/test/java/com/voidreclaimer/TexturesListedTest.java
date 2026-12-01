package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every texture in the mod has a row in the art list, {@code docs/art/assets.csv}, which is the art to-do list: the art page and
 * {@code tools/art/rd_generate.py} read it, so a texture with no row never gets real art. Textures added with their features (the
 * wear cracks, the RCS Thruster's faces, the Helm's particle, five item icons) had no row until the audit of 2026-11-30 found them
 * (n1201a-r-asset-rows). The list is written by {@code tools/art/asset_list.py}: a new texture gets a row there, and the script is run
 * again.
 *
 * <p>Every PNG under {@code textures/} counts, in {@code src/main} and in {@code src/generated} (datagen writes none today). No kind is
 * left out: the HUD and GUI sprites, the holo textures and the body skins are all art the list tracks, and what is drawn in code (the
 * black holes) has no texture to list. A {@code .png.mcmeta} beside a texture is its animation's timing, not a texture: the row of its
 * PNG covers it.
 */
class TexturesListedTest {
    private static final Path ROOT = root();
    private static final String LIST = "docs/art/assets.csv";
    private static final List<String> TEXTURES = List.of("src/main/resources/assets/void_reclaimer/textures",
            "src/generated/resources/assets/void_reclaimer/textures");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The rows of a CSV file as read by Python's csv module: fields split at commas, a quoted field may hold commas and doubled quotes. */
    static List<List<String>> rows(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (c == '\n') {
                row.add(field.toString());
                field.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else if (c != '\r') {
                field.append(c);
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }

    /** The {@code file} column of the art list: each row's path from the repository's root. */
    static Set<String> listedFiles(String csv) {
        List<List<String>> rows = rows(csv);
        int column = rows.get(0).indexOf("file");
        assertTrue(column >= 0, LIST + " has no 'file' column in its header: " + rows.get(0));
        Set<String> files = new TreeSet<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() > column && !row.get(column).isEmpty()) {
                files.add(row.get(column));
            }
        }
        return files;
    }

    /** Every PNG under the texture folders, as a path from the repository's root. */
    private static Set<String> textures() throws IOException {
        Set<String> found = new TreeSet<>();
        for (String folder : TEXTURES) {
            Path dir = ROOT.resolve(folder);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".png"))
                        .forEach(p -> found.add(ROOT.relativize(p).toString().replace('\\', '/')));
            }
        }
        return found;
    }

    @Test
    void everyTextureHasARowInTheArtList() throws IOException {
        Set<String> listed = listedFiles(Files.readString(ROOT.resolve(LIST)));
        Set<String> textures = textures();
        assertTrue(textures.size() > 100, "found only " + textures.size() + " textures: is the texture folder still " + TEXTURES.get(0) + "?");
        Set<String> missing = new TreeSet<>(textures);
        missing.removeAll(listed);
        assertEquals(Set.of(), missing, "these textures have no row in " + LIST + ", so the art to-do list leaves them out: add each to "
                + "tools/art/asset_list.py (status comes out 'placeholder' by itself) and run python3 tools/art/asset_list.py");
    }

    @Test
    void theReaderKeepsQuotedCommasInOneField() {
        List<List<String>> rows = rows("group,asset,file\nA,\"one, two \"\"three\"\"\",x.png\n");
        assertEquals(List.of("A", "one, two \"three\"", "x.png"), rows.get(1));
        assertEquals(Set.of("x.png"), listedFiles("group,asset,file\nA,b,x.png\nC,d,\n"));
    }
}
