## A game time per systems-online entry (i004, part one; 2026-11-12)

- `body/OnlineSystems.Entry` has a third field, `time`: the server's game time at the look that logged it (`SystemsLog.check`). Saved as `time`, synced as a var-long. An old save's entries read as 0 ("unknown"), and 0 is not written back, so an old log's file does not change.
- Which system an entry is never depends on its time: `has`, the "already logged" check and `systems forget` go by kind and id (`Entry.is`). `OnlineSystems.untimed()` gives the systems without times.
- `systems list` shows each entry's time, or "time not saved".
- Tests: `OnlineSystemsTest` (a new system takes the look's time and an old one keeps its own; an old save reads as unknown; times read back from the save and the synced copy; a negative time reads as unknown), `SystemsReadoutTest`, and `SystemsLogGameTests.eachSystemIsLoggedTheFirstTimeItComesOnline` now checks the times and that a rejoin and a death keep them. Fault check: logging with time 0 ended "Caught: 1 failed."
- No reviewer agent: the save change is one optional field with a default, covered by the old-save unit test.
- Not done (still i004 in `docs/approved-ideas.md`): the hints seen have no times, so the Journal's order is unchanged. Nothing a player sees changed in this PR, so there was no client check.

## Decisions pending (for the owner)

- **i004, how the Journal should sort once hints have times too:** my default for part two is one list by time, with rows from before times were saved first, in their old order (hints, then systems). The milestones' logs would stay first as now, unless you want them in the same timeline (they have no saved time either).
