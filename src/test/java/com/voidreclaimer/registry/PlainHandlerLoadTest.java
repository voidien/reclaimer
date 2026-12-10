package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No block loads its items the plain way (idea {@code n1201d-no-plain-handler-load}): an item handler's own {@code deserializeNBT} and
 * {@code ContainerHelper.loadAllItems} skip a stack they can't read, so a gone mod's items vanish at the next save. Loads go through
 * {@link SavedStacks#loadHandler} or {@link SavedStacks#loadItems}, which keep such a stack as saved. The one exception is the Fabricator's
 * output, whose unreadable stacks are read from the same tag on the next line ({@code unreadableInOutput}).
 */
class PlainHandlerLoadTest {
    /** The one plain load allowed, matched as its whole trimmed line in {@code FabricatorBlockEntity.java}. */
    static final String FABRICATOR_OUTPUT = "output.deserializeNBT(registries, tag.getCompound(OUTPUT));";

    @Test
    void noBlockLoadsItsItemsWithAPlainLoadThatDropsWhatItCantRead() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        Path savedStacks = root.resolve("src/main/java/com/voidreclaimer/registry/SavedStacks.java");
        List<String> plain = new ArrayList<>();
        int allowed = 0;
        try (Stream<Path> files = Files.walk(root.resolve("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                if (file.equals(savedStacks)) {
                    continue;
                }
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).trim();
                    if (!line.contains(".deserializeNBT(") && !line.contains("ContainerHelper.loadAllItems(")) {
                        continue;
                    }
                    if (file.getFileName().toString().equals("FabricatorBlockEntity.java") && line.equals(FABRICATOR_OUTPUT)) {
                        allowed++;
                        continue;
                    }
                    plain.add(file.getFileName() + ":" + (i + 1) + ": " + line);
                }
            }
        }
        assertTrue(allowed == 1, "the Fabricator's output load was not found once (" + allowed + "): update FABRICATOR_OUTPUT with it");
        assertEquals(List.of(), plain, "plain item loads that drop a stack they can't read; use SavedStacks.loadHandler or loadItems");
    }
}
