## bh5-orbit-keeper-band: the found orbit keeper keeps the closest pass outside the inner band (2026-11-29)
Black holes Phase 5, step 19 of the plan (`docs/design/plans.md`, "Phase 5 plan"; the owner's answer "Read the inner band from getOrbit"; the T14's CC lane). The found script `orbit-keeper` (the mind kind's third log, "Watch") warned when the closest pass came under 1.5 edge radii of the middle and burned it up to 1.6, both inside the default inner band of 2 r, where a passing hull's blocks break: a keeper that did its job still lost blocks every lap.

- **`orbit-keeper.lua`** reads the inner band from the Helm's `getOrbit()` (`innerBand`, in blocks, since `bh5-cc-orbit-margin`): "near" is under 0.3 edge radii outside it and a burn lifts the closest pass to 0.6 outside it (`NEAR`, `TARGET`, `nearLine`, `targetLine`). A Helm that tells no band is read as the default 2 r.
- What it says names the band: the orbit's line gives the closest pass as clear of the inner band, inside it or inside the edge; the warning is "only N blocks outside the inner band, where a passing hull's blocks break", "dips N blocks into the inner band: every lap breaks hull blocks" or, as before, "inside the edge, and the edge keeps what crosses it"; then "clear of the inner band again", and a stopped burn waits for that. The lore at the top of the log is unchanged; its use notes say the new lines.
- `docs/CC_PERIPHERALS.md` (the found scripts' table) and `docs/design/ships-and-stations.md` (item 11) say so.
- **Tests.** `LuaProgramsTest`: the stand-in Helm's orbit carries `innerBand` 200 (2 r of an edge of 100), so near is 230 and the target 260; the near warning at 215, the band dipped at 140, inside the edge at 60, clear again at 250, a falling orbit dipping 80 into the band, and the burn from 120 past near (245) to clear (265). `CCRealComputerGameTests`: the real computer's orbit line may name the band, and the real burn lifts the closest pass up to the target, 0.6 edge radii outside the black hole's own inner band (it asked for 1.5 edges before). Both real-computer keeper GameTests pass, the burn on a real vessel lifting the closest pass to the new target. Faults (in the Lua, against `LuaProgramsTest`): no margin over the band, a lower burn target, and the edge read as the band: 3 of 3 caught.

## Decided alone, yours to undo
- `t1129a-da-keeper-band-words`: the keeper's new lines ("clear of the inner band", "only N blocks outside the inner band, where a passing hull's blocks break", "dips N blocks into the inner band: every lap breaks hull blocks"), wording under the trial.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
