package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import com.voidreclaimer.station.RepairBayView;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/**
 * The Repair Bay's screen (crash plan PR 11, bay-look): what it says for each status, and its panes, which stack under the strip with room
 * for PR 8's work pane, and whose lines fit their room.
 */
class RepairBayScreenTest {
    private static RepairBayView view(Status status, BlockPos at, int inside, String vessel) {
        return new RepairBayView(status, 24, 12, 32, at, inside, vessel, 256);
    }

    private static String key(Component text) {
        return ((TranslatableContents) text.getContents()).getKey();
    }

    private static Object[] args(Component text) {
        return ((TranslatableContents) text.getContents()).getArgs();
    }

    @Test
    void theStripSaysFormedGreenTroubleAmberAndNotFormedRed() {
        for (Status status : Status.values()) {
            StatusStrip.State state = RepairBayLines.state(view(status, null, 0, ""));
            StatusStrip.State want = switch (status) {
                case FORMED, HOLDING, WORKING, DONE -> StatusStrip.RUNNING;
                case CROWDED, UNLOADED, SHORT -> StatusStrip.WARNING;
                case LET_GO -> StatusStrip.OFF;
                default -> StatusStrip.STOPPED;
            };
            assertEquals(want, state, status + "'s mark");
            assertEquals("screen.void_reclaimer.repair_bay.strip." + status.name().toLowerCase(java.util.Locale.ROOT), key(RepairBayLines.word(view(status, null, 0, ""))));
        }
    }

    @Test
    void theFramePaneSaysTheSizeOrTheGapsPlace() {
        List<RepairBayLines.Line> formed = RepairBayLines.frame(view(Status.HOLDING, null, 1, "Tug"));
        assertEquals(RepairBayLines.KEY + "frame.size", key(formed.get(0).text()));
        assertEquals(List.of(24, 12, 32), List.of(args(formed.get(0).text())));
        List<RepairBayLines.Line> gap = RepairBayLines.frame(new RepairBayView(Status.OPEN, 0, 0, 0, new BlockPos(20_008, 207, -20_000), 0, "", 256));
        assertEquals(RepairBayLines.KEY + "frame.gap", key(gap.get(0).text()));
        assertEquals(List.of(20_008, 207, -20_000), List.of(args(gap.get(0).text())), "the gap's place");
        assertEquals(Kit.CRITICAL, gap.get(0).colour(), "a gap is red");
        assertEquals(RepairBayLines.KEY + "frame.nowhere", key(RepairBayLines.frame(new RepairBayView(Status.OPEN, 0, 0, 0, null, 0, "", 256)).get(0).text()));
        assertEquals(List.of(200), List.of(args(RepairBayLines.frame(new RepairBayView(Status.TOO_BIG, 0, 0, 0, null, 0, "", 200)).get(0).text())),
                "too big names the config's largest side");
        // Part of the frame not loaded: a bay that was formed keeps its size; one that was not says so.
        assertEquals(RepairBayLines.KEY + "frame.size", key(RepairBayLines.frame(view(Status.UNLOADED, null, 0, "")).get(0).text()));
        assertEquals(RepairBayLines.KEY + "frame.unloaded", key(RepairBayLines.frame(new RepairBayView(Status.UNLOADED, 0, 0, 0, null, 0, "", 256)).get(0).text()));
    }

