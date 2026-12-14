package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.ProgramPanel;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The program area's column ({@link ProgramPanelsLayout}): panels stack apart, nothing passes the room, a cut says so. */
class ProgramPanelsLayoutTest {
    private static int width(String text) {
        return text.length() * 6;
    }

    private static ProgramPanel panel(int computer, int lines, int gauges) {
        List<ProgramPanel.Line> lineList = new ArrayList<>();
        for (int i = 1; i <= lines; i++) {
            lineList.add(new ProgramPanel.Line(i, "line " + i, ProgramPanel.NO_COLOUR));
        }
        List<ProgramPanel.Gauge> gaugeList = new ArrayList<>();
        for (int i = 1; i <= gauges; i++) {
            gaugeList.add(new ProgramPanel.Gauge(i, "gauge " + i, i / 10f, ProgramPanel.NO_COLOUR));
        }
        return new ProgramPanel(computer, "", lineList, gaugeList);
    }

    private static ProgramPanelsLayout.Placed place(List<ProgramPanel> panels, int top, int bottom, int room) {
        return ProgramPanelsLayout.place(panels, panel -> "Computer #" + panel.computer(), ProgramPanelsLayoutTest::width, top, bottom, room);
    }

    @Test
    void panelsStackInOrderOnPlatesApart() {
        ProgramPanelsLayout.Placed placed = place(List.of(panel(1, 3, 2), panel(2, 1, 0)), 40, 400, 140);
        assertFalse(placed.cut());
        assertEquals(2, placed.plates().size());
        assertEquals(1 + 3 + 2 + 1 + 1, placed.rows().size());
        assertEquals(40, placed.plates().get(0).top());
        assertEquals(40 + 4 * ProgramPanelsLayout.ROW + 2 * ProgramPanelsLayout.GAUGE_ROW - 1, placed.plates().get(0).bottom());
        assertEquals(placed.plates().get(0).bottom() + 1 + ProgramPanelsLayout.GAP, placed.plates().get(1).top(), "the plates are not a gap apart");
        assertEquals(ProgramPanelsLayout.Kind.TITLE, placed.rows().get(6).kind());
        assertEquals("Computer #2", placed.rows().get(6).text());
    }

    @Test
    void aRowLongerThanTheRoomIsCut() {
        ProgramPanel wide = new ProgramPanel(1, "", List.of(new ProgramPanel.Line(1, "x".repeat(40), ProgramPanel.NO_COLOUR)), List.of());
        ProgramPanelsLayout.Placed placed = place(List.of(wide), 0, 400, 90);
        assertEquals(90, placed.width());
        String line = placed.rows().get(1).text();
        assertTrue(line.endsWith(ProgramPanelsLayout.CUT) && width(line) <= 90, line);
    }

    /** Seeded: whatever the panels and the room, no row passes the room's bottom or its width, and a cut ends on "...". */
    @Test
    void nothingPassesTheRoomAndACutSaysSo() {
        Random random = new Random(1214);
        for (int run = 0; run < 5_000; run++) {
            List<ProgramPanel> panels = new ArrayList<>();
            int count = 1 + random.nextInt(6);
            for (int i = 0; i < count; i++) {
                panels.add(panel(i, random.nextInt(8), random.nextInt(5)));
            }
            int top = random.nextInt(80);
            int bottom = top + random.nextInt(300);
            int room = 40 + random.nextInt(120);
            ProgramPanelsLayout.Placed placed = place(panels, top, bottom, room);
            for (ProgramPanelsLayout.Row row : placed.rows()) {
                int height = row.kind() == ProgramPanelsLayout.Kind.GAUGE ? ProgramPanelsLayout.GAUGE_ROW : ProgramPanelsLayout.ROW;
                assertTrue(row.y() >= top && row.y() + height <= bottom, "run " + run + ": a row from " + row.y() + " passes " + top + " to " + bottom);
                assertTrue(width(row.text()) <= placed.width() || row.text().equals(ProgramPanelsLayout.CUT), "run " + run + ": " + row.text());
            }
            for (ProgramPanelsLayout.Plate plate : placed.plates()) {
                assertTrue(plate.bottom() < bottom, "run " + run + ": a plate passes the bottom");
            }
            if (placed.cut() && !placed.rows().isEmpty()) {
                assertEquals(ProgramPanelsLayout.CUT, placed.rows().getLast().text(), "run " + run + ": a cut column does not end on ...");
            }
            if (!placed.cut()) {
                int all = panels.stream().mapToInt(panel -> 1 + panel.lines().size() + panel.gauges().size()).sum();
                assertEquals(all, placed.rows().size(), "run " + run + ": rows went missing with no cut");
            }
        }
    }
}
