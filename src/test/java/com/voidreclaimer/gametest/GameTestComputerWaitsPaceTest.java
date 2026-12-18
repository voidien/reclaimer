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
 * A GameTest's wait on a real CC computer's output gives the computer real time: its check calls {@code CCRealComputerGameTests.pace()}
 * (or the twentieth of a second of {@code paceRealTime()}) before it reads. A test's timeout counts game ticks, the GameTest server runs
 * them flat out, and the program runs on CC's own thread in real time, so an unpaced wait can spend all its ticks before the program
 * is done: the two real-turtle {@code mine} tests went red on {@code main} (1874ddc6c, seed 410312134) with 801 ticks gone in 586 and
 * 660 ms, where a green run had needed 429 and 533 ms but only 154 and 179 ticks. The rule was written down (docs/testing.md, "every
 * wait starts with pace()") and four waits had missed it. A wait is a {@code succeedWhen} or {@code thenWaitUntil} lambda; one reads a
 * computer's output when it calls {@code printed(helper}, the turtle tests' {@code mined(helper}, or looks for {@code "out.txt"}.
 */
class GameTestComputerWaitsPaceTest {
    private static final Pattern WAIT = Pattern.compile("\\b(succeedWhen|thenWaitUntil)\\(");
    private static final List<String> READS = List.of("printed(helper", "mined(helper", "\"out.txt\"");
    private static final Pattern PACE = Pattern.compile("\\b(pace|paceRealTime)\\(\\)");

    @Test
    void everyWaitOnARealComputerPacesTheServer() throws IOException {
        Map<String, String> sources = GameTestSources.read(GameTestSources.folder());
        List<String> unpaced = new ArrayList<>();
        int paced = 0;
        for (Map.Entry<String, String> source : sources.entrySet()) {
            String text = source.getValue();
            Matcher wait = WAIT.matcher(text);
            while (wait.find()) {
                String body = text.substring(wait.end(), closing(text, wait.end() - 1));
                if (READS.stream().noneMatch(body::contains)) {
                    continue;
                }
                if (PACE.matcher(body.replaceAll("//[^\n]*", "")).find()) {
                    paced++;
                } else {
                    int line = (int) text.substring(0, wait.start()).chars().filter(c -> c == '\n').count() + 1;
                    unpaced.add(source.getKey() + ":" + line);
                }
            }
        }
        assertTrue(paced >= 20, "only " + paced + " paced waits on a real computer found: the scan no longer reads the CC tests' waits");
        assertEquals(List.of(), unpaced, "a wait on a real computer's output that does not pace the server: call CCRealComputerGameTests.pace()"
                + " first in its check, or the test's ticks can run out before CC's thread has run the program");
    }

    /** The index of the parenthesis that closes the one at {@code open}, skipping strings, text blocks, chars and comments. */
    static int closing(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (text.startsWith("\"\"\"", i)) {
                i = text.indexOf("\"\"\"", i + 3) + 2;
            } else if (c == '"' || c == '\'') {
                i++;
                while (text.charAt(i) != c) {
                    i += text.charAt(i) == '\\' ? 2 : 1;
                }
            } else if (text.startsWith("//", i)) {
                i = text.indexOf('\n', i);
            } else if (text.startsWith("/*", i)) {
                i = text.indexOf("*/", i) + 1;
            } else if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return i;
            }
        }
        throw new IllegalStateException("no closing parenthesis for the one at " + open);
    }
}