    @Test
    void theVesselPaneNamesTheOneHeldAndCutsOnlyItsName() {
        List<RepairBayLines.Line> held = RepairBayLines.vessel(view(Status.HOLDING, null, 1, "Kestrel"), HudShortFormsTest::width, 100);
        assertEquals(RepairBayLines.KEY + "vessel.held", key(held.get(0).text()));
        assertEquals("Kestrel", args(held.get(0).text())[0]);
        assertNull(held.get(0).whole(), "a name that fits is whole");
        RepairBayLines.Line cut = RepairBayLines.vessel(view(Status.HOLDING, null, 1, "Kestrel Deep Salvage Tug Number Nine"), HudShortFormsTest::width, 60).get(0);
        String shown = (String) args(cut.text())[0];
        assertTrue(shown.endsWith("...") && HudShortFormsTest.width(shown.replace("...", "")) + 6 <= 60, "the name cut to its room: " + shown);
        assertNotNull(cut.whole(), "a cut name is read whole under the mouse");
        assertEquals("Kestrel Deep Salvage Tug Number Nine", args(cut.whole())[0]);
        assertEquals(RepairBayLines.KEY + "vessel.held_unnamed", key(RepairBayLines.vessel(view(Status.HOLDING, null, 1, ""), HudShortFormsTest::width, 100).get(0).text()));
        RepairBayLines.Line crowd = RepairBayLines.vessel(view(Status.CROWDED, null, 3, ""), HudShortFormsTest::width, 100).get(0);
        assertEquals(List.of(3), List.of(args(crowd.text())), "a crowd says how many are inside");
        assertEquals(Kit.CAUTION, crowd.colour());
        assertEquals(RepairBayLines.KEY + "vessel.not_formed", key(RepairBayLines.vessel(view(Status.OPEN, null, 0, ""), HudShortFormsTest::width, 100).get(0).text()));
        // Kept formed while part of the frame is not loaded, it holds nothing, and says why.
        assertEquals(RepairBayLines.KEY + "vessel.unloaded", key(RepairBayLines.vessel(view(Status.UNLOADED, null, 0, ""), HudShortFormsTest::width, 100).get(0).text()));
    }

    private static final com.voidreclaimer.helper.RepairWork.Lack LACK = new com.voidreclaimer.helper.RepairWork.Lack(false,
            net.minecraft.resources.ResourceLocation.parse("void_reclaimer:quantum_receiver"));

    /** The WORK pane's lines, each name 60 px of room: a dust kind named "Ice", an item "Sub-Light Quantum Receiver". */
    private static List<RepairBayLines.Line> work(RepairBayView view) {
        return RepairBayLines.work(view, HudShortFormsTest::width, key -> 60,
                lack -> Component.literal(lack.dust() ? "Ice" : "Sub-Light Quantum Receiver"));
    }

    private static RepairBayView working(Status status, int feShort, com.voidreclaimer.helper.RepairWork.Lack lack) {
        return view(status, null, 1, "Tug").withWork(new RepairBayView.Work(37, 112, 9_600, 16_000, 200, feShort, 12_480, lack));
    }

    @Test
    void theWorkPaneSaysWhatItDoesAndWhatItPutBackAndMended() {
        List<RepairBayLines.Line> working = work(working(Status.WORKING, 0, null));
        assertEquals(RepairBayLines.KEY + "work.working", key(working.get(0).text()));
        assertEquals(Kit.OK, working.get(0).colour());
        assertEquals(List.of(200), List.of(args(working.get(1).text())), "a block's cost");
        assertEquals(RepairBayLines.KEY + "work.counts", key(working.get(2).text()));
        assertEquals(List.of(37, 112), List.of(args(working.get(2).text())), "put back, then mended");
        assertEquals(RepairBayLines.KEY + "work.checking", key(work(working(Status.HOLDING, 0, null)).get(0).text()));
        List<RepairBayLines.Line> done = work(working(Status.DONE, 0, null));
        assertEquals(RepairBayLines.KEY + "work.done", key(done.get(0).text()));
        assertEquals(List.of(37, 112), List.of(args(done.get(1).text())), "done keeps its counts");
        assertEquals(RepairBayLines.KEY + "work.idle", key(work(working(Status.FORMED, 0, null)).get(0).text()));
        assertEquals(RepairBayLines.KEY + "work.not_formed", key(work(new RepairBayView(Status.OPEN, 0, 0, 0, null, 0, "", 256)).get(0).text()));
    }

