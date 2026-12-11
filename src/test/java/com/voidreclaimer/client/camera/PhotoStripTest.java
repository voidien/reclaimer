package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PhotoStripTest {
    @Test
    void everythingOnOneLineWhereItFits() {
        assertEquals(List.of(List.of(0, 1, 2)), PhotoStrip.wrap(new int[] {40, 50, 60}, 40 + 50 + 60 + 2 * PhotoStrip.GAP));
    }

    @Test
    void aLineBreaksBeforeTheEntryThatWouldPassTheRoom() {
        assertEquals(List.of(List.of(0, 1), List.of(2)), PhotoStrip.wrap(new int[] {40, 50, 60}, 40 + 50 + 60 + 2 * PhotoStrip.GAP - 1));
    }

    @Test
    void anEntryWiderThanTheRoomStandsAlone() {
        assertEquals(List.of(List.of(0), List.of(1), List.of(2)), PhotoStrip.wrap(new int[] {30, 200, 30}, 100));
    }

    @Test
    void seededWidthsKeepEveryEntryOnceInOrderAndEachLineInTheRoom() {
        Random random = new Random(1211);
        for (int run = 0; run < 2000; run++) {
            int[] widths = new int[1 + random.nextInt(9)];
            for (int i = 0; i < widths.length; i++) {
                widths[i] = 5 + random.nextInt(120);
            }
            int room = 20 + random.nextInt(400);
            List<List<Integer>> lines = PhotoStrip.wrap(widths, room);
            List<Integer> all = new ArrayList<>();
            for (int n = 0; n < lines.size(); n++) {
                List<Integer> line = lines.get(n);
                assertTrue(!line.isEmpty(), "no empty line");
                int used = (line.size() - 1) * PhotoStrip.GAP;
                for (int i : line) {
                    used += widths[i];
                }
                assertTrue(line.size() == 1 || used <= room, "a line of two or more fits the room");
                if (n + 1 < lines.size()) {
                    int next = widths[lines.get(n + 1).get(0)];
                    assertTrue(used + PhotoStrip.GAP + next > room, "a line breaks only where the next entry would not fit");
                }
                all.addAll(line);
            }
            for (int i = 0; i < widths.length; i++) {
                assertEquals(i, all.get(i), "each entry once, in order");
            }
            assertEquals(widths.length, all.size());
        }
    }
}
