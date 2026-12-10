package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * A computer in a GameTest writes the files the Java side waits on through {@code CCRealComputerGameTests.WRITE_WHOLE}'s
 * {@code writeWhole}, never with a bare {@code fs.open(name, "w")}: CC makes the file at the open and its text lands at {@code close()},
 * so a test that waits for the file to be there can read it empty (a red main, 2026-12-10, the towed-rock turtle test). The one
 * {@code fs.open(..., "w")} allowed besides the shared writer's own is an empty marker, {@code fs.open(name, "w").close()}: nothing in it
 * to read. Append ({@code "a"}) and the shipped programs' own files are not looked at.
 */
class GameTestWholeFilesTest {
    /** {@code fs.open(ARGS, "w")} or {@code 'wb'}, either quote, then (looked ahead, so two on a line are both found) whatever follows on the line. */
    private static final Pattern WRITE_OPEN = Pattern.compile("fs\\.open\\(([^()]*?),\\s*([\"'])wb?\\2\\)(?=(.*))");
    /** The open inside {@code WRITE_WHOLE}: the {@code .part} of the path it is given. */
    private static final String SHARED_WRITER = "path .. \".part\"";

    @Test
    void testLuaWritesWholeFilesOrEmptyMarkers() throws IOException {
        Map<String, String> sources = GameTestSources.read(GameTestSources.folder());
        List<String> bare = new ArrayList<>();
        int shared = 0;
        int markers = 0;
        for (Map.Entry<String, String> source : sources.entrySet()) {
            String[] lines = source.getValue().split("\n", -1);
            for (int line = 0; line < lines.length; line++) {
                String code = lines[line].strip();
                if (code.startsWith("*") || code.startsWith("/*") || code.startsWith("//")) {
                    continue; // a comment naming the call, not a program
                }
                Matcher open = WRITE_OPEN.matcher(lines[line]);
                while (open.find()) {
                    if (source.getKey().equals("CCRealComputerGameTests") && open.group(1).strip().equals(SHARED_WRITER)) {
                        shared++;
                    } else if (open.group(3).startsWith(".close()")) {
                        markers++;
                    } else {
                        bare.add(source.getKey() + ":" + (line + 1) + ": " + lines[line].strip());
                    }
                }
            }
        }
        assertEquals(1, shared, "the shared writer's own fs.open in CCRealComputerGameTests.WRITE_WHOLE: the check reads it to know the scan works");
        assertTrue(markers >= 5, "only " + markers + " empty markers found: the scan no longer reads the CC tests' Lua");
        assertEquals(List.of(), bare, "a test's Lua writes a file with fs.open(..., \"w\") and more than close(): the Java side can read it half"
                + " written. Prepend CCRealComputerGameTests.WRITE_WHOLE and call writeWhole(path, text), or, for a marker read only by its being"
                + " there, write fs.open(name, \"w\").close()");
    }

    /**
     * The "run in a window, write out.txt" startup lives once, in {@code CCRealComputerGameTests.wrapped} (cc-wrapped-one; idea
     * cc-wrapped-lint): it was patched in copies three times in one day. A test that needs it calls {@code wrapped(run)}.
     */
    @Test
    void theWrappedStartupLivesOnlyInCCRealComputerGameTests() throws IOException {
        Map<String, String> sources = GameTestSources.read(GameTestSources.folder());
        List<String> copies = new ArrayList<>();
        int own = 0;
        for (Map.Entry<String, String> source : sources.entrySet()) {
            String[] lines = source.getValue().split("\n", -1);
            for (int line = 0; line < lines.length; line++) {
                if (!lines[line].contains("window.create(term.current()")) {
                    continue;
                }
                if (source.getKey().equals("CCRealComputerGameTests")) {
                    own++;
                } else {
                    copies.add(source.getKey() + ":" + (line + 1) + ": " + lines[line].strip());
                }
            }
        }
        assertEquals(1, own, "the wrapped startup's own window.create in CCRealComputerGameTests.wrapped: the check reads it to know the scan works");
        assertEquals(List.of(), copies, "a copy of the wrapped startup outside CCRealComputerGameTests: call CCRealComputerGameTests.wrapped(run)");
    }
}
