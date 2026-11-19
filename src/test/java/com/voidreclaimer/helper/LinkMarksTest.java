package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** What a held Helper Drone item shows (UI 6.2): the marks, the route and the status word over a drone. */
class LinkMarksTest {
    private static final BlockPos A = new BlockPos(1, 2, 3), B = new BlockPos(10, 2, 3), C = new BlockPos(4, 8, -2);

    @Test
    void aFerryMarksItsSourceThenItsDestinationWithOneLegBetween() {
        HelperLinks ferry = HelperLinks.EMPTY.withSource(A).withDestination(B);
        assertEquals(List.of(new LinkMarks.Mark(A, "hud.void_reclaimer.helper.link.source"), new LinkMarks.Mark(B, "hud.void_reclaimer.helper.link.destination")),
                LinkMarks.marks(ferry));
        assertEquals(List.of(new LinkMarks.Leg(A, B)), LinkMarks.legs(ferry));
    }

    @Test
    void aMinersReachIsTheCubeRoundItsMinePoint() {
        LinkMarks.Reach reach = LinkMarks.mineReach(new BlockPos(10, 80, -4), 8);
        assertEquals(new BlockPos(2, 72, -12), reach.min());
        assertEquals(new BlockPos(18, 88, 4), reach.max(), "both corners are searched, so it is 17 blocks wide");
    }

    @Test
    void aMinerRunsFromItsMinePoint() {
        HelperLinks miner = HelperLinks.EMPTY.withMine(C).withDestination(B);
        assertEquals("hud.void_reclaimer.helper.link.mine", LinkMarks.marks(miner).get(0).key());
        assertEquals(List.of(new LinkMarks.Leg(C, B)), LinkMarks.legs(miner));
    }

    @Test
    void aCollectorAndAHalfLinkedDroneHaveNoRoute() {
        HelperLinks collector = HelperLinks.EMPTY.withCollect(C);
        assertEquals(List.of(new LinkMarks.Mark(C, "hud.void_reclaimer.helper.link.collect")), LinkMarks.marks(collector));
        assertTrue(LinkMarks.legs(collector).isEmpty(), "a collector's dust goes to its owner, who moves");
        assertTrue(LinkMarks.legs(HelperLinks.EMPTY.withSource(A)).isEmpty());
        assertTrue(LinkMarks.legs(HelperLinks.EMPTY.withDestination(B)).isEmpty());
        assertTrue(LinkMarks.marks(HelperLinks.EMPTY).isEmpty());
    }

    @Test
    void aDroneHeadsForTheLinkItsPhaseFliesTo() {
        HelperLinks ferry = HelperLinks.EMPTY.withSource(A).withDestination(B);
        assertEquals(Optional.of(A), LinkMarks.heading(ferry, Ferry.Phase.TO_SOURCE, Mining.Phase.IDLE, Collecting.Phase.IDLE));
        assertEquals(Optional.of(B), LinkMarks.heading(ferry, Ferry.Phase.TO_DESTINATION, Mining.Phase.IDLE, Collecting.Phase.IDLE));
        assertEquals(Optional.empty(), LinkMarks.heading(ferry, Ferry.Phase.WAITING, Mining.Phase.TO_ROCK, Collecting.Phase.TO_POINT));
        HelperLinks miner = HelperLinks.EMPTY.withMine(C).withDestination(B);
        assertEquals(Optional.of(C), LinkMarks.heading(miner, Ferry.Phase.TO_DESTINATION, Mining.Phase.TO_ROCK, Collecting.Phase.IDLE),
                "a miner reads its own phase, not the ferry's");
        assertEquals(Optional.empty(), LinkMarks.heading(miner, Ferry.Phase.IDLE, Mining.Phase.DIGGING, Collecting.Phase.IDLE));
        HelperLinks collector = HelperLinks.EMPTY.withCollect(C);
        assertEquals(Optional.of(C), LinkMarks.heading(collector, Ferry.Phase.IDLE, Mining.Phase.IDLE, Collecting.Phase.TO_POINT));
        assertEquals(Optional.empty(), LinkMarks.heading(collector, Ferry.Phase.IDLE, Mining.Phase.IDLE, Collecting.Phase.TO_OWNER));
    }

    @Test
    void theClientKnowsATripToChargeOnlyByTheMark() {
        assertTrue(HelperStatus.GOING_HOME.onTripToCharge());
        assertTrue(HelperStatus.CHARGING.onTripToCharge());
        for (HelperStatus job : java.util.List.of(HelperStatus.IDLE, HelperStatus.WORKING, HelperStatus.WAITING, HelperStatus.BLOCKED)) {
            assertFalse(job.onTripToCharge(), job + " is the job's, not a trip to charge");
        }
    }

