package com.voidreclaimer.marks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import com.voidreclaimer.network.HudPanelsPayload;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The limits a player's computers share ({@link ProgramPanels}): 16 lines and 8 gauges over all of them, a line already there always
 * changing, a reboot's draw starting afresh; the rate each computer draws at ({@link ProgramRate}); and the payload's bounds.
 */
class ProgramPanelsTest {
    private static final int LINES = 16;
    private static final int GAUGES = 8;

    @Test
    void twoComputersShareTheLinesAndGauges() {
        ProgramPanels panels = new ProgramPanels();
        for (int i = 1; i <= 10; i++) {
            assertNull(panels.setLine(1, 1, "Reactor", i, "line " + i, ProgramPanel.NO_COLOUR, LINES));
        }
        for (int i = 1; i <= 6; i++) {
            assertNull(panels.setLine(2, 1, "", i, "other " + i, ProgramPanel.NO_COLOUR, LINES));
        }
        assertEquals(16, panels.lines());
        assertEquals(ProgramPanels.TOO_MANY_LINES, panels.setLine(2, 1, "", 7, "one too many", ProgramPanel.NO_COLOUR, LINES),
                "a 17th line over two computers was taken");
        assertEquals(ProgramPanels.TOO_MANY_LINES, panels.setLine(1, 1, "Reactor", 11, "one too many", ProgramPanel.NO_COLOUR, LINES));
        assertNull(panels.setLine(1, 1, "Reactor", 3, "changed", 0xFF0000, LINES), "a line already there could not change at the limit");
        assertNull(panels.setLine(1, 1, "Reactor", 3, null, ProgramPanel.NO_COLOUR, LINES), "a line could not be taken away");
        assertNull(panels.setLine(2, 1, "", 7, "now there is room", ProgramPanel.NO_COLOUR, LINES));
        assertEquals(16, panels.lines());
        assertEquals(ProgramPanels.NO_SUCH_LINE, panels.setLine(1, 1, "Reactor", 17, "past the last", ProgramPanel.NO_COLOUR, LINES));
        assertEquals(ProgramPanels.NO_SUCH_LINE, panels.setLine(1, 1, "Reactor", 0, "before the first", ProgramPanel.NO_COLOUR, LINES));

        for (int i = 1; i <= 5; i++) {
            assertNull(panels.setGauge(1, 1, "Reactor", i, "g" + i, 0.5f, ProgramPanel.NO_COLOUR, GAUGES));
        }
        for (int i = 1; i <= 3; i++) {
            assertNull(panels.setGauge(2, 1, "", i, "h" + i, 0.5f, ProgramPanel.NO_COLOUR, GAUGES));
        }
        assertEquals(ProgramPanels.TOO_MANY_GAUGES, panels.setGauge(2, 1, "", 4, "one too many", 1f, ProgramPanel.NO_COLOUR, GAUGES));
        assertNull(panels.setGauge(2, 1, "", 3, "h3", 2f, ProgramPanel.NO_COLOUR, GAUGES), "a gauge already there could not change");
        assertEquals(1f, panels.panels().get(1).gauges().get(2).value(), "a value past 1 was not held to 1");
        assertEquals(8, panels.gauges());
    }