    @Test
    void shortTheWorkPaneSaysWhatItLacksAndHowToGiveItThat() {
        List<RepairBayLines.Line> power = work(working(Status.SHORT, 450, null));
        assertEquals(RepairBayLines.KEY + "work.short_energy", key(power.get(0).text()));
        assertEquals(List.of(450), List.of(args(power.get(0).text())), "a block's Forge Energy");
        assertEquals(Kit.CAUTION, power.get(0).colour());
        assertEquals(RepairBayLines.KEY + "work.short_energy_how", key(power.get(1).text()));
        assertEquals(RepairBayLines.KEY + "work.counts", key(power.get(2).text()), "the counts stay while it waits");
        // Power first: a bay short of Forge Energy says so even with an item lack left over.
        assertEquals(RepairBayLines.KEY + "work.short_energy", key(work(working(Status.SHORT, 450, LACK)).get(0).text()));
        com.voidreclaimer.helper.RepairWork.Lack dust = new com.voidreclaimer.helper.RepairWork.Lack(true, net.minecraft.resources.ResourceLocation.parse("void_reclaimer:ice"));
        List<RepairBayLines.Line> dusty = work(working(Status.SHORT, 0, dust));
        assertEquals(RepairBayLines.KEY + "work.short_dust", key(dusty.get(0).text()));
        assertEquals("Ice", ((Component) args(dusty.get(0).text())[0]).getString());
        assertNull(dusty.get(0).whole(), "a short name is whole");
        assertEquals(RepairBayLines.KEY + "work.short_dust_how", key(dusty.get(1).text()));
        // A long item name is cut to its room, and read whole under the mouse.
        RepairBayLines.Line item = work(working(Status.SHORT, 0, LACK)).get(0);
        assertEquals(RepairBayLines.KEY + "work.short_item", key(item.text()));
        String shown = (String) args(item.text())[0];
        assertTrue(shown.endsWith("...") && HudShortFormsTest.width(shown) <= 60, "the item's name cut to its room: " + shown);
        assertEquals("Sub-Light Quantum Receiver", ((Component) args(item.whole())[0]).getString());
        assertEquals(RepairBayLines.KEY + "work.short_item_how", key(work(working(Status.SHORT, 0, LACK)).get(1).text()));
        assertEquals(RepairBayLines.KEY + "work.short_nothing", key(work(working(Status.SHORT, 0, null)).get(0).text()));
    }

    @Test
    void theVesselPaneSaysHowManyBlocksItsCopyKeeps() {
        for (Status status : new Status[] {Status.HOLDING, Status.WORKING, Status.SHORT}) {
            List<RepairBayLines.Line> lines = RepairBayLines.vessel(working(status, 0, null), HudShortFormsTest::width, 100);
            assertEquals(RepairBayLines.KEY + "vessel.copy", key(lines.get(1).text()), status + " shows the copy");
            assertEquals(List.of(12_480), List.of(args(lines.get(1).text())));
            assertEquals(RepairBayLines.KEY + "vessel.held_how", key(lines.get(2).text()));
        }
        RepairBayView one = view(Status.HOLDING, null, 1, "Tug").withWork(new RepairBayView.Work(0, 0, 0, 0, 0, 0, 1, null));
        assertEquals(RepairBayLines.KEY + "vessel.copy_one", key(RepairBayLines.vessel(one, HudShortFormsTest::width, 100).get(1).text()));
        List<RepairBayLines.Line> none = RepairBayLines.vessel(view(Status.HOLDING, null, 1, "Tug"), HudShortFormsTest::width, 100);
        assertEquals(2, none.size(), "no copy kept: no copy line");
        assertEquals(RepairBayLines.KEY + "vessel.held_how", key(none.get(1).text()));
        for (Status status : new Status[] {Status.HOLDING, Status.WORKING, Status.SHORT}) {
            List<RepairBayLines.Line> helmless = RepairBayLines.vessel(working(status, 0, null).withHelmless(true), HudShortFormsTest::width, 100);
            assertEquals(RepairBayLines.KEY + "vessel.held_no_helm", key(helmless.get(2).text()), status + ": no thrust lets a vessel with no Helm go");
        }
        assertEquals(RepairBayLines.KEY + "vessel.done", key(RepairBayLines.vessel(working(Status.DONE, 0, null), HudShortFormsTest::width, 100).get(0).text()));
    }

