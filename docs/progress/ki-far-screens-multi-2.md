## ki-far-screens-multi-2: docs only: one listener is misled by a stale multi-block placing, not two (2026-11-27)

A correction to `ki-far-screens-multi` (ee119a3e9), made minutes after it: its note and its line in `docs/known-issues.md` said `Replicator.onBlockPlaced` reads the event's first block as `FarScreenPlaces.onPlaced` does. It does not: it counts one block placed for each placing event and never asks which block, so a stale first block does not mislead it. Only `FarScreenPlaces.onPlaced` needs the fix; the known-issues line says so now.

Known issues: none new.
