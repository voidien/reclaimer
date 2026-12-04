## Tools, Mission Control's open section panel follows a newer failed run and the day, and tries again after a failed fetch (2026-12-04, mission-sections-rev)

Review finding on `mission-sections-collect` and `mission-section-page` (round 3), in `tools/mission/collect.py`, `server.py` and `index.html`:

- **The sections' rev covers everything the panel says.** `collect_sections` now folds a newer failed full run (its sha and time) and the day into `rev`, beside the origin sha, the map, the last green run, the plans and the live work. Before, the page asked for the panel again only when the rev moved, so an open panel could miss "the run on D failed" and keep yesterday's 7-day count while the chip beside it had today's. The client-look count needed nothing more: `looked()` reads only the merges' own commits, which the origin sha already covers (that part of the finding was checked and is not a gap).
- **The server keeps a panel by (id, rev) only.** Its red-run and day extras did nothing while the page never asked again; they now live in the rev itself.
- **A failed fetch is tried again.** The page no longer marks the rev as answered when `/api/section` fails: it waits 30 s (as an open plan's list does) and asks again at the next refresh. A tapped chip still scrolls to its panel only the first time.

Tests: `test_mission_collect.py` (`SectionsCollect`): the rev moves with a newer failed run and with the next day, and not for the same answer; `test_mission_server.py`: the panel memo is keyed by the rev alone, and in node a fetch that fails once waits out the back-off, is asked again, and is not asked a third time once answered. Faults (`tools/fault.py`, each failure read, 4 caught): the red run dropped from the rev; the day dropped; a failed fetch marking the rev answered; the back-off dropped.

Not seen in a client: no new text; only when the panel is fetched again changes, tested in node.

## Decisions pending
- n1204t-da-mission-sections-rev-1: the day in the rev is the local date of the collect's clock, since the 7- and 30-day counts move once a day and a once-a-day refetch of one panel is cheap.
- n1204t-da-mission-sections-rev-2: a failed panel fetch waits 30 s before the next try, the same back-off an open plan's list uses, so a server that is down is not asked every 5 s.

## Known issues
- None.
