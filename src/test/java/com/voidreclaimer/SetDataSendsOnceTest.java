package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No {@code syncData(X)} follows a {@code setData(X, ...)} of the same attachment on the same holder. NeoForge (21.1) sends a synced
 * attachment the moment it is set ({@code AttachmentHolder.setData} calls {@code syncData}), so a sync straight after sent the whole of it
 * a second time: 45 such pairs sent the energy, the dust, the body (to every player tracking a shell) and the Replicator twice for each
 * change, some every tick (2026-12-01, {@code setdata-sync-throttle}). This reads the source, so a new one is caught however it comes.
 * A sync is still right for an attachment changed in place without being set: there is none of those today.
 */
class SetDataSendsOnceTest {
    /** Lines after a set's statement within which a sync of the same attachment counts as straight after it. */
    private static final int WITHIN = 8;
    private static final Pattern SET = Pattern.compile(
            "(?:([\\w.()]+)\\.)?\\bsetData\\(\\s*(?:com\\.voidreclaimer\\.registry\\.)?ModAttachments\\.(\\w+)\\s*,");
    private static final Pattern SYNC = Pattern.compile(
            "(?:([\\w.()]+)\\.)?\\bsyncData\\(\\s*(?:com\\.voidreclaimer\\.registry\\.)?ModAttachments\\.(\\w+)\\s*\\)");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /**
     * Each sync of an attachment within {@link #WITHIN} lines after the end of a set of the same attachment on the same holder, as
     * "file:set line:sync line", in {@code lines} of {@code file}. A second set of it in between ends the look. Pure.
     */
    static List<String> syncsAfterSets(String file, List<String> lines) {
        List<String> found = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            Matcher set = SET.matcher(lines.get(i));
            if (!set.find()) {
                continue;
            }
            String holder = set.group(1) == null ? "" : set.group(1);
            String type = set.group(2);
            int end = i;
            while (end < lines.size() - 1 && !lines.get(end).contains(";")) {
                end++;
            }
            // The rest of the line the set ends on counts too: a sync after it on the same line.
            String after = lines.get(end).substring(lines.get(end).indexOf(';') + 1);
            Matcher same = SYNC.matcher(after);
            if (same.find() && same.group(2).equals(type) && holder.equals(same.group(1) == null ? "" : same.group(1))) {
                found.add(file + ":" + (i + 1) + ":" + (end + 1));
            }
            for (int k = end + 1; k < Math.min(lines.size(), end + 1 + WITHIN); k++) {
                Matcher again = SET.matcher(lines.get(k));
                if (again.find() && again.group(2).equals(type)) {
                    break;
                }
                Matcher sync = SYNC.matcher(lines.get(k));
                if (sync.find() && sync.group(2).equals(type) && holder.equals(sync.group(1) == null ? "" : sync.group(1))) {
                    found.add(file + ":" + (i + 1) + ":" + (k + 1));
                }
            }
        }
        return found;
    }

    @Test
    void noAttachmentIsSyncedStraightAfterItIsSet() throws IOException {
        Path main = root().resolve("src/main/java");
        List<String> found = new ArrayList<>();
        int sets = 0;
        try (Stream<Path> files = Files.walk(main)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                List<String> lines = Files.readAllLines(file);
                for (String line : lines) {
                    if (SET.matcher(line).find()) {
                        sets++;
                    }
                }
                found.addAll(syncsAfterSets(main.relativize(file).toString(), lines));
            }
        }
        assertTrue(sets > 100, "the scan found only " + sets + " sets of an attachment, so it has stopped working");
        assertEquals(List.of(), found, "a syncData straight after a setData of the same attachment sends it twice (setData sends it already)");
    }

    /** The scan finds a sync after a set, across a few lines and a set that spans lines, and leaves other holders and attachments be. */
    @Test
    void theScanFindsASyncAfterASet() {
        List<String> lines = List.of(
                "player.setData(ModAttachments.DUST, updated);",
                "store(level, now);",
                "if (changed) {",
                "    player.syncData(ModAttachments.DUST);",
                "}",
                "shell.setData(ModAttachments.BODY,",
                "        body.withDocked(null));",
                "other.syncData(ModAttachments.BODY);",
                "shell.syncData(ModAttachments.ENERGY);",
                "setData(ModAttachments.BODY, body);",
                "syncData(ModAttachments.BODY);",
                "player.setData(ModAttachments.HINTS, data); player.syncData(ModAttachments.HINTS);");
        assertEquals(List.of("A.java:1:4", "A.java:10:11", "A.java:12:12"), syncsAfterSets("A.java", lines));
    }
}
