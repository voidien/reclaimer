package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class SyncCountTest {
    /** A shell's body synced twice to three players tracking it, an energy synced five times to its own player, a hint synced with none sent. */
    private static SyncCount.Tally<String> tally() {
        SyncCount.Tally<String> tally = new SyncCount.Tally<>();
        for (int sync = 0; sync < 2; sync++) {
            tally.synced("void_reclaimer:body");
            for (int player = 0; player < 3; player++) {
                tally.sent("void_reclaimer:body", 700);
            }
        }
        for (int sync = 0; sync < 5; sync++) {
            tally.synced("void_reclaimer:energy");
            tally.sent("void_reclaimer:energy", 10);
        }
        tally.synced("void_reclaimer:hints");
        return tally;
    }

    @Test
    void eachAttachmentCountsItsSyncsItsSendsToPlayersAndTheBytesTheyCarried() {
        List<SyncCount.Row> rows = tally().rows(Function.identity());
        assertEquals(List.of(
                new SyncCount.Row("void_reclaimer:body", 2, 6, 4_200),
                new SyncCount.Row("void_reclaimer:energy", 5, 5, 50),
                new SyncCount.Row("void_reclaimer:hints", 1, 0, 0)), rows);
    }

    @Test
    void theMostBytesComeFirstThenTheMostSendsThenTheName() {
        SyncCount.Tally<String> tally = new SyncCount.Tally<>();
        tally.sent("c", 100);
        tally.sent("b", 50);
        tally.sent("b", 50);
        tally.sent("a", 100);
        tally.sent("d", 101);
        tally.sent("e", 1);
        // d has the most bytes; a, b and c 100 each, b in two sends; a before c by name.
        assertEquals(List.of("d", "b", "a", "c", "e"), tally.rows(Function.identity()).stream().map(SyncCount.Row::name).toList());
    }

    @Test
    void theReportGivesEachAttachmentsRatesASecondAndItsSums() {
        List<String> lines = SyncCount.lines(100, 5_000_000_000L, tally().rows(Function.identity()), 0, 0);
        assertEquals(List.of(
                "Attachment syncs over 100 ticks, 5 s: 11 sends to players carrying 4.3 kB, from 8 syncs of 3 attachments; the most bytes first:",
                "  void_reclaimer:body: 1.2 sends a second, 840 B a second; 6 sends from 2 syncs, 4.2 kB, 700 B a send",
                "  void_reclaimer:energy: 1 sends a second, 10 B a second; 5 sends from 5 syncs, 50 B, 10 B a send",
                "  void_reclaimer:hints: 0 sends a second, 0 B a second; 0 sends from 1 syncs, 0 B, 0 B a send",
                "No first syncs (joining, respawning, starting to track a holder)",
                "Bytes are the attachments' own, without the packet's header"),
                lines);
    }

    @Test
    void firstSyncsAreOneLineOfTheirOwnAfterTheAttachments() {
        // Four first syncs of 2,500 bytes in all over 5 s, as a crowd of shells coming into view sends them.
        List<String> lines = SyncCount.lines(100, 5_000_000_000L, tally().rows(Function.identity()), 4, 2_500);
        assertEquals("Attachment syncs over 100 ticks, 5 s: 11 sends to players carrying 4.3 kB, from 8 syncs of 3 attachments; the most bytes first:",
                lines.get(0));
        assertEquals("First syncs (joining, respawning, starting to track a holder): 0.8 sends a second, 500 B a second; 4 sends, 2.5 kB, 625 B a send,"
                + " all of a holder's attachments in each", lines.get(4));
        assertEquals(6, lines.size());
    }

    @Test
    void aWindowWithOnlyFirstSyncsSaysNoneWereSentByAChange() {
        assertEquals(List.of("Attachment syncs over 20 ticks, 1 s: none sent by a change",
                "First syncs (joining, respawning, starting to track a holder): 1 sends a second, 90 B a second; 1 sends, 90 B, 90 B a send,"
                        + " all of a holder's attachments in each",
                "Bytes are the attachments' own, without the packet's header"), SyncCount.lines(20, 1_000_000_000L, List.of(), 1, 90));
    }

    @Test
    void aLaggingServersRatesAreOverTheRealSecondsItsTicksTook() {
        // 100 ticks that took 8 s of real time, as on a server running at 12.5 ticks a second: the rates are a real second's.
        List<String> lines = SyncCount.lines(100, 8_000_000_000L, tally().rows(Function.identity()), 0, 0);
        assertEquals("Attachment syncs over 100 ticks, 8 s: 11 sends to players carrying 4.3 kB, from 8 syncs of 3 attachments; the most bytes first:",
                lines.get(0));
        assertEquals("  void_reclaimer:body: 0.8 sends a second, 525 B a second; 6 sends from 2 syncs, 4.2 kB, 700 B a send", lines.get(1));
        assertEquals("  void_reclaimer:energy: 0.6 sends a second, 6 B a second; 5 sends from 5 syncs, 50 B, 10 B a send", lines.get(2));
    }

    @Test
    void aWindowWithNoTimeMeasuredFallsBackToTwentyTicksASecond() {
        assertEquals("  void_reclaimer:body: 1.2 sends a second, 840 B a second; 6 sends from 2 syncs, 4.2 kB, 700 B a send",
                SyncCount.lines(100, 0, tally().rows(Function.identity()), 0, 0).get(1));
    }

    @Test
    void aWindowWithNothingSentSaysSo() {
        assertEquals(List.of("Attachment syncs over 20 ticks, 1.3 s: none sent"), SyncCount.lines(20, 1_300_000_000L, List.of(), 0, 0));
    }

    @Test
    void aWindowUnderASecondIsSaidInMilliseconds() {
        assertEquals("35 ms", SyncCount.time(0.0349));
        assertEquals("1 s", SyncCount.time(1));
        assertEquals("7.3 s", SyncCount.time(7.3));
    }

    @Test
    void bytesGoToKilobytesAndMegabytesOfAThousand() {
        assertEquals("999 B", SyncCount.bytes(999));
        assertEquals("1.0 kB", SyncCount.bytes(1_000));
        assertEquals("12.3 kB", SyncCount.bytes(12_345));
        assertEquals("1.50 MB", SyncCount.bytes(1_500_000));
        assertEquals("2.5", SyncCount.number(2.5));
        assertEquals("3", SyncCount.number(3.0));
    }

    /** Seven shells' bodies: shell 1 sends the most, two tie on bytes and part on sends, the rest by name; an energy from one player. */
    private static SyncCount.Tally<String> byHolder() {
        SyncCount.Tally<String> tally = new SyncCount.Tally<>();
        tally.sent("body", "shell 1", 900);
        tally.sent("body", "shell 1", 900);
        tally.sent("body", "shell 2", 600);
        tally.sent("body", "shell 3", 300);
        tally.sent("body", "shell 3", 300);
        for (String quiet : List.of("shell 7", "shell 6", "shell 5", "shell 4")) {
            tally.sent("body", quiet, 100);
        }
        tally.sent("energy", "Dev", 10);
        return tally;
    }

    @Test
    void eachAttachmentsHoldersAreCountedTheMostBytesFirstThenSendsThenName() {
        List<SyncCount.Holders> holders = byHolder().holders(Function.identity(), String::valueOf, SyncCount.MOST_HOLDERS);
        assertEquals(List.of(
                new SyncCount.Holders("body", 7, List.of(new SyncCount.Holder("shell 1", 2, 1_800), new SyncCount.Holder("shell 3", 2, 600),
                        new SyncCount.Holder("shell 2", 1, 600), new SyncCount.Holder("shell 4", 1, 100), new SyncCount.Holder("shell 5", 1, 100))),
                new SyncCount.Holders("energy", 1, List.of(new SyncCount.Holder("Dev", 1, 10)))), holders);
        assertEquals(new SyncCount.Row("body", 0, 9, 3_400), byHolder().rows(Function.identity()).get(0));
    }

    @Test
    void theReportNamesWhoSentTheBusiestAttachmentAfterTheRows() {
        SyncCount.Tally<String> tally = byHolder();
        List<String> lines = SyncCount.lines(20, 1_000_000_000L, tally.rows(Function.identity()),
                tally.holders(Function.identity(), String::valueOf, SyncCount.MOST_HOLDERS).get(0), 0, 0);
        assertEquals(List.of(
                "Who sent body the most: 5 of its 7 holders, the most bytes first",
                "  shell 1: 2 sends, 1.8 kB",
                "  shell 3: 2 sends, 600 B",
                "  shell 2: 1 send, 600 B",
                "  shell 4: 1 send, 100 B",
                "  shell 5: 1 send, 100 B",
                "No first syncs (joining, respawning, starting to track a holder)"), lines.subList(3, 10));
        SyncCount.Tally<String> one = new SyncCount.Tally<>();
        one.sent("energy", "Dev", 10);
        List<String> alone = SyncCount.lines(20, 1_000_000_000L, one.rows(Function.identity()),
                one.holders(Function.identity(), String::valueOf, SyncCount.MOST_HOLDERS).get(0), 0, 0);
        assertEquals(List.of("Who sent energy: one holder", "  Dev: 1 send, 10 B"), alone.subList(2, 4));
    }
}