    @Test
    void setLinesIsRefusedWholeAndClearFreesTheRoom() {
        ProgramPanels panels = new ProgramPanels();
        assertNull(panels.setLines(1, 1, "", List.of("a", "b", "c"), ProgramPanel.NO_COLOUR, LINES));
        List<String> fourteen = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            fourteen.add("x" + i);
        }
        assertEquals(ProgramPanels.TOO_MANY_LINES, panels.setLines(2, 1, "", fourteen, ProgramPanel.NO_COLOUR, LINES));
        assertFalse(panels.computers().contains(2), "a refused set of lines drew some");
        assertNull(panels.setLines(1, 1, "", List.of("a"), ProgramPanel.NO_COLOUR, LINES), "its own lines did not count as replaced");
        assertNull(panels.setLines(2, 1, "", fourteen, ProgramPanel.NO_COLOUR, LINES));
        assertEquals(15, panels.lines());
        assertTrue(panels.clear(1));
        assertEquals(List.of(2), panels.computers());
        assertNull(panels.setLines(2, 1, "", List.of(), ProgramPanel.NO_COLOUR, LINES));
        assertTrue(panels.isEmpty(), "a panel with nothing left stayed");
    }

    @Test
    void aDrawFromALaterBootStartsThePanelAfresh() {
        ProgramPanels panels = new ProgramPanels();
        for (int i = 1; i <= 16; i++) {
            assertNull(panels.setLine(1, 1, "", i, "old " + i, ProgramPanel.NO_COLOUR, LINES));
        }
        assertNull(panels.setLine(1, 3, "", 1, "after the reboot", ProgramPanel.NO_COLOUR, LINES),
                "the lines of a boot gone still counted against the computer that rebooted");
        assertEquals(1, panels.lines());
        assertEquals("after the reboot", panels.panels().getFirst().lines().getFirst().text());
        assertNull(panels.setLine(2, 1, "", 1, "other", ProgramPanel.NO_COLOUR, LINES));
        assertTrue(panels.dropIf((computer, boot) -> computer == 1 && boot != 4));
        assertEquals(List.of(2), panels.computers(), "dropping a gone computer's panel took another's");
    }

    @Test
    void textIsPlainAndCut() {
        ProgramPanel.Line line = new ProgramPanel.Line(1, "§cRed\u0007 " + "x".repeat(100), 0x1FF0000);
        assertFalse(line.text().contains("§") || line.text().contains("\u0007"), line.text());
        assertEquals(ProgramPanel.LONGEST_LINE, line.text().length());
        assertEquals(0xFF0000, line.colour());
        assertEquals(ProgramPanel.LONGEST_LABEL, new ProgramPanel.Gauge(1, "y".repeat(40), Float.NaN, -5).label().length());
        assertEquals(0f, new ProgramPanel.Gauge(1, "nan", Float.NaN, -5).value());
        assertEquals(ProgramPanel.LONGEST_TITLE, ProgramPanel.empty(1, "z".repeat(40)).title().length());
    }

    @Test
    void theRateCountsEachComputerOverASecondOfTicks() {
        ProgramRate rate = new ProgramRate();
        for (int i = 0; i < 10; i++) {
            assertTrue(rate.allow(1, 100, 10));
        }
        assertFalse(rate.allow(1, 100, 10), "an 11th change in one second was let through");
        assertTrue(rate.allow(2, 100, 10), "another computer's changes counted against the first");
        assertFalse(rate.allow(1, 119, 10), "a change 19 ticks on was let through");
        assertTrue(rate.allow(1, 120, 10), "a change a second on was refused");
        rate.forgetIdle(139);
        assertEquals(1, rate.remembered(), "a computer idle for a second was kept, or one drawing lately forgotten");
        rate.forgetIdle(140);
        assertEquals(0, rate.remembered());
    }

    @Test
    void thePayloadIsBounded() {
        List<ProgramPanel.Line> lines = new ArrayList<>();
        for (int i = 1; i <= ProgramPanel.MOST_ROWS + 10; i++) {
            lines.add(new ProgramPanel.Line(i, "l" + i, ProgramPanel.NO_COLOUR));
        }
        List<ProgramPanel> many = new ArrayList<>();
        for (int i = 0; i < HudPanelsPayload.MOST_PANELS + 5; i++) {
            many.add(new ProgramPanel(i, "Computer", lines, List.of(new ProgramPanel.Gauge(1, "g", 0.25f, 0x00FF00))));
        }
        ByteBuf buf = Unpooled.buffer();
        HudPanelsPayload.STREAM_CODEC.encode(buf, new HudPanelsPayload(many));
        HudPanelsPayload sent = HudPanelsPayload.STREAM_CODEC.decode(buf);
        assertEquals(HudPanelsPayload.MOST_PANELS, sent.panels().size(), "panels past the most were sent, or the list failed");
        assertEquals(ProgramPanel.MOST_ROWS, sent.panels().getFirst().lines().size(), "lines past the most were sent");
        assertEquals(many.getFirst().lines().subList(0, ProgramPanel.MOST_ROWS), sent.panels().getFirst().lines());
        assertEquals(many.getFirst().gauges(), sent.panels().getFirst().gauges());
        assertEquals(0, buf.readableBytes());
    }
}
