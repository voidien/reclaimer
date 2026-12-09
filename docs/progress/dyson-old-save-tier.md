## Dyson: an old save takes the tier its counts give now (2026-12-08, dyson-old-save-tier)

- **The owner's answer (2026-12-08, row n1208e-dyson-old-save-tier: "I don't care about old saves at this point"):** a Dyson save written before `tier_reached` was kept loads with a tier reached of 0, and the level's load (`Dyson`, which raises the tier reached with the config's thresholds) lifts it to the tier its counts give under today's rule. Trusses such a save holds without tier 2's 51 satellites no longer count, so a sphere of 10 satellites and the lattice's trusses, tier 3 when it was written, loads at tier 1. `DysonTiers.tierBeforeTierReached` is gone.
- Tests: `DysonTiersTest.anOldSaveLoadsAtTheTierItHad` becomes `anOldSaveLoadsAtTheTierItsCountsGiveNow` (60 trusses and no satellites: tier 0); the restart test `anOldDysonSaveKeepsItsTierOverACrash` becomes `anOldDysonSaveLoadsAtItsCountsTierOverACrash` and expects tier 1 (renamed in the `restart:` matrix of `.github/workflows/build.yml`).
- Seen to fail (`tools/fault.py`, 2 of 2 caught): an old save read with a tier reached of 3 fails both, the unit test ("expected: <0> but was: <3>") and the restart test ("did not load at tier 1, the tier its counts give now"); both pass on the change.
- Saved data: a full CI follows the merge.

## Decisions pending
- None.
