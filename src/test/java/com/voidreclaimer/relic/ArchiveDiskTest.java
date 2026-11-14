package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The files of a data core or log shard as a CC disk (CC track, item 5): a README, then one file per decoded log, in story order. */
class ArchiveDiskTest {
    private static final List<ArchiveDisk.LogFile> TWO = List.of(
            new ArchiveDisk.LogFile(1, "The Count", "Fourteen thousand and six."),
            new ArchiveDisk.LogFile(2, "The Furnaces", "They never went out."));

    @Test
    void aReadmeComesFirstThenTheLogsInOrder() {
        Map<String, String> files = ArchiveDisk.files("Data Core", TWO, 5);
        assertEquals(List.of("README.txt", "log-01.txt", "log-02.txt"), List.copyOf(files.keySet()));
    }

    @Test
    void aLogFileHoldsItsTitleThenItsText() {
        assertEquals("The Count\n\nFourteen thousand and six.\n", ArchiveDisk.files("Data Core", TWO, 5).get("log-01.txt"));
    }

    @Test
    void theReadmeSaysWhatIsHereAndWhatIsNot() {
        String readme = ArchiveDisk.files("Data Core", TWO, 5).get(ArchiveDisk.README);
        assertTrue(readme.startsWith("Data Core\n"), readme);
        assertTrue(readme.contains("Logs decoded: 2 of 5."), readme);
    }

    @Test
    void nothingDecodedYetLeavesTheReadmeAlone() {
        Map<String, String> files = ArchiveDisk.files("Log Shard", List.of(), 3);
        assertEquals(List.of("README.txt"), List.copyOf(files.keySet()));
        assertTrue(files.get(ArchiveDisk.README).contains("Logs decoded: 0 of 3."), files.get(ArchiveDisk.README));
    }

    @Test
    void aCarrierWithoutLogsSaysSo() {
        Map<String, String> files = ArchiveDisk.files("Data Core", List.of(), 0);
        assertEquals(List.of("README.txt"), List.copyOf(files.keySet()));
        assertTrue(files.get(ArchiveDisk.README).contains("no logs"), files.get(ArchiveDisk.README));
        assertFalse(files.get(ArchiveDisk.README).contains("of 0"), "no '0 of 0' line");
    }

    @Test
    void aNumberPastNinetyNineStillSorts() {
        assertEquals("log-07.txt", ArchiveDisk.logName(7));
        assertEquals("log-123.txt", ArchiveDisk.logName(123));
    }

    private static final List<ArchiveDisk.ScriptFile> ONE = List.of(new ArchiveDisk.ScriptFile("shelter.lua", "print('in')\n"));

    @Test
    void anOldProgramComesAfterTheLogs() {
        Map<String, String> files = ArchiveDisk.files("Data Core", TWO, 5, ONE, 3);
        assertEquals(List.of("README.txt", "log-01.txt", "log-02.txt", "shelter.lua"), List.copyOf(files.keySet()));
        assertEquals("print('in')\n", files.get("shelter.lua"));
    }

    @Test
    void theReadmeCountsThePrograms() {
        String readme = ArchiveDisk.files("Data Core", TWO, 5, ONE, 3).get(ArchiveDisk.README);
        assertTrue(readme.contains("Logs decoded: 2 of 5."), readme);
        assertTrue(readme.contains("Programs saved: 1 of 3."), readme);
    }

    @Test
    void aKindWithNoProgramsSaysNothingOfThem() {
        assertFalse(ArchiveDisk.files("Data Core", TWO, 5).get(ArchiveDisk.README).contains("Programs"));
        assertFalse(ArchiveDisk.files("Data Core", TWO, 5, List.of(), 0).get(ArchiveDisk.README).contains("Programs"));
    }

    @Test
    void aKindWithOnlyProgramsStillSaysSo() {
        String readme = ArchiveDisk.files("Data Core", List.of(), 0, List.of(), 2).get(ArchiveDisk.README);
        assertTrue(readme.contains("no logs"), readme);
        assertTrue(readme.contains("Programs saved: 0 of 2."), readme);
    }

    @Test
    void aProgramThatSharesAFileNameWithALogKeepsTheLog() {
        Map<String, String> files = ArchiveDisk.files("Data Core", TWO, 5, List.of(new ArchiveDisk.ScriptFile("log-01.txt", "x")), 1);
        assertEquals("The Count\n\nFourteen thousand and six.\n", files.get("log-01.txt"));
    }
}
