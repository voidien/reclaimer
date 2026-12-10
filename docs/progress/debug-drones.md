## Debug: debug drones prints the drone index (2026-12-09, `debug-drones`)
- `/void_reclaimer debug drones [player]` (`debug/DronesReadout`, the owner's "Build it" on `n1209n-idea-debug-drones`): the saved drone index (`helper/DroneIndex`, Control Panel plan PR 58), or only the drones `player` owns, one line a drone (at most 24, then how many more): its id's first eight characters, its owner (online name, then the profile cache, then the id), loaded now or not, its last place and dimension, its links by name and its link number; then the count of rows that can't be read. Read-only: it writes nothing and loads no chunk. Listed in `docs/debug-commands.md`.
- Tests: `DronesReadoutTest` (a drone's whole line, an unowned unloaded drone with no links and unread rows, a long index cut at 24 with the rest counted).
- Fault checks (`tools/fault.py`): see the PR body.
- Not seen in a client: chat lines from a debug command.

## Decisions pending (for the owner)
- None.
