package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.screen.FabricatorScreen;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.CoreCharging;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.monolith.MonolithMenu;
import com.voidreclaimer.network.ProbeChartPayload;
import com.voidreclaimer.probe.ProbeChart;
import com.voidreclaimer.probe.ProbeMenu;
import com.voidreclaimer.relic.Archives;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.PagedChestMenu;
import com.voidreclaimer.station.StationAnchorMenu;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DebugScreensTest {
    /**
     * The screens of ours that {@code /vrphoto screen} does not open, and why: each needs more than a made-up menu. A new screen is in
     * {@code DebugScreens} or here, with its reason, in the same PR ({@code docs/design/ui.md}).
     */
    private static final Map<String, String> NO_OPENER = Map.of(
            "PhotoModeScreen", "the photo tool itself, which /vrphoto opens",
            "ModuleWheelScreen", "closes itself on its first tick unless the player has tool mounts and holds the wheel key");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The classes under {@code client/} that extend {@code Screen} or {@code AbstractContainerScreen}, by their source. */
    private static Set<String> screens() throws IOException {
        Pattern screen = Pattern.compile("class\\s+(\\w+)\\s+extends\\s+(?:Screen|AbstractContainerScreen)\\b");
        Set<String> names = new TreeSet<>();
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java/com/voidreclaimer/client"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = screen.matcher(Files.readString(file));
                while (matcher.find()) {
                    names.add(matcher.group(1));
                }
            }
        }
        return names;
    }

    /** Whether {@code DebugScreens} makes one: {@code new X(...)}, or a {@code picture} factory of X. */
    private static boolean opens(String opener, String screen) {
        return Pattern.compile("new\\s+" + screen + "\\s*\\(|\\b" + screen + "\\s*\\.\\s*picture\\s*\\(").matcher(opener).find();
    }

    @Test
    void everyScreenHasAnOpenerOrAReasonItHasNone() throws IOException {
        Set<String> screens = screens();
        assertTrue(screens.size() >= 14, "the scan found only " + screens + ", so it has stopped working");
        String opener = Files.readString(root().resolve("src/main/java/com/voidreclaimer/client/debug/DebugScreens.java"));
        Set<String> without = new TreeSet<>();
        for (String screen : screens) {
            if (!opens(opener, screen) && !NO_OPENER.containsKey(screen)) {
                without.add(screen);
            }
        }
        assertEquals(Set.of(), without, "screens with no opener in DebugScreens and no reason in NO_OPENER: give each an opener (docs/design/ui.md)");
        for (Map.Entry<String, String> reason : NO_OPENER.entrySet()) {
            assertTrue(screens.contains(reason.getKey()), reason.getKey() + " has a reason for having no opener but is not a screen any more");
            assertFalse(opens(opener, reason.getKey()), reason.getKey() + " has an opener now: drop its reason");
            assertFalse(reason.getValue().isBlank(), reason.getKey() + " has no reason");
        }
    }

    /**
     * Every method of {@code DebugScreens} that makes a screen is used by an entry of {@code OWN} (vanilla's twins are scanned by {@code VanillaScreensTest}): the opener scan above reads the
     * whole file, so an entry taken out of the list while its method stays would leave a screen with no opener and the scan content.
     */
    @Test
    void everyMethodThatMakesAScreenIsUsedByAnEntry() throws IOException {
        String opener = Files.readString(root().resolve("src/main/java/com/voidreclaimer/client/debug/DebugScreens.java"));
        Matcher list = Pattern.compile("OWN = List\\.of\\((.*?)\\);\\s*\\n", Pattern.DOTALL).matcher(opener);
        assertTrue(list.find(), "the scan could not find OWN = List.of(...)");
        String entries = list.group(1);
        Matcher method = Pattern.compile("static [A-Za-z.]*Screen\\s+(\\w+)\\(").matcher(opener);
        Set<String> makers = new TreeSet<>();
        Set<String> unused = new TreeSet<>();
        while (method.find()) {
            String name = method.group(1);
            makers.add(name);
            if (!Pattern.compile("::" + name + "\\b|\\b" + name + "\\s*\\(").matcher(entries).find()) {
                unused.add(name);
            }
        }
        assertTrue(makers.size() >= 10, "the scan found only " + makers + ", so it has stopped working");
        assertEquals(Set.of(), unused, "methods that make a screen no entry in DebugScreens.OWN uses");
    }

    @Test
    void everyNameIsOneWordSaidOnceWithAWordAboutIt() {
        Set<String> seen = new HashSet<>();
        for (DebugScreens.Entry entry : DebugScreens.ENTRIES) {
            assertTrue(entry.name().matches("[a-z_]+"), entry.name() + " is not one lower-case word, which the command takes");
            assertTrue(seen.add(entry.name()), entry.name() + " is listed twice");
            assertFalse(entry.about().isBlank(), entry.name() + " says nothing about what it shows");
        }
        assertEquals(DebugScreens.ENTRIES.size(), DebugScreens.names().size());
    }

    @Test
    void theDebugCommandsDocListsEveryName() throws IOException {
        String row = Files.readAllLines(root().resolve("docs/debug-commands.md")).stream()
                .filter(line -> line.startsWith("| `screen`, `screen NAME` |")).findFirst().orElse("");
        assertFalse(row.isEmpty(), "the `screen` row of docs/debug-commands.md has moved or gone: this test looks for it by its first cell");
        for (DebugScreens.Entry entry : DebugScreens.ENTRIES) {
            assertTrue(row.contains("`" + entry.name() + "`"), "`" + entry.name() + "` is a name /vrphoto screen takes but the `screen` row of docs/debug-commands.md does not say it");
        }
    }

    @Test
    void theMadeUpBackupCoreHasTheLongestNameACoreTakes() {
        assertEquals(BackupCoreBlockEntity.MAX_NAME_LENGTH, DebugScreens.BACKUP_CORE_NAME.length(),
                "the name box should be exactly full: a longer name is cut by setName, a shorter one hides how the box fits");
        assertEquals(DebugScreens.BACKUP_CORE_NAME, DebugScreens.BACKUP_CORE_NAME.strip(), "a core's name is stripped, so this one would not read as typed");
    }

    @Test
    void theMadeUpBackupCoreStandsAtTheOriginWhateverThePlayerDoes() {
        assertEquals(net.minecraft.core.BlockPos.ZERO, DebugScreens.BACKUP_CORE_AT, "a fixed place, as the Artificial Mass picture's block has: the picture is the same wherever the player is");
    }

    @Test
    void theMadeUpBackupCoreIsThreeFifthsOfTheWayToItsNextCharge() {
        for (int ticks : new int[] {20, 12_000, 1_000_000}) {
            assertEquals(0.6f, CoreCharging.fraction(DebugScreens.backupCoreSunProgress(ticks), ticks), 0.001f,
                    "the sunlight bar should stand at 60% when a charge takes " + ticks + " ticks: the progress counts light-ticks, ticks times full sky light");
        }
    }

    @Test
    void theProbeHasANumberForEveryDataSlotItsMenuHolds() {
        Set<Integer> all = new HashSet<>();
        for (int slot = 0; slot < ProbeMenu.DATA; slot++) {
            all.add(slot);
        }
        assertEquals(all, slotsGiven(DebugScreens.PROBE_NUMBERS, "Probe Launcher"), "the menu holds a data slot the made-up launcher does not fill, or one it no longer has");
    }

    @Test
    void theMadeUpLauncherIsReadyWithItsBoxesShowingAndEveryNumberFitsADataSlot() {
        for (int[] number : DebugScreens.PROBE_NUMBERS) {
            assertTrue(number[1] >= Short.MIN_VALUE && number[1] <= Short.MAX_VALUE, "slot " + number[0] + " holds " + number[1] + ", which a data slot's 16 bits cannot carry");
        }
        assertEquals(0, number(DebugScreens.PROBE_NUMBERS, ProbeMenu.STATUS), "the picture shows the launcher ready: the green line that says how long the flight takes");
        assertEquals(0, number(DebugScreens.PROBE_NUMBERS, ProbeMenu.BLIND), "blind swaps the three aim boxes for a heading: the picture shows the boxes");
        assertEquals(DebugScreens.PROBE_RANGE, number(DebugScreens.PROBE_NUMBERS, ProbeMenu.RANGE), "the reach the screen says and the ring the map draws are one number");
    }

    @Test
    void theFabricatorHasANumberForEveryDataSlotItsMenuHolds() {
        Set<Integer> all = new HashSet<>();
        for (int slot = 0; slot < FabricatorMenu.DATA; slot++) {
            all.add(slot);
        }
        assertEquals(all, slotsGiven(DebugScreens.FABRICATOR_NUMBERS, "Fabricator"), "the menu holds a data slot the made-up Fabricator does not fill, or one it no longer has");
    }

    @Test
    void theMadeUpFabricatorIsMidwayThroughAJobOnEnergyWithRoomInItsOutput() {
        for (int[] number : DebugScreens.FABRICATOR_NUMBERS) {
            assertTrue(number[1] >= Short.MIN_VALUE && number[1] <= Short.MAX_VALUE, "slot " + number[0] + " holds " + number[1] + ", which a data slot's 16 bits cannot carry");
        }
        int progress = number(DebugScreens.FABRICATOR_NUMBERS, FabricatorMenu.PROGRESS);
        int total = number(DebugScreens.FABRICATOR_NUMBERS, FabricatorMenu.TOTAL);
        assertTrue(progress > 0 && progress < total, "the front job is partway: its bar is part full and the status line says Working with a percentage (" + progress + " of " + total + ")");
        assertEquals(0, number(DebugScreens.FABRICATOR_NUMBERS, FabricatorMenu.WAITING), "waiting swaps the Working line for Output full: the picture shows the job at work");
        assertEquals(1, number(DebugScreens.FABRICATOR_NUMBERS, FabricatorMenu.POWERED), "the powered line is the widest the status column carries: the picture shows it");
        assertEquals(DebugScreens.FABRICATOR_PROGRESS, progress, "the front job in the queue and the menu's numbers are one job");
        assertEquals(DebugScreens.FABRICATOR_TOTAL, total, "the front job in the queue and the menu's numbers are one job");
    }

    @Test
    void theMadeUpFabricatorsQueueIsFullAndNeverMoreThanTheConfigHoldsOrTheScreenDraws() {
        assertEquals(8, DebugScreens.fabricatorJobCount(8), "a queue of the default size is full: Queue 8/8, never 9/8");
        assertEquals(3, DebugScreens.fabricatorJobCount(3), "a queue the config makes smaller is full at that size");
        assertEquals(FabricatorScreen.QUEUE_CELLS, DebugScreens.fabricatorJobCount(FabricatorScreen.QUEUE_CELLS), "the largest queue fills every cell the screen draws");
        assertEquals(FabricatorScreen.QUEUE_CELLS, DebugScreens.fabricatorJobCount(64), "the screen draws no more jobs than it has cells");
        assertEquals(9, FabricatorScreen.QUEUE_CELLS, "the screen draws three rows of three cells, and the config's largest queue is nine");
    }

    @Test
    void theMadeUpAimIsTheWidestTheBoxesTakeAndInsideTheLaunchersReach() {
        assertEquals(9, Integer.toString(DebugScreens.PROBE_AIM.getX()).length(), "an aim box takes nine characters: the widest is a minus sign and eight digits");
        double distance = Math.hypot(DebugScreens.PROBE_AIM.getX() - DebugScreens.PROBE_AT.getX(), DebugScreens.PROBE_AIM.getZ() - DebugScreens.PROBE_AT.getZ());
        assertTrue(distance < DebugScreens.PROBE_RANGE, "the aim is " + distance + " blocks off, outside the reach: the line would not read ready");
        assertTrue(Math.abs(DebugScreens.PROBE_AIM.getX()) <= 29_999_999 && Math.abs(DebugScreens.PROBE_AIM.getZ()) <= 29_999_999, "an aim past the world's edge is no aim");
    }

    @Test
    void theMadeUpMapHasOneMarkOfEveryKindInsideTheRingAroundTheLauncher() {
        ProbeChartPayload chart = DebugScreens.probeChart();
        assertEquals(DebugScreens.PROBE_AT.getX(), chart.x());
        assertEquals(DebugScreens.PROBE_AT.getY(), chart.y());
        assertEquals(DebugScreens.PROBE_AT.getZ(), chart.z());
        List<ProbeChart.Point> marks = chart.marks();
        assertEquals(DebugScreens.PROBE_MARKS.length, marks.size(), "a mark was lost in the payload's flat list");
        Set<Integer> kinds = new HashSet<>();
        for (ProbeChart.Point mark : marks) {
            kinds.add(mark.kind());
            double distance = Math.hypot(mark.x() - chart.x(), mark.z() - chart.z());
            assertTrue(distance < DebugScreens.PROBE_RANGE, "a mark " + distance + " blocks off is outside the ring");
            assertTrue(Math.abs(mark.x()) <= 30_000_000 && Math.abs(mark.z()) <= 30_000_000, "a mark past the world's edge");
        }
        assertEquals(Set.of(ProbeChart.RELAY_LIT, ProbeChart.RELAY_DARK, ProbeChart.SHELL, ProbeChart.WRECK), kinds, "a kind of mark the map names has none on the picture");
    }

    @Test
    void theShellListShowsEveryStatusAnotherDimensionAndASecondPage() {
        List<ShellRow> rows = DebugScreens.shellRows();
        Set<String> statuses = new HashSet<>();
        for (ShellRow row : rows) {
            statuses.add(row.status());
        }
        assertEquals(Set.of(ShellRow.READY, ShellRow.OUT_OF_RANGE, ShellRow.WRECK, ShellRow.OLD_COPY), statuses, "a new status needs a made-up row");
        assertTrue(rows.stream().anyMatch(row -> !row.sameDimension()), "no shell in another dimension");
        assertTrue(rows.size() > 8, "the picker pages after eight rows: the second page and its Next button need more");
        assertTrue(rows.stream().anyMatch(row -> row.recoverable() && row.distance() >= 100_000), "the widest row is an old copy six digits off: keep one, it is what clipped");
        assertEquals(rows.size(), rows.stream().map(ShellRow::shell).distinct().count(), "two shells share an id");
        assertEquals(rows.size(), rows.stream().map(ShellRow::number).distinct().count(), "two shells share a number");
        assertTrue(rows.stream().anyMatch(ShellRow::showsBattery) && rows.stream().anyMatch(row -> row.drone() && !row.showsBattery()),
                "the picture needs a drone with its battery and one the server hasn't loaded");
    }

    @Test
    void theMonolithHasANumberForEveryDataSlotItsMenuHolds() {
        Set<Integer> given = new HashSet<>();
        for (int[] number : DebugScreens.MONOLITH_NUMBERS) {
            assertTrue(given.add(number[0]), "slot " + number[0] + " is set twice");
        }
        Set<Integer> all = new HashSet<>();
        for (int slot = 0; slot < MonolithMenu.DATA; slot++) {
            all.add(slot);
        }
        assertEquals(all, given, "the menu holds a data slot the made-up Monolith does not fill, or one it no longer has");
        for (int[] number : DebugScreens.MONOLITH_NUMBERS) {
            if (number[0] == MonolithMenu.ARCHIVE_STATE) {
                assertTrue(number[1] >= 0 && number[1] < Archives.State.values().length, "the archive state is not one of the states");
            }
        }
    }

    private static Set<Integer> slotsGiven(int[][] numbers, String screen) {
        Set<Integer> given = new HashSet<>();
        for (int[] number : numbers) {
            assertTrue(given.add(number[0]), screen + ": slot " + number[0] + " is set twice");
        }
        return given;
    }

    private static int number(int[][] numbers, int slot) {
        for (int[] number : numbers) {
            if (number[0] == slot) {
                return number[1];
            }
        }
        throw new AssertionError("no number for slot " + slot);
    }

    @Test
    void theStationScreensHaveANumberForEveryDataSlotTheirMenusHold() {
        Set<Integer> core = new HashSet<>();
        for (int slot = 0; slot < PagedChestMenu.PAGED_DATA; slot++) {
            core.add(slot);
        }
        assertEquals(core, slotsGiven(DebugScreens.STATION_CORE_NUMBERS, "Station Core"), "the Core's menu holds a data slot the made-up one does not fill");
        Set<Integer> anchor = new HashSet<>();
        for (int slot = 0; slot < StationAnchorMenu.DATA; slot++) {
            anchor.add(slot);
        }
        assertEquals(anchor, slotsGiven(DebugScreens.STATION_ANCHOR_NUMBERS, "Station Anchor"), "the Anchor's menu holds a data slot the made-up one does not fill");
    }

    @Test
    void theMadeUpChestsShowTheirLastPageWithAClosedSlotOnIt() {
        for (int[][] numbers : new int[][][] {DebugScreens.STATION_CORE_NUMBERS, DebugScreens.STATION_ANCHOR_NUMBERS}) {
            int open = number(numbers, PagedChestMenu.OPEN);
            int pages = number(numbers, PagedChestMenu.PAGES);
            assertEquals(PagedChestMenu.pages(open, 0), pages, "the page count is not what the menu counts for that many slots");
            assertEquals(pages - 1, number(numbers, PagedChestMenu.PAGE), "the picture is meant to show the last page, the widest line");
            assertTrue(pages > 1, "a chest on one page shows no page buttons");
            assertTrue(open % PagedChestMenu.PAGE_SLOTS != 0, "a full last page has no closed slot to show");
        }
        assertEquals(512, number(DebugScreens.STATION_CORE_NUMBERS, PagedChestMenu.OPEN), "the Core's chest grows to 512 slots at most");
        assertEquals(128, number(DebugScreens.STATION_ANCHOR_NUMBERS, PagedChestMenu.OPEN), "the Anchor's chest grows to 128 slots at most");
    }

    @Test
    void theAnchorsHalvesJoinBackToTheNumbersItIsMeantToShow() {
        int[][] numbers = DebugScreens.STATION_ANCHOR_NUMBERS;
        assertEquals(DebugScreens.ANCHOR_RESERVE, StationAnchorMenu.join(number(numbers, StationAnchorMenu.RESERVE_LOW), number(numbers, StationAnchorMenu.RESERVE_HIGH)));
        assertEquals(DebugScreens.ANCHOR_CAPACITY, StationAnchorMenu.join(number(numbers, StationAnchorMenu.CAPACITY_LOW), number(numbers, StationAnchorMenu.CAPACITY_HIGH)));
        assertEquals(DebugScreens.ANCHOR_MAX_BLOCKS, StationAnchorMenu.join(number(numbers, StationAnchorMenu.MAX_LOW), number(numbers, StationAnchorMenu.MAX_HIGH)));
        assertTrue(DebugScreens.ANCHOR_RESERVE > 0 && DebugScreens.ANCHOR_RESERVE < DebugScreens.ANCHOR_CAPACITY, "a holding Anchor has a reserve that is not empty and not full");
        assertTrue(DebugScreens.ANCHOR_CAPACITY >= 100_000_000, "the config lets the capacity reach 100,000,000: that is the line to fit");
        assertEquals(AnchorRules.HOLDING, number(numbers, StationAnchorMenu.STATE), "the picture shows the Anchor holding, which is the state with the most text");
        assertTrue(AnchorRules.secondsLeft(DebugScreens.ANCHOR_RESERVE, DebugScreens.ANCHOR_UPKEEP) >= 0, "a holding Anchor with an upkeep says how long it lasts");
    }

    @Test
    void theAnchorsLooksShowEachStripWithTheirOwnState() {
        assertEquals(AnchorRules.EMPTY, number(DebugScreens.anchorNumbers(AnchorRules.EMPTY, 0, 1), StationAnchorMenu.STATE));
        int[][] low = DebugScreens.anchorNumbers(AnchorRules.HOLDING, DebugScreens.ANCHOR_CAPACITY / 10, 1);
        int reserve = StationAnchorMenu.join(number(low, StationAnchorMenu.RESERVE_LOW), number(low, StationAnchorMenu.RESERVE_HIGH));
        assertEquals(DebugScreens.ANCHOR_CAPACITY / 10, reserve, "the low look's reserve travels in two halves");
        assertTrue(AnchorRules.low(reserve, DebugScreens.ANCHOR_CAPACITY, number(low, StationAnchorMenu.LOW_SHARE) / 1000.0), "the low look is under the share it warns at");
        assertEquals(0, number(DebugScreens.anchorNumbers(AnchorRules.SWITCHED_OFF, 5, 0), StationAnchorMenu.SWITCH), "the off look's switch is off");
        int[][] small = DebugScreens.smallAnchorNumbers();
        assertEquals(1, number(small, PagedChestMenu.PAGES), "the small look's chest is one page, so its page buttons hide");
        assertEquals(0, number(small, PagedChestMenu.PAGE));
        assertEquals(DebugScreens.SMALL_ANCHOR_SLOTS, number(small, PagedChestMenu.OPEN));
    }

    @Test
    void everyStateIsOneWordSaidOncePerScreenWithAWordAboutIt() {
        int withStates = 0;
        for (DebugScreens.Entry entry : DebugScreens.ENTRIES) {
            Set<String> seen = new HashSet<>();
            for (DebugScreens.State state : entry.states()) {
                assertTrue(state.name().matches("[a-z0-9_]+"), entry.name() + " " + state.name() + " is not one lower-case word or number, which the command takes");
                assertTrue(seen.add(state.name()), entry.name() + " lists the state " + state.name() + " twice");
                assertFalse(state.about().isBlank(), entry.name() + " " + state.name() + " says nothing about what it shows");
            }
            assertEquals(entry.states().stream().map(DebugScreens.State::name).toList(), DebugScreens.states(entry.name()), "the words the command suggests for " + entry.name());
            withStates += entry.states().isEmpty() || !DebugScreens.OWN.contains(entry) ? 0 : 1;
        }
        assertEquals(12, withStates, "the monolith, the backup core, the probe, the fabricator, its grid, its far screen, the Matter Extractor, the Station Anchor, the Control tab, the Gravity Generator, the Repair Bay and the marking wheel take a state (of our own screens; vanilla's twins are not counted here): the four n1118c-vrphoto-state asks for, the empty Grid, the far one set to pay from the body, the full extractor, the Anchor's strips, the Control tab's empty and reading lines, the generator switched off the Repair Bay's statuses and the wheel's letters");
        assertEquals(List.of(), DebugScreens.states("no_such_screen"));
    }

    @Test
    void theDebugCommandsDocListsEveryState() throws IOException {
        String row = Files.readAllLines(root().resolve("docs/debug-commands.md")).stream()
                .filter(line -> line.startsWith("| `screen`, `screen NAME` |")).findFirst().orElse("");
        for (DebugScreens.Entry entry : DebugScreens.ENTRIES) {
            for (DebugScreens.State state : entry.states()) {
                assertTrue(row.contains("`" + state.name() + "`"), "`" + entry.name() + " " + state.name() + "` is a look /vrphoto screen takes but the `screen` row of docs/debug-commands.md does not say it");
            }
        }
    }

    @Test
    void theMonolithHasALookForEveryStateItsArchiveLineCanBeIn() {
        List<String> words = DebugScreens.states("monolith");
        List<String> archive = java.util.Arrays.stream(Archives.State.values()).map(state -> state.name().toLowerCase(java.util.Locale.ROOT)).toList();
        assertEquals(archive, words, "the archive line says one thing for each Archives.State: each wants a look, or the line is never seen");
        for (Archives.State state : Archives.State.values()) {
            int[][] numbers = DebugScreens.monolithNumbers(state);
            assertEquals(state.ordinal(), number(numbers, MonolithMenu.ARCHIVE_STATE), state + ": the look is not the state it is named for");
            assertEquals(DebugScreens.MONOLITH_NUMBERS.length, numbers.length);
            for (int[] plain : DebugScreens.MONOLITH_NUMBERS) {
                boolean shortOfShards = state == Archives.State.NEEDS_SHARDS && plain[0] == MonolithMenu.SHARDS;
                // Dark is no power: the strip's ■ and its empty bar come with it.
                boolean darkStrip = state == Archives.State.DARK && (plain[0] == MonolithMenu.LIT || plain[0] == MonolithMenu.POWER);
                if (plain[0] != MonolithMenu.ARCHIVE_STATE && !shortOfShards && !darkStrip) {
                    assertEquals(plain[1], number(numbers, plain[0]), state + ": the look changed slot " + plain[0] + ", which it should leave as the plain picture has it");
                }
            }
        }
    }

    @Test
    void theDarkLookIsUnlitWithNoPowerAndTheOthersLit() {
        int[][] dark = DebugScreens.monolithNumbers(Archives.State.DARK);
        assertEquals(0, number(dark, MonolithMenu.LIT), "the dark look's strip says lit");
        assertEquals(0, number(dark, MonolithMenu.POWER), "the dark look holds power");
        assertEquals(1, number(DebugScreens.monolithNumbers(Archives.State.IDLE), MonolithMenu.LIT), "the idle look is dark");
    }

    @Test
    void theNeedsShardsLookHoldsFewerShardsThanALogTakes() {
        int held = number(DebugScreens.monolithNumbers(Archives.State.NEEDS_SHARDS), MonolithMenu.SHARDS);
        assertEquals(DebugScreens.SHARDS_SHORT, held);
        assertTrue(held < 1, "a line that says " + held + " of a log's shards (the config's least is 1) is not one that needs shards: the picture read \"12 of 4 shards\" before");
        assertEquals(12, number(DebugScreens.monolithNumbers(Archives.State.IDLE), MonolithMenu.SHARDS), "the other looks keep the plain picture's shards");
    }

    @Test
    void withChangesTheOneSlotAndRefusesASlotThePictureDoesNotSet() {
        int[][] numbers = {{0, 5}, {2, 7}};
        int[][] changed = DebugScreens.with(numbers, 2, 9);
        assertEquals(9, number(changed, 2));
        assertEquals(5, number(changed, 0));
        assertEquals(7, number(numbers, 2), "the plain picture's numbers are left alone");
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> DebugScreens.with(numbers, 1, 3));
    }

    @Test
    void theBlindLauncherIsTheReadyOneWithItsSwitchOn() {
        int[][] blind = DebugScreens.probeNumbers(true);
        assertEquals(1, number(blind, ProbeMenu.BLIND), "blind swaps the three aim boxes for a heading");
        assertEquals(0, number(DebugScreens.probeNumbers(false), ProbeMenu.BLIND));
        for (int[] plain : DebugScreens.PROBE_NUMBERS) {
            if (plain[0] != ProbeMenu.BLIND) {
                assertEquals(plain[1], number(blind, plain[0]), "the blind look changed slot " + plain[0]);
            }
        }
        assertTrue(number(blind, ProbeMenu.COMPASS) >= 0 && number(blind, ProbeMenu.COMPASS) < 360, "the heading it shows is a compass heading");
        assertTrue(Math.abs(number(blind, ProbeMenu.ELEVATION)) <= 90, "the elevation it shows is between straight up and straight down");
    }

    @Test
    void theFabricatorsLooksChangeOnlyWhatTheirStatusLineReads() {
        int[][] plain = DebugScreens.fabricatorNumbers(false, false);
        assertEquals(0, number(plain, FabricatorMenu.WAITING));
        int[][] full = DebugScreens.fabricatorNumbers(false, true);
        assertEquals(1, number(full, FabricatorMenu.WAITING), "waiting is the Output full line");
        assertEquals(number(plain, FabricatorMenu.PROGRESS), number(full, FabricatorMenu.PROGRESS), "a full output holds the job where it was");
        assertEquals(number(plain, FabricatorMenu.POWERED), number(full, FabricatorMenu.POWERED));
        int[][] idle = DebugScreens.fabricatorNumbers(true, false);
        assertEquals(0, number(idle, FabricatorMenu.WAITING), "the Idle line is only for a queue with nothing in it, not one that waits");
        assertEquals(0, number(idle, FabricatorMenu.PROGRESS), "an idle Fabricator has no job part done");
        assertEquals(0, number(idle, FabricatorMenu.TOTAL));
    }

    @Test
    void theBackupCoresDarkLookIsDarkAndItsSunlitLookIsNot() {
        assertEquals(List.of("dark", "sunlit", "full", "poor", "narrow"), DebugScreens.states("backup_core"));
        assertTrue(DebugScreens.BACKUP_CORE_CHARGES < CoreCharging.MAX_CHARGES, "a full core says nothing about the sun");
        assertTrue(CoreCharging.whyNoSun(DebugScreens.BACKUP_CORE_CHARGES, DebugScreens.BACKUP_CORE_DARK_SKY).isPresent(), "the dark look shows the line that says why the bar is still");
        assertTrue(CoreCharging.whyNoSun(DebugScreens.BACKUP_CORE_CHARGES, DebugScreens.BACKUP_CORE_SUNLIT_SKY).isEmpty(), "the sunlit look shows no such line");
    }

    private static String key(net.minecraft.network.chat.Component line) {
        return ((net.minecraft.network.chat.contents.TranslatableContents) line.getContents()).getKey();
    }

    private static java.util.Optional<net.minecraft.network.chat.Component> whyNoCharge(int charges, com.voidreclaimer.client.screen.BackupCoreScreen.Purse purse) {
        List<net.minecraft.resources.ResourceLocation> kinds = List.of(com.voidreclaimer.dust.DustKinds.METALLIC, com.voidreclaimer.dust.DustKinds.SILICATE);
        return CoreCharging.whyNoCharge(charges, kinds, purse.dust(), purse.capacity(), kind -> net.minecraft.network.chat.Component.literal(kind.getPath()));
    }

    @Test
    void theBackupCoresChargeLooksGiveTheReasonTheyAreNamedFor() {
        var poor = DebugScreens.BACKUP_CORE_POOR;
        var narrow = DebugScreens.BACKUP_CORE_NARROW;
        assertEquals("replicator.void_reclaimer.why.dust", key(whyNoCharge(DebugScreens.BACKUP_CORE_CHARGES, poor).orElseThrow()), "poor: short of dust it has room for");
        assertEquals("replicator.void_reclaimer.why.storage", key(whyNoCharge(DebugScreens.BACKUP_CORE_CHARGES, narrow).orElseThrow()), "narrow: no room for the price at all");
        assertEquals("screen.void_reclaimer.core.full", key(whyNoCharge(CoreCharging.MAX_CHARGES, poor).orElseThrow()), "a full core says it is full, whatever the player holds");
        assertTrue(DebugScreens.BACKUP_CORE_CHARGES < CoreCharging.MAX_CHARGES, "the poor and narrow looks are of a core that has a charge to give");
    }

    @Test
    void theProbeHasALookForEveryReasonItWillNotFireAndOnlyTheStatusChanges() {
        List<String> expected = new java.util.ArrayList<>(List.of("blind"));
        expected.addAll(com.voidreclaimer.probe.ProbeLauncherBlockEntity.WHY_NOT);
        assertEquals(expected, DebugScreens.states("probe"), "the status line says one thing for each reason in WHY_NOT: each wants a look, or the line is never seen");
        for (String reason : com.voidreclaimer.probe.ProbeLauncherBlockEntity.WHY_NOT) {
            int[][] numbers = DebugScreens.probeNumbersFor(reason);
            assertEquals(com.voidreclaimer.probe.ProbeLauncherBlockEntity.WHY_NOT.indexOf(reason) + 1, number(numbers, ProbeMenu.STATUS), reason + ": the look is not the reason it is named for");
            assertEquals(DebugScreens.PROBE_NUMBERS.length, numbers.length);
            for (int[] plain : DebugScreens.PROBE_NUMBERS) {
                if (plain[0] != ProbeMenu.STATUS) {
                    assertEquals(plain[1], number(numbers, plain[0]), reason + ": the look changed slot " + plain[0]);
                }
            }
        }
        assertEquals(0, number(DebugScreens.PROBE_NUMBERS, ProbeMenu.STATUS), "the plain picture is ready to fire");
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> DebugScreens.probeNumbersFor("no_such_reason"));
    }

    @Test
    void theFarFabricatorHasALookSetToPayFromTheBody() {
        assertEquals(List.of("body_pay"), DebugScreens.states("fabricator_far"));
    }

    @Test
    void theFabricatorGridHasALookWithNothingLaidOut() {
        assertEquals(List.of("empty"), DebugScreens.states("fabricator_grid"));
    }
}