    @Test
    void aBlockedWayComesFirstThenTheTripToChargeThenTheJob() {
        assertEquals(HelperStatus.BLOCKED, HelperStatus.of(true, true, true, true, false, false));
        assertEquals(HelperStatus.GOING_HOME, HelperStatus.of(true, false, false, true, false, false));
        assertEquals(HelperStatus.CHARGING, HelperStatus.of(false, true, false, true, true, false));
        assertEquals(HelperStatus.IDLE, HelperStatus.of(false, true, false, false, false, false));
        assertEquals(HelperStatus.WAITING, HelperStatus.of(true, true, false, false, false, false));
        assertEquals(HelperStatus.WORKING, HelperStatus.of(true, false, false, false, false, false));
    }

    @Test
    void aLowBatteryShowsOnlyOnADroneAtWork() {
        assertEquals(HelperStatus.WORKING_LOW, HelperStatus.of(true, false, false, false, false, true));
        assertEquals(HelperStatus.WAITING, HelperStatus.of(true, true, false, false, false, true));
        assertEquals(HelperStatus.IDLE, HelperStatus.of(false, false, false, false, false, true));
        assertEquals(HelperStatus.BLOCKED, HelperStatus.of(true, false, true, false, false, true));
        assertEquals(HelperStatus.GOING_HOME, HelperStatus.of(true, false, false, true, false, true));
        assertEquals(HelperStatus.CHARGING, HelperStatus.of(true, false, false, true, true, true));
        assertFalse(HelperStatus.WORKING_LOW.onTripToCharge());
        // The synced bytes keep their meaning: the new word sits after the six older ones.
        assertEquals(6, HelperStatus.WORKING_LOW.ordinal());
    }

    @Test
    void anUnknownSyncedStatusReadsAsIdle() {
        assertEquals(HelperStatus.IDLE, HelperStatus.byId(-1));
        assertEquals(HelperStatus.IDLE, HelperStatus.byId(HelperStatus.values().length));
        for (HelperStatus status : HelperStatus.values()) {
            assertEquals(status, HelperStatus.byId(status.ordinal()));
            assertTrue(status.key().startsWith("hud.void_reclaimer.helper.mark."));
        }
    }

    @Test
    void aRepairDroneMarksItsPadAndHeadsThereOnlyOnItsWay() {
        HelperLinks repair = HelperLinks.EMPTY.withRepair(C);
        assertEquals(List.of(new LinkMarks.Mark(C, "hud.void_reclaimer.helper.link.repair")), LinkMarks.marks(repair));
        assertTrue(LinkMarks.legs(repair).isEmpty(), "a repair drone has no route between links");
        assertEquals(Optional.of(C), LinkMarks.heading(repair, Ferry.Phase.IDLE, Mining.Phase.IDLE, Collecting.Phase.IDLE, Repairing.Phase.TO_PAD));
        assertEquals(Optional.empty(), LinkMarks.heading(repair, Ferry.Phase.TO_SOURCE, Mining.Phase.IDLE, Collecting.Phase.IDLE, Repairing.Phase.AT_PAD),
                "a repair drone read the ferry's phase");
    }

