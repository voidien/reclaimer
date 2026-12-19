## Ships: crash-report, the crew's one-line report after a crash (2026-12-18, crash-report)

PR 3 of the crash plan (`docs/design/ships-and-stations.md`, "Crash damage: the feel, the warning and the Repair Bay"; the owner's answer: a one-line report to the crew).

- `ship/CrashReport`: hears `ShipCrashEvent` last and uncancelled, as `CCEventBridge` does, and counts only the crashing vessel's own blocks (a world block it broke is on no vessel). A break counts as broken; a block that wears and stays counts as cracked, with the Nanite Swarm's mend cost for each stage the hit wore (`SwarmMend.cost`, at least one stage). Twenty ticks after a vessel's first crashed block, everyone aboard (`ShipPortalTravel.crewOf`) gets one chat line (`message.void_reclaimer.crash_report`): blocks cracked, blocks broken, and about how much dust mends the cracks, rounded up. A crash lasting several ticks is one report. Nothing is saved; a vessel removed before its second is up is told nothing. No packet, saved data or config.

Tests: `CrashReportTest` (the wait, the counts, the mend dust a stage, rounding up); GameTest `CrashReportGameTests.aCrashIsReportedOnceAndCountsOnlyTheVesselsBlocks` (nothing before the second, then one report of 3 cracked and 1 broken, a world block left out).
Faults: see the ship's fault run.
Not seen in a client: a chat line from a lang key; to look at with the stretch's batch client look.
Left: nothing.

## Decisions pending (for the owner)
- (n1218k-da-crash-report-line) The crash report is a chat line a second after a vessel's first crashed block, to everyone aboard: cracked, broken, and the mend dust rounded up. Only the vessel's own blocks count. Decided alone (wording and layout).
