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
 * The limits a player's computers share ({@link ProgramPanels}, drawn as the {@code "hud"} display draws): 16 lines and 8 gauges over all
 * of them, a line already there always changing, a reboot's draw starting afresh; the rate each computer draws at ({@link ProgramRate}); and
 * the payload's bounds. A row or slot past the display is {@link HudTables}' to refuse ({@code HudDisplayTest}).
 */
class ProgramPanelsTest {
    private static final int LINES = 16;
    private static final int GAUGES = 8;
    private static final int LAYERS = LINES + GAUGES;

    /** Line {@code row} of computer {@code computer}'s panel, in its layer "main" (made the first time), as the "hud" display draws it. */
    private static String line(ProgramPanels panels, int computer, long boot, int row, String text) {
        return object(panels, computer, boot, "line " + row, new HudScene.Text(new ProgramPanel.Line(row, text, ProgramPanel.NO_COLOUR)));
    }

    /** Gauge {@code slot} of computer {@code computer}'s panel, in its layer "main". */
    private static String gauge(ProgramPanels panels, int computer, int slot, String label, float value) {
        return object(panels, computer, 1, "gauge " + slot, new HudScene.Bar(new ProgramPanel.Gauge(slot, label, value, ProgramPanel.NO_COLOUR)));
    }

    private static String object(ProgramPanels panels, int computer, long boot, String id, HudScene.Item item) {
        assertNull(panels.setLayer(computer, boot, "", "main", null, LAYERS, LINES, GAUGES));
        return panels.putObject(computer, boot, "", "main", id, item, LINES, GAUGES);
    }

    @Test
    void twoComputersShareTheLinesAndGauges() {
        ProgramPanels panels = new ProgramPanels();
        for (int i = 1; i <= 10; i++) {
            assertNull(line(panels, 1, 1, i, "line " + i));
        }
        for (int i = 1; i <= 6; i++) {
            assertNull(line(panels, 2, 1, i, "other " + i));
        }
        assertEquals(16, panels.lines());
        assertEquals(ProgramPanels.TOO_MANY_LINES, line(panels, 2, 1, 7, "one too many"), "a 17th line over two computers was taken");
        assertEquals(ProgramPanels.TOO_MANY_LINES, line(panels, 1, 1, 11, "one too many"));
        assertNull(object(panels, 1, 1, "line 3", new HudScene.Text(new ProgramPanel.Line(3, "changed", 0xFF0000))),
                "a line already there could not change at the limit");
        assertEquals(0xFF0000, panels.panels().getFirst().lines().get(2).colour());
        assertNull(panels.removeObject(1, 1, "", "main", "line 3"), "a line could not be taken away");
        assertNull(line(panels, 2, 1, 7, "now there is room"));
        assertEquals(16, panels.lines());

        for (int i = 1; i <= 5; i++) {
            assertNull(gauge(panels, 1, i, "g" + i, 0.5f));
        }
        for (int i = 1; i <= 3; i++) {
            assertNull(gauge(panels, 2, i, "h" + i, 0.5f));
        }
        assertEquals(ProgramPanels.TOO_MANY_GAUGES, gauge(panels, 2, 4, "one too many", 1f));
        assertNull(gauge(panels, 2, 3, "h3", 2f), "a gauge already there could not change");
        assertEquals(1f, panels.panels().get(1).gauges().get(2).value(), "a value past 1 was not held to 1");
        assertEquals(8, panels.gauges());
    }

    @Test
    void clearFreesTheRoomAndAPanelWithNothingLeftGoes() {
        ProgramPanels panels = new ProgramPanels();
        for (int i = 1; i <= 3; i++) {
            assertNull(line(panels, 1, 1, i, "a" + i));
        }
        for (int i = 1; i <= 13; i++) {
            assertNull(line(panels, 2, 1, i, "x" + i));
        }
        assertEquals(ProgramPanels.TOO_MANY_LINES, line(panels, 2, 1, 14, "x14"));
        assertTrue(panels.clear(1));
        assertFalse(panels.clear(1), "a panel cleared twice was there the second time");
        assertEquals(List.of(2), panels.computers());
        assertNull(line(panels, 2, 1, 14, "x14"), "a cleared panel's lines still counted");
        assertEquals(14, panels.lines());
        assertNull(panels.removeLayer(2, 1, "", "main"));
        assertTrue(panels.isEmpty(), "a panel with nothing left stayed");
    }

    @Test
    void aDrawFromALaterBootStartsThePanelAfresh() {
        ProgramPanels panels = new ProgramPanels();
        for (int i = 1; i <= 16; i++) {
            assertNull(line(panels, 1, 1, i, "old " + i));
        }
        assertNull(line(panels, 1, 3, 1, "after the reboot"), "the lines of a boot gone still counted against the computer that rebooted");
        assertEquals(1, panels.lines());
        assertEquals("after the reboot", panels.panels().getFirst().lines().getFirst().text());
        assertNull(line(panels, 2, 1, 1, "other"));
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

    /**
     * A feed on the {@code "hud"} display ({@code cam-display-feed}): the panel's one picture, so a second feed object is {@code taken}
     * while the first one may change camera; it counts toward no line or gauge, even with all 16 lines and 8 gauges used; hiding its layer
     * takes it off the panel and showing puts it back; removing it leaves the panel with none; and the panel's feed goes to the client.
     */
    @Test
    void aFeedIsThePanelsOnePictureAndCountsTowardNoLine() {
        ProgramPanels panels = new ProgramPanels();
        for (int i = 1; i <= LINES; i++) {
            assertNull(line(panels, 1, 1, i, "line " + i));
        }
        for (int i = 1; i <= GAUGES; i++) {
            assertNull(gauge(panels, 1, i, "g" + i, 0.5f));
        }
        assertNull(object(panels, 1, 1, "view", new HudScene.Feed(12)), "a feed counted toward the full lines or gauges");
        assertEquals(12, panels.panels().getFirst().feed());
        assertEquals(LINES, panels.lines(), "a feed took a line");
        assertEquals(ProgramPanels.TAKEN, object(panels, 1, 1, "second", new HudScene.Feed(13)), "a second picture on one panel");
        assertNull(object(panels, 1, 1, "view", new HudScene.Feed(14)), "the feed could not change camera");
        assertEquals(14, panels.panels().getFirst().feed());
        assertNull(panels.setLayer(1, 1, "", "main", false, LAYERS, LINES, GAUGES));
        assertTrue(panels.panels().isEmpty(), "a hidden layer's feed stayed on the panel");
        assertNull(panels.setLayer(1, 1, "", "main", true, LAYERS, LINES, GAUGES), "showing a layer with a feed was refused as a line too many");
        assertEquals(14, panels.panels().getFirst().feed());
        assertNull(panels.removeObject(1, 1, "", "main", "view"));
        assertEquals(ProgramPanel.NO_FEED, panels.panels().getFirst().feed(), "a removed feed stayed");
        ProgramPanel only = new ProgramPanel(2, "Cam", List.of(), List.of()).withFeed(1_000_001);
        assertFalse(only.isEmpty(), "a panel with only a feed is empty and never sent");
        ByteBuf buf = Unpooled.buffer();
        HudPanelsPayload.STREAM_CODEC.encode(buf, new HudPanelsPayload(List.of(only)));
        assertEquals(List.of(only), HudPanelsPayload.STREAM_CODEC.decode(buf).panels());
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