    @Test
    void aClickOnADroneReadsThePhaseOfItsOwnJobAndEveryLineIsWritten() throws Exception {
        HelperLinks repair = HelperLinks.EMPTY.withRepair(C);
        assertEquals("repair_at_pad", LinkMarks.phaseWord(repair, Ferry.Phase.IDLE, Mining.Phase.IDLE, Collecting.Phase.IDLE, Repairing.Phase.AT_PAD),
                "a repair drone said the ferry's phase");
        assertEquals("to_source", LinkMarks.phaseWord(HelperLinks.EMPTY.withSource(A).withDestination(B), Ferry.Phase.TO_SOURCE, Mining.Phase.DIGGING,
                Collecting.Phase.GATHERING, Repairing.Phase.WORKING));
        assertEquals("digging", LinkMarks.phaseWord(HelperLinks.EMPTY.withMine(A).withDestination(B), Ferry.Phase.IDLE, Mining.Phase.DIGGING,
                Collecting.Phase.IDLE, Repairing.Phase.IDLE));
        assertEquals("gathering", LinkMarks.phaseWord(HelperLinks.EMPTY.withCollect(A), Ferry.Phase.IDLE, Mining.Phase.IDLE, Collecting.Phase.GATHERING,
                Repairing.Phase.IDLE));
        com.google.gson.JsonObject lang;
        try (java.io.Reader in = new java.io.InputStreamReader(LinkMarksTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                java.nio.charset.StandardCharsets.UTF_8)) {
            lang = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> missing = new java.util.ArrayList<>();
        for (Repairing.Phase phase : Repairing.Phase.values()) {
            String key = "message.void_reclaimer.helper.status." + LinkMarks.phaseWord(repair, Ferry.Phase.IDLE, Mining.Phase.IDLE, Collecting.Phase.IDLE, phase);
            if (!lang.has(key)) {
                missing.add(key);
            }
        }
        assertEquals(List.of(), missing, "a click on a repair drone in these phases would read a raw key");
    }

    @Test
    void theRepairJobGoesToItsWorkOrItsPadAndHoldsWithNoPad() {
        assertEquals(Repairing.Phase.IDLE, Repairing.after(false, true, true, true, true));
        assertEquals(Repairing.Phase.NO_PAD, Repairing.after(true, false, true, true, true), "a drone worked or waited with its pad gone");
        assertEquals(Repairing.Phase.TO_WORK, Repairing.after(true, true, true, false, true), "a drone with work waited at its pad");
        assertEquals(Repairing.Phase.WORKING, Repairing.after(true, true, true, true, false));
        assertEquals(Repairing.Phase.TO_PAD, Repairing.after(true, true, false, false, false));
        assertEquals(Repairing.Phase.AT_PAD, Repairing.after(true, true, false, false, true));
        assertTrue(Repairing.moving(Repairing.Phase.TO_PAD) && Repairing.moving(Repairing.Phase.TO_WORK));
        assertFalse(Repairing.moving(Repairing.Phase.AT_PAD) || Repairing.moving(Repairing.Phase.NO_PAD) || Repairing.moving(Repairing.Phase.WORKING));
        assertTrue(Repairing.waiting(Repairing.Phase.AT_PAD) && Repairing.waiting(Repairing.Phase.NO_PAD));
        assertFalse(Repairing.waiting(Repairing.Phase.TO_WORK) || Repairing.waiting(Repairing.Phase.WORKING), "a drone at work reads as waiting");
    }

    @Test
    void aWatchDroneMarksItsPadHeadsThereOnlyOnItsWayAndSaysItsOwnPhase() throws Exception {
        HelperLinks watch = HelperLinks.EMPTY.withWatch(C);
        assertEquals(List.of(new LinkMarks.Mark(C, "hud.void_reclaimer.helper.link.watch")), LinkMarks.marks(watch));
        assertTrue(LinkMarks.legs(watch).isEmpty(), "a watch drone has no route between links");
        assertEquals(Optional.of(C), LinkMarks.heading(watch, Ferry.Phase.IDLE, Mining.Phase.IDLE, Collecting.Phase.IDLE, Repairing.Phase.IDLE,
                Watching.Phase.TO_PAD));
        assertEquals(Optional.empty(), LinkMarks.heading(watch, Ferry.Phase.TO_SOURCE, Mining.Phase.IDLE, Collecting.Phase.IDLE, Repairing.Phase.TO_PAD,
                Watching.Phase.WATCHING), "a watch drone read another job's phase");
        assertEquals("watch_watching", LinkMarks.phaseWord(watch, Ferry.Phase.TO_SOURCE, Mining.Phase.IDLE, Collecting.Phase.IDLE, Repairing.Phase.AT_PAD,
                Watching.Phase.WATCHING), "a watch drone said another job's phase");
        com.google.gson.JsonObject lang;
        try (java.io.Reader in = new java.io.InputStreamReader(LinkMarksTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                java.nio.charset.StandardCharsets.UTF_8)) {
            lang = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> missing = new java.util.ArrayList<>();
        for (Watching.Phase phase : Watching.Phase.values()) {
            String key = "message.void_reclaimer.helper.status." + LinkMarks.phaseWord(watch, Ferry.Phase.IDLE, Mining.Phase.IDLE, Collecting.Phase.IDLE,
                    Repairing.Phase.IDLE, phase);
            if (!lang.has(key)) {
                missing.add(key);
            }
        }
        if (!lang.has("hud.void_reclaimer.helper.link.watch")) {
            missing.add("hud.void_reclaimer.helper.link.watch");
        }
        assertEquals(List.of(), missing, "a watch drone would read a raw key");
    }
}
