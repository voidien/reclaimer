
## Debug: `core list` checks each row against the core really there (i111, 2026-11-12)

The `core list` part of idea i111. Under each row of a player's Backup Core list, listed or waiting, the command now says what is really at the row's place (`debug/CoreRows`): it matches the core there; the dimension is not on this server; the place is not loaded; no Backup Core is there; or the core differs, each difference named (another core's id, a row with no id, another owner or none, other charges, another name). It reads what is loaded and loads nothing. A core aboard an unloaded ship reads "not loaded".

- `command/ModCommands.listCores` prints the line under each row, as plain words like the other debug readouts (no lang key).
- Nothing in `core/` changed. Listed in `docs/debug-commands.md`.

**Tests:**
- Unit, `CoreRowsTest`: a match, the three places that cannot be read, each difference, a row with no id.
- GameTest: OWED (not written yet): `BackupCoreGameTests`, a placed core reads "matches", and after its block is swapped for air without the list hearing, "NO Backup Core".

**Seen to fail** (`tools/fault.py`, cold): OWED.

## Known issues
- The check never loads a chunk, so a row far away always reads "not loaded".
