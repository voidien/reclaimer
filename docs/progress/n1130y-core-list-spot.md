## Tooling: core list says the spot a respawn would take (2026-12-09, n1130y-core-list-spot)

Closes: n1130y-core-list-spot

- `core list` adds a line under each row whose core is loaded: the spot a respawn there would take (`Tether.freeSpotNear`) and why each
  side tried before it was refused, feet or head (a block's id, fire, or a fluid other than water), or "NONE free"
  (`Tether.spotLine`, `CoreRows.spot`). `Tether.free` now reads the same `refusal` the line names, so the two cannot drift (same three
  conditions, same result). Read-only.
- Tests: `BackupCoreGameTests.coreListSaysWhatIsReallyAtARowsPlace` reads the line through the real command (a fresh core: above, nothing refused; a gone core: no line). `TetherGameTests.aFreeSpotIsNeverInFireOrLava` reads the line with lava at the head of the spot above and fire at the feet of
  the spot north (south taken, both refusals named), and with lava in every spot (none free).
- Seen to fail (tools/fault.py, 3 of 3 caught): the head never read (above taken in lava); fire named as a block; no refusals listed.
- Listed in `docs/debug-commands.md` (`core list`); its backlog line deleted.
- Not seen in a client: a chat line of a debug command, read by the GameTest.
- Known issues: none.

## Decisions pending (for the owner)

- Decided alone, yours to undo (n1209m-da-core-spot-refusal): a side refused at its feet names only the feet, not also the head; the
  first reason found is the one that refused it.