    /** Formed and holding none with one inside, that one is too fast: the screen says so, never "none inside" (bay-too-fast-line). */
    @Test
    void aVesselInsideTooFastToHoldIsSaid() {
        RepairBayView fast = view(Status.FORMED, null, 1, "");
        assertEquals(StatusStrip.WARNING, RepairBayLines.state(fast));
        assertEquals(RepairBayLines.KEY + "strip.too_fast", key(RepairBayLines.word(fast)));
        List<RepairBayLines.Line> lines = RepairBayLines.vessel(fast, HudShortFormsTest::width, 100);
        assertEquals(List.of(RepairBayLines.KEY + "vessel.too_fast", RepairBayLines.KEY + "vessel.too_fast_how"), lines.stream().map(line -> key(line.text())).toList());
        assertEquals(Kit.CAUTION, lines.get(0).colour());
        assertEquals(RepairBayLines.KEY + "vessel.none", key(RepairBayLines.vessel(view(Status.FORMED, null, 0, ""), HudShortFormsTest::width, 100).get(0).text()));
        assertEquals(RepairBayLines.KEY + "strip.let_go", key(RepairBayLines.word(view(Status.LET_GO, null, 1, ""))), "one let go is no fast one");
    }

    @Test
    void thePanesStackUnderTheStripWithRoomForTheWorkPane() {
        assertTrue(RepairBayScreen.STRIP_Y + StatusStrip.HEIGHT <= RepairBayScreen.PANES_TOP, "the strip runs into the first pane");
        assertEquals(List.of(2, 3, 3), java.util.Arrays.stream(RepairBayScreen.PANE_LINES).boxed().toList(), "FRAME, VESSEL and WORK");
        for (int[] lines : new int[][] {RepairBayScreen.PANE_LINES, {2, 3, 4}}) {
            for (int pane = 1; pane < lines.length; pane++) {
                assertTrue(RepairBayScreen.paneBottom(lines, pane - 1) < RepairBayScreen.paneTop(lines, pane), "pane " + pane + " meets the one above");
            }
            for (int pane = 0; pane < lines.length; pane++) {
                assertTrue(RepairBayScreen.paneTop(lines, pane) + 3 + PaneHeader.HEIGHT <= RepairBayScreen.firstLineY(lines, pane), "pane " + pane + "'s header runs into its lines");
            }
            // A 720p window at GUI scale 3 is 240 tall.
            assertTrue(RepairBayScreen.height(lines) <= 236, "the panel is " + RepairBayScreen.height(lines) + " tall with panes of " + java.util.Arrays.toString(lines));
            assertTrue(RepairBayScreen.paneBottom(lines, lines.length - 1) < RepairBayScreen.height(lines), "the last pane leaves the panel");
        }
        assertEquals(RepairBayScreen.height(RepairBayScreen.PANE_LINES), RepairBayScreen.HEIGHT);
        for (Status status : Status.values()) {
            RepairBayView each = view(status, new BlockPos(1, 2, 3), 2, "Tug").withWork(new RepairBayView.Work(1, 2, 3, 4, 5, 0, 9, LACK));
            assertTrue(RepairBayLines.frame(each).size() <= RepairBayScreen.PANE_LINES[0], status + ": more frame lines than the pane has");
            assertTrue(RepairBayLines.vessel(each, HudShortFormsTest::width, 100).size() <= RepairBayScreen.PANE_LINES[1], status + ": more vessel lines than the pane has");
            assertTrue(work(each).size() <= RepairBayScreen.PANE_LINES[2], status + ": more work lines than the pane has");
        }
    }

