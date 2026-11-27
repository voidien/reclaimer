## ki-far-screens-multi: docs only: why the far-screens test fails in shuffled order 6: a placing told as a multi-block event that names a stale block (2026-11-27)

The leak the shuffle tool found at the close (`close-1127`), looked at once more with a log line in `FarScreenPlaces.onPlaced` (in a scratch checkout, not kept) and `tools/gametest.sh --shuffle 6 main`.

- **Seen:** the failing test's placing of its Fabricator arrived as a multi-block place event: "first Block{minecraft:void_air} at BlockPos{x=20481032, y=2, z=20511752}, all [... void_air was helm_top, ... void_air was helm_top, 178900, 80, 0 fabricator was air]". The first two entries are stale changes at a ship's plot, recorded during an earlier use that did not succeed; NeoForge tells them with the next placing in the level. `FarScreenPlaces.onPlaced` reads the event's first block, which is not a far-screens machine, so no row.
- **A game bug, not only a test's:** `Replicator.onBlockPlaced` reads the event the same way, and a player placing a machine right after such a use would get no row for it until they open it by hand.
- **Not fixed** (found 50 minutes before the stretch's end): the line in `docs/known-issues.md` ("Tests and tools") now says the cause, the two fixes (read a multi-block event's snapshots in both listeners; find the use that changes a Helm top without succeeding) and the command that shows it.

Known issues: this one, in `docs/known-issues.md`.
