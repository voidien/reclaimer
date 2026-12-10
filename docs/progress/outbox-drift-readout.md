## Debug: link outboxes says how the old copy moved (outbox-drift-readout)

2026-12-10, a read-only debug readout under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1202e-outbox-drift-readout

## What was built
- `link/Outboxes.Row` gains `oldDrift`: the drift `Outboxes.OLD_DRIFT` remembers for the shell (how the last old copy seen going moved, which a wreck rebuilt for it takes), null when none is. Reading it changes nothing.
- `/void_reclaimer link outboxes <player>` (`debug/OutboxesReadout`) ends a row with "; the old copy went drifting X Y Z blocks a tick" or "; the old copy went still" when one is remembered, so a crash recovery choosing drifting or still (L124, wreck-drift-after-crash) can be read without a restart test.
- The row in `docs/debug-commands.md` says so; the backlog line is gone.

## Tests
- `OutboxesReadoutTest.theOldCopysDriftIsSaidWhenOneIsRemembered`: a drifting and a still old copy each read; the other rows unchanged with none remembered.
- Faults (`tools/ship.sh --faults`): the still case read as drifting, the drift's sign dropped; both caught. The row's wiring to the map is one `OLD_DRIFT.get`, not held by a GameTest: the map is filled only around a restart, which needs a restart test.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): the drift is said in blocks a tick, the unit the wreck's own drift is kept in, to four places.

Not seen in a client: chat lines of a debug command, read by the unit test.