    /** The Let go button (bay-let-go) can be pressed only while a vessel is held, and never by a spectator, whose presses the server drops. */
    @Test
    void letGoCanBePressedOnlyWhileAVesselIsHeld() {
        for (Status status : Status.values()) {
            boolean held = status == Status.HOLDING || status == Status.WORKING || status == Status.SHORT;
            assertEquals(held, RepairBayScreen.canLetGo(view(status, null, 1, "Tug"), false), "the button at " + status);
            assertEquals(false, RepairBayScreen.canLetGo(view(status, null, 1, "Tug"), true), "a spectator's button at " + status);
        }
    }

    @Test
    void theLetGoButtonStandsBesideTheTitleClearOfTheStrip() throws Exception {
        JsonObject lang = lang();
        assertTrue(RepairBayScreen.LEFT + HudShortFormsTest.width(lang.get("block.void_reclaimer.repair_bay").getAsString()) + 4 <= RepairBayScreen.LET_GO_X,
                "the title runs under the button");
        assertEquals(RepairBayScreen.WIDTH - 6, RepairBayScreen.LET_GO_X + RepairBayScreen.LET_GO_WIDTH, "the button ends where the strip does");
        assertTrue(RepairBayScreen.LET_GO_Y > 0 && RepairBayScreen.LET_GO_Y + RepairBayScreen.LET_GO_HEIGHT <= RepairBayScreen.STRIP_Y, "the button runs into the strip");
        String label = lang.get(RepairBayLines.KEY + "let_go").getAsString();
        assertTrue(HudShortFormsTest.width(label) <= RepairBayScreen.LET_GO_WIDTH - 2 * KitButton.EDGE, "\"" + label + "\" is cut on the button");
        assertTrue(lang.get(RepairBayLines.KEY + "vessel.held_no_helm").getAsString().contains(label), "the way out names the button as it is labelled");
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(RepairBayScreenTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    @Test
    void everyLineFitsItsRoomInEnglish() throws Exception {
        JsonObject lang = lang();
        // The widest each placeholder takes: a gap ten million blocks out (past it, the line is cut and read whole under the mouse), the
        // largest box, the config's largest side and a crowd of 99; a vessel's name is cut to its own room.
        Map<String, Object[]> args = Map.of("frame.gap", new Object[] {"-9999999", "-2032", "-9999999"}, "frame.size", new Object[] {"256", "256", "256"},
                "frame.too_small", new Object[] {"3"}, "frame.too_big", new Object[] {"256"}, "vessel.crowded", new Object[] {"99"}, "vessel.held", new Object[] {""},
                "vessel.copy", new Object[] {"50000"}, "work.cost", new Object[] {"999999"}, "work.counts", new Object[] {"99999", "99999"},
                "work.short_energy", new Object[] {"999999"});
        // Names are cut to their own room: the dust's and the item's lines are measured with none.
        args = new java.util.HashMap<>(args);
        args.put("work.short_dust", new Object[] {""});
        args.put("work.short_item", new Object[] {""});
        // ✓, ▲ and ■ are no wider than 9 px in Minecraft's font; the word gives way to the power bar, its percent going first.
        int stripRoom = StatusStrip.wordRoom(6 + 9 + 4, RepairBayScreen.WIDTH - 6 - StatusStrip.BAR);
        List<String> tooWide = new ArrayList<>();
        int found = 0;
        for (String key : lang.keySet()) {
            if (!key.startsWith(RepairBayLines.KEY)) {
                continue;
            }
            found++;
            String part = key.substring(RepairBayLines.KEY.length());
            String text = String.format(lang.get(key).getAsString(), args.getOrDefault(part, new Object[0]));
            int room = part.startsWith("strip.") ? stripRoom : RepairBayScreen.TEXT_ROOM;
            if (HudShortFormsTest.width(text) > room) {
                tooWide.add(part + " \"" + text + "\" " + HudShortFormsTest.width(text) + " of " + room);
            }
        }
        assertTrue(found >= 50, "found only " + found + " of the screen's lines");
        assertEquals(List.of(), tooWide, "lines wider than their room");
    }
}
