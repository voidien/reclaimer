package com.voidreclaimer.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.station.AnchorRules;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ReadoutsTest {
    private static void fits(List<String> lines) {
        assertTrue(lines.size() <= HoloDisplay.MAX_LINES, "too many lines: " + lines);
        for (String line : lines) {
            assertTrue(line.length() <= HoloDisplay.MAX_CHARS, "too long: " + line);
        }
    }

    @Test
    void anUnknownKindShowsNothing() {
        assertEquals(List.of(), Readouts.lines(null, null, null));
    }

    @Test
    void numbersDoNotFollowTheLocale() {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            assertEquals("1234.5", Readouts.number(1234.5));
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    void percentRoundsAndHoldsItsRange() {
        assertEquals("0%", Readouts.percent(-1));
        assertEquals("50%", Readouts.percent(0.504));
        assertEquals("100%", Readouts.percent(3));
    }

    @Test
    void theClockShowsDayAndTime() {
        assertEquals(List.of("MISSION CLOCK", "Day 0  00:00"), Readouts.clock(new Readouts.Clock(0)));
        assertEquals(List.of("MISSION CLOCK", "Day 2  06:30"), Readouts.clock(new Readouts.Clock(2 * 24_000 + 6_500)));
        fits(Readouts.clock(new Readouts.Clock(Long.MAX_VALUE)));
    }

    @Test
    void nextWalksTheKindsInIdOrderAndWrapsRound() {
        ResourceLocation a = ResourceLocation.parse("void_reclaimer:a");
        ResourceLocation b = ResourceLocation.parse("void_reclaimer:b");
        ResourceLocation c = ResourceLocation.parse("void_reclaimer:c");
        List<ResourceLocation> ids = List.of(c, a, b);
        assertEquals(b, Readouts.next(ids, a));
        assertEquals(c, Readouts.next(ids, b));
        assertEquals(a, Readouts.next(ids, c), "wraps round");
        assertEquals(a, Readouts.next(ids, ResourceLocation.parse("void_reclaimer:gone")), "an unknown id starts from the first");
    }

    @Test
    void theHelmSaysWhenItIsNotAboard() {
        assertEquals(List.of("HELM", "Not aboard a ship"), Readouts.helm(new Readouts.Helm(false, 0, 0, 0, 0, 0, 0, 0, 0, 0)));
    }

    @Test
    void theHelmShowsSpeedAttitudeAndSupplies() {
        assertEquals(List.of("HELM", "Speed 12.3 b/s", "Heading 90  Pitch -5  Roll 2", "Thrusters 6", "Fuel 500 / 1000 mB", "Energy 40 / 80 FE"),
                Readouts.helm(new Readouts.Helm(true, 6, 12.34, 90.2, -4.6, 2.4, 500, 1000, 40, 80)));
    }

    @Test
    void aSpireShowsItsPulseOnlyWhileItRuns() {
        assertEquals("Idle", Readouts.spire(new Readouts.Spire(false, 0.5, 2, 128)).get(1));
        assertEquals("Pulse 50%", Readouts.spire(new Readouts.Spire(true, 0.5, 2, 128)).get(1));
    }

    @Test
    void theLaunchComplexSaysWhyItIsNotWindingUp() {
        assertEquals(List.of("LAUNCH COMPLEX", "Not assembled"), Readouts.launch(new Readouts.Launch(false, 0.5, 3, 64, true)));
        assertEquals("No payload", Readouts.launch(new Readouts.Launch(true, 0.5, 3, 64, false)).get(1));
        assertEquals("Wind-up 50%", Readouts.launch(new Readouts.Launch(true, 0.5, 3, -64, true)).get(1));
        assertEquals("Speed 64.0 RPM", Readouts.launch(new Readouts.Launch(true, 0.5, 3, -64, true)).get(2));
    }

    @Test
    void aDeviceShowsOnlyWhatItHas() {
        assertEquals(List.of("Cell", "Energy 5 / 10 FE"), Readouts.device(new Readouts.Device("Cell", 5, 10, "", 0, -1)));
        assertEquals(List.of("Tank", "Water 5 / 10 mB"), Readouts.device(new Readouts.Device("Tank", 0, -1, "Water", 5, 10)));
        assertEquals(3, Readouts.device(new Readouts.Device("Both", 5, 10, "Water", 5, 10)).size());
    }

    /** A wall display says what a Cloud Siphon makes, or why it makes nothing, as its goggles do (t1121a-siphon-status-elsewhere). */
    @Test
    void aSiphonReadoutSaysWhatItMakesOrWhyItStands() {
        assertEquals(List.of("CLOUD SIPHON", "Making Silicon Grit", "Density 80%", "Power 100%", "Speed 64.0 RPM", "Holding 3 items"),
                Readouts.siphon(new Readouts.Siphon(0.8, 1, 64, 3, "making", "Silicon Grit")));
        assertEquals("Making", Readouts.siphon(new Readouts.Siphon(0.8, 1, 64, 0, "making", "")).get(1), "no name, no stray space");
        assertEquals("Idle: no cloud", Readouts.siphon(new Readouts.Siphon(0, 1, 64, 0, "no_cloud", "")).get(1));
        assertEquals("Idle: dust too thin", Readouts.siphon(new Readouts.Siphon(0.2, 1, 64, 0, "thin", "Silicon Grit")).get(1));
        assertEquals("Idle: no power", Readouts.siphon(new Readouts.Siphon(0.8, 0, 0, 0, "no_power", "Silicon Grit")).get(1));
        assertEquals("Waiting: output full", Readouts.siphon(new Readouts.Siphon(0.8, 1, 64, 36, "full", "Silicon Grit")).get(1));
        assertEquals("Idle", Readouts.siphon(new Readouts.Siphon(0.8, 1, 64, 0, "a word from a later version", "")).get(1),
                "a word it does not know is still a line, not a crash");
    }

    @Test
    void theCloudReadoutSaysClearSpaceOutsideACloud() {
        assertEquals(List.of("DUST CLOUD", "Clear space"), Readouts.cloud(new Readouts.Cloud("", 0)));
        assertEquals(List.of("DUST CLOUD", "Kind ice", "Density 40%"), Readouts.cloud(new Readouts.Cloud("ice", 0.4)));
    }

    /** The biggest numbers a readout can meet must still fit a projector. */
    @Test
    void everyReadoutFitsTheCaps() {
        double big = 1e7;
        int most = Integer.MAX_VALUE;
        String name = "a name of twenty four ch";
        fits(Readouts.helm(new Readouts.Helm(true, most, big, 359, -90, -180, big, big, most, most)));
        fits(Readouts.thruster(new Readouts.Thruster(1, big, "Energy " + most + " / " + most + " FE")));
        fits(Readouts.siphon(new Readouts.Siphon(1, 1, big, most, "making", "Silicon Grit Of Twenty Four Ch")));
        for (String state : List.of("no_cloud", "thin", "no_power", "full", "a word from a later version")) {
            fits(Readouts.siphon(new Readouts.Siphon(1, 1, big, most, state, "")));
        }
        fits(Readouts.electrolyzer(new Readouts.Electrolyzer(1, big, most, most, most, most)));
        fits(Readouts.spinner(new Readouts.Spinner(1, big, 64, 64)));
        fits(Readouts.launch(new Readouts.Launch(true, 1, most, big, true)));
        fits(Readouts.dyson(new Readouts.Dyson(1L << 50, 1L << 50, 1L << 50, 4, 1)));
        fits(Readouts.spire(new Readouts.Spire(true, 1, most, most)));
        fits(Readouts.core(new Readouts.Core(name, 3, 3, 1)));
        fits(Readouts.body(new Readouts.Body(name, 1e6, 1e6, 1e6, 1e6, true)));
        fits(Readouts.cloud(new Readouts.Cloud(name, 1)));
        fits(Readouts.device(new Readouts.Device(name, most, most, "Hydrogen Gas", most, most)));
    }

    @Test
    void theWearReadoutCountsByStageAndNamesTheBlocksMostMissing() {
        assertEquals(List.of("CONDITION", "Not aboard a vessel"), Readouts.wear(new Readouts.Wear(false, 0, 0, 0, 0, List.of())));
        assertEquals(List.of("CONDITION", "No blocks that wear"), Readouts.wear(new Readouts.Wear(true, 0, 0, 0, 0, List.of())));
        // 6 whole, 2 worn, 1 damaged, 1 failing: 18 + 4 + 1 of 30 stages left.
        List<String> lines = Readouts.wear(new Readouts.Wear(true, 6, 2, 1, 1, List.of(new Readouts.Missing("truss", 1),
                new Readouts.Missing("hull_plating", 4), new Readouts.Missing("deck_grating", 1), new Readouts.Missing("viewport", 2))));
        assertEquals(List.of("CONDITION", "Condition 77%", "Whole 6  Worn 2", "Damaged 1  Failing 1", "Missing 8 blocks",
                "  Hull plating x4", "  Viewport x2", "  Deck grating x1"), lines);
        assertEquals("Missing 1 block", Readouts.wear(new Readouts.Wear(true, 1, 0, 0, 0, List.of(new Readouts.Missing("truss", 1)))).get(4));
        for (String line : lines) {
            assertTrue(line.length() <= 48, line);
        }
        assertTrue(Readouts.named("a_very_long_block_name_from_some_addon_that_goes_on").length() <= 36);
    }

    @Test
    void theGravityGeneratorSaysWhyItIsDarkAsItsGogglesDo() {
        Readouts.Gravity on = new Readouts.Gravity("on", "plane", 16, -1, 16, 32, 1.0, 1200, 20_000, 31);
        assertEquals(List.of("GRAVITY GENERATOR", "On", "Plane field, radius 16", "Strength 100%", "Energy 1200 / 20000 FE", "Uses 31 FE/t"),
                Readouts.gravity(on));
        assertEquals("Switched off", Readouts.gravity(new Readouts.Gravity("switched_off_by_switch", "plane", 16, -1, 0, 0, 1, 0, 1, 31)).get(1));
        // Off by both a signal and the switch, the generator says "switched_off" and the readout names redstone.
        assertEquals("Switched off by redstone", Readouts.gravity(new Readouts.Gravity("switched_off", "plane", 16, -1, 0, 0, 1, 0, 1, 31)).get(1));
        List<String> dark = Readouts.gravity(new Readouts.Gravity("dark", "point", 8, -1, 0, 0, 1, 0, 1, 11));
        assertEquals("Dark: needs FE", dark.get(1));
        assertEquals("Point field, radius 8", dark.get(2));
        assertEquals("Needs 11 FE/t", dark.get(5), "a dark generator uses nothing, so it says what it needs");
    }

    @Test
    void theGravityGeneratorShowsABoxAndAPush() {
        List<String> lines = Readouts.gravity(new Readouts.Gravity("on", "plane", 64, 64, 64, 64, -1.0, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertEquals("Plane field, 64 x 64 x 64 box", lines.get(2));
        assertEquals("Strength -100%, pushing", lines.get(3));
        fits(lines);
    }

    @Test
    void theArtificialMassSaysItsStateMassAndPullAsItsGogglesDo() {
        assertEquals(List.of("ARTIFICIAL MASS", "On", "Mass 50%", "Gravity here 30%, pulling down", "Energy 900 / 10000 FE", "Uses 12 FE/t"),
                Readouts.mass(new Readouts.Mass("on", 0.5, 30, "down", 900, 10_000, 12)));
        List<String> off = Readouts.mass(new Readouts.Mass("switched_off", 1.0, 0, "", 0, 10_000, 20));
        assertEquals("Switched off by redstone", off.get(1));
        assertEquals("Gravity here 0%", off.get(3), "no pull, no way it pulls");
        assertEquals("Needs 20 FE/t", off.get(5), "a mass that does not run says what it needs");
        assertEquals("Dark: needs FE", Readouts.mass(new Readouts.Mass("dark", 0, 0, "", 0, 1, 1)).get(1));
        fits(Readouts.mass(new Readouts.Mass("on", 1.0, Integer.MAX_VALUE, "north", Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE)));
    }

    @Test
    void theStationAnchorSaysItsHoldAndItsBlocksAsItsGogglesDo() {
        List<String> holding = Readouts.anchor(new Readouts.Anchor("Kestrel", AnchorRules.HOLDING, true, 80, 120, 4096, 8000, 10_000, 4, 0, false));
        assertEquals(List.of("STATION ANCHOR", "Station: Kestrel", "Holding, reserve 80%", "Hold switch on", "Assembled: 120 of 4096 blocks",
                "Energy 8000 / 10000 FE", "Uses 4 FE/t"), holding);
        List<String> off = Readouts.anchor(new Readouts.Anchor("Kestrel", AnchorRules.SWITCHED_OFF, false, 80, 120, 4096, 8000, 10_000, 4, 0, false));
        assertEquals("Hold off, reserve 80%", off.get(2));
        assertEquals("Hold switch off", off.get(3));
        assertEquals("Needs 4 FE/t", off.get(6), "an Anchor that does not hold says what holding needs");
        List<String> world = Readouts.anchor(new Readouts.Anchor("Kestrel", AnchorRules.NOT_A_STATION, true, 5, 0, 4096, 500, 10_000, 4, 0, false));
        assertEquals("Reserve 5%", world.get(2));
        assertEquals("Not assembled: up to 4096 blocks", world.get(4));
        List<String> helm = Readouts.anchor(new Readouts.Anchor("Kestrel", AnchorRules.NOT_ITS_STATION, true, 5, 77, 4096, 500, 10_000, 4, 0, false));
        assertEquals("Can't hold: not its station, reserve 5%", helm.get(2));
        assertEquals("Not its station: 77 blocks", helm.get(4));
        assertEquals("Drifting: reserve empty", Readouts.anchor(new Readouts.Anchor("K", AnchorRules.EMPTY, true, 0, 9, 9, 0, 1, 1, 0, false)).get(2));
        assertEquals("Holding against a pull: 37 FE/t more",
                Readouts.anchor(new Readouts.Anchor("K", AnchorRules.HOLDING, true, 50, 9, 9, 5, 10, 1, 37, false)).get(7));
        assertEquals("Losing to a black hole's pull: drifting in",
                Readouts.anchor(new Readouts.Anchor("K", AnchorRules.HOLDING, true, 50, 9, 9, 5, 10, 1, 37, true)).get(7));
    }

    @Test
    void theStationAnchorFitsWithALongNameAndTheLargestNumbers() {
        int big = Integer.MAX_VALUE;
        List<String> lines = Readouts.anchor(new Readouts.Anchor("x".repeat(80), AnchorRules.NOT_ITS_STATION, true, 100, big, big, big, big, big, big, false));
        assertEquals("Station: " + "x".repeat(38) + "~", lines.get(1));
        fits(lines);
        fits(Readouts.anchor(new Readouts.Anchor("x".repeat(80), AnchorRules.HOLDING, true, 100, big, big, big, big, big, big, true)));
    }

    @Test
    void theStationCoreSaysItsStationItsChestAndItsReplicatorAsItsGogglesDo() {
        assertEquals(List.of("STATION CORE", "Station: Kestrel", "Assembled: 120 of 50000 blocks", "Chest: 30 slots open, 4 filled",
                "Replicator 2x within 8 blocks"), Readouts.stationCore(new Readouts.StationCore("Kestrel", true, true, 120, 50_000, 4, 30, 2, 8)));
        List<String> world = Readouts.stationCore(new Readouts.StationCore("Kestrel", false, false, 0, 50_000, 0, 27, 1, 8));
        assertEquals("Not assembled: up to 50000 blocks", world.get(2));
        assertEquals(4, world.size(), "no Replicator line when it gives no boost");
        assertEquals("Not its station: 77 blocks", Readouts.stationCore(new Readouts.StationCore("K", true, false, 77, 9, 0, 1, 1, 8)).get(2));
        assertEquals("Replicator 2.5x within 8.3 blocks", Readouts.stationCore(new Readouts.StationCore("K", true, true, 1, 9, 0, 1, 2.5, 8.25)).get(4));
    }

    @Test
    void theStationCoreFitsWithALongNameAndTheLargestNumbers() {
        int big = Integer.MAX_VALUE;
        List<String> lines = Readouts.stationCore(new Readouts.StationCore("x".repeat(80), true, true, big, big, big, big, 10.55, 64));
        assertEquals("Station: " + "x".repeat(38) + "~", lines.get(1));
        fits(lines);
        fits(Readouts.stationCore(new Readouts.StationCore("x".repeat(80), true, false, big, big, big, big, 10, 64)));
        fits(Readouts.stationCore(new Readouts.StationCore("x".repeat(80), false, false, big, big, big, big, 10, 64)));
    }

    @Test
    void theFabricatorSaysItsJobItsQueueAndItsOutputAsItsGogglesDo() {
        assertEquals(List.of("FABRICATOR", "Idle", "Queue: 0 of 8", "Energy 0 / 20000 FE"),
                Readouts.fabricator(new Readouts.Fabricator("", 0, false, false, 4, 0, 8, 0, 0, 0, 20_000)));
        assertEquals(List.of("FABRICATOR", "Making Stick, 42%", "On Forge Energy: 4x as fast", "Queue: 3 of 8", "1 item to take",
                "Standing orders: 2", "Energy 500 / 20000 FE"),
                Readouts.fabricator(new Readouts.Fabricator("Stick", 0.42, false, true, 4, 3, 8, 1, 2, 500, 20_000)));
        List<String> waiting = Readouts.fabricator(new Readouts.Fabricator("Stick", 1, true, false, 4, 1, 8, 64, 0, 0, 20_000));
        assertEquals(List.of("FABRICATOR", "Stick is done: no room to put it", "Queue: 1 of 8", "64 items to take", "Energy 0 / 20000 FE"), waiting);
        assertEquals(List.of("FABRICATOR", "Making Stick, 42%", "Queue: 1 of 8", "Energy 0 / 1 FE"),
                Readouts.fabricator(new Readouts.Fabricator("Stick", 0.42, false, false, 4, 1, 8, 0, 0, 0, 1)),
                "no Forge Energy line while it works on dust alone");
    }

    @Test
    void theFabricatorFitsWithALongNameAndTheLargestNumbers() {
        int big = Integer.MAX_VALUE;
        String name = "x".repeat(80);
        List<String> making = Readouts.fabricator(new Readouts.Fabricator(name, 0.999, false, true, 10.55, big, big, big, big, big, big));
        assertEquals("Making " + "x".repeat(34) + "~, 100%", making.get(1));
        fits(making);
        List<String> waiting = Readouts.fabricator(new Readouts.Fabricator(name, 1, true, true, 10.55, big, big, big, big, big, big));
        assertEquals("x".repeat(20) + "~ is done: no room to put it", waiting.get(1));
        fits(waiting);
    }

    @Test
    void theProbeLauncherSaysWhatItLacksItsLoadPowerReachAndAimAsItsGogglesDo() {
        assertEquals(List.of("PROBE LAUNCHER", "Needs a payload", "0 casings", "Energy 0 / 50000 FE", "Range: 500 blocks, with 0 coils"),
                Readouts.probeLauncher(new Readouts.ProbeLauncher("no_payload", "", 0, 0, 50_000, 500, 0, false, "")));
        assertEquals(List.of("PROBE LAUNCHER", "Ready to fire", "Payload: Relay", "1 casing", "Energy 900 / 50000 FE",
                "Range: 1500 blocks, with 1 coil", "Aimed at 10 -64 300"),
                Readouts.probeLauncher(new Readouts.ProbeLauncher("", "Relay", 1, 900, 50_000, 1500, 1, false, "10 -64 300")));
        assertEquals("Fires blind, the way it faces",
                Readouts.probeLauncher(new Readouts.ProbeLauncher("no_energy", "Relay", 5, 0, 1, 9, 12, true, "1 2 3")).get(6),
                "blind wins over a target, as on its goggles");
        assertEquals("Not enough power", Readouts.probeLauncher(new Readouts.ProbeLauncher("no_energy", "Relay", 5, 0, 1, 9, 12, true, "")).get(1));
        assertEquals("Can't fire: Refused", Readouts.probeLauncher(new Readouts.ProbeLauncher("refused", "", 0, 0, 1, 9, 2, false, "")).get(1));
    }

    @Test
    void theProbeLauncherFitsWithALongNameAndTheLargestNumbers() {
        int big = Integer.MAX_VALUE;
        String far = "-30000000 -2147483648 -30000000";
        List<String> lines = Readouts.probeLauncher(new Readouts.ProbeLauncher("", "x".repeat(80), big, big, big, (long) big, big, false, far));
        assertEquals("Payload: " + "x".repeat(38) + "~", lines.get(2));
        fits(lines);
        for (String word : List.of("no_payload", "no_casing", "no_target", "out_of_range", "no_rotation", "no_energy", "x".repeat(80))) {
            fits(Readouts.probeLauncher(new Readouts.ProbeLauncher(word, "x".repeat(80), big, big, big, (long) big, big, true, far)));
        }
    }

    private static Readouts.Monolith raised(boolean lit, int trust, int villagers, String archive) {
        return new Readouts.Monolith(true, 0, 450, lit, 2_000, 50_000, 40, trust, 2, 5, villagers, archive, 37, 3, 8, 4, 12);
    }

    @Test
    void theDataMonolithSaysWhatIsLeftToFillOrItsPowerTrustHousesAndArchiveAsItsScreenDoes() {
        assertEquals(List.of("DATA MONOLITH", "449 of 450 blocks left to fill", "with the Nanite Swarm"),
                Readouts.monolith(new Readouts.Monolith(false, 449, 450, false, 0, 50_000, 40, 0, 0, 0, 0, "idle", 0, 0, 8, 0, 12)));
        assertEquals(List.of("DATA MONOLITH", "Online, using 40 FE/t", "Energy 2000 / 50000 FE", "Trust: 60 of 100, warming", "Houses: 2 of 5",
                "1 villager", "Archive: 4 of 12 logs"), Readouts.monolith(raised(true, 60, 1, "idle")));
        List<String> dark = Readouts.monolith(raised(false, 0, 3, "dark"));
        assertEquals(List.of("Dark: no power, needs 40 FE/t", "Trust: 0 of 100, wary", "3 villagers", "Archive: needs power"),
                List.of(dark.get(1), dark.get(3), dark.get(5), dark.get(6)));
        assertEquals("Trust: 100 of 100, grateful", Readouts.monolith(raised(true, 100, 0, "idle")).get(3));
        assertEquals("Trust: 25 of 100, watchful", Readouts.monolith(raised(true, 25, 0, "idle")).get(3));
        assertEquals("Archive: decoding 37%", Readouts.monolith(raised(true, 0, 0, "decoding")).get(6));
        assertEquals("Archive: 3 of 8 shards", Readouts.monolith(raised(true, 0, 0, "needs_shards")).get(6));
        assertEquals("Archive: nothing new in this", Readouts.monolith(raised(true, 0, 0, "nothing_new")).get(6));
        assertEquals("Archive: Lost", Readouts.monolith(raised(true, 0, 0, "lost")).get(6));
    }

    @Test
    void theDataMonolithFitsWithTheLargestNumbers() {
        int big = Integer.MAX_VALUE;
        fits(Readouts.monolith(new Readouts.Monolith(false, big, big, false, big, big, big, big, big, big, big, "idle", big, big, big, big, big)));
        for (boolean lit : List.of(true, false)) {
            for (String archive : List.of("idle", "decoding", "dark", "needs_shards", "nothing_new", "x".repeat(80))) {
                fits(Readouts.monolith(new Readouts.Monolith(true, big, big, lit, big, big, big, com.voidreclaimer.monolith.Trust.MOST, big, big, big, archive, big, big, big, big, big)));
            }
        }
    }
}
