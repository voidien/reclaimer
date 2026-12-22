## 2026-12-22: The Uplink Module goes on a Mech, the Ion Drive and Gyro Stabiliser on a Colossus (`module-sizes`)
- The Uplink Module's least body is the Mech (it was the Frigate); the Ion Drive's and the Gyro Stabiliser's is the Colossus. None of the three names the `ship` size class any more. The rule goes by rank, and the Frigate, Shuttle and Titan are at the Colossus's rank or over it, so they still take all three until they leave the game.
- A module whose `min_size` names a size class nothing loaded has fits no body, and the refusal says so ("That module needs a body of a size this world does not have."). It fitted every body before, a Drone included, so a class taken out of the game would have opened its modules to everyone (`BodyRules.fitsSize`, `BodyRules.Check.UNKNOWN_SIZE`). A module already in a body stays in it.
- `registry.DatapackChecks` also warns at start-up, and in `/void_reclaimer debug datapack`, of such a `min_size`: an item's own, or one a Replicator or fabricating recipe gives its result.
- The three descriptions name the body. `tools/progression.py` writes "Colossus up" in `docs/recipes.md`.
- Tests: `ModuleSizeTest`; `aMechTakesTheUplinkAndOnlyAColossusTheIonDriveAndTheGyro`; `aModuleOfAnUnknownSizeFitsNoBody` and `onlyTheTestPacksDanglingIdsAreFound` (the test pack's `fabricator/lost_size`); `aBodyRunsAShellFromItsOwnUplink` now runs from a Mech; `tools/test_progression.py`.
- Seen to fail: nine faults, all caught: the Ion Drive from the Mech up, the Uplink from the Colossus up, an unknown size answered OK (the GameTest and `ModuleSizeTest`), a size of the same rank refused, the refusal without its line, the start-up check without the modules, the Uplink Module not seen as a seat, and `tools/progression.py` not knowing the Colossus.
- Known issues: none.
- Not seen in a client: the three descriptions and the new refusal are words in boxes that already wrap.
- Left: the Uplink Module still opens at Starship, though a Mech can carry it from Expansion on (row n1222y-q-uplink-milestone).
- Left: the Progression Map page's template (`tools/progression_page.html`, "Body size") still says the Ion Drive, Uplink Module and Gyro Stabiliser need a Ship or bigger.
- Left: the hint of `scene orbit aboard wake` when no Uplink fits (`debug/OrbitWake`) still says "try body preset @s ship"; a Mech is enough now, and that preset goes with the Frigate.

## Decisions pending (for the owner)
- (n1222y-q-uplink-milestone) The Uplink Module fits a Mech but its recipe still opens at Starship. Default taken: the milestone is unchanged; the other choice is Expansion, beside the Uplink Seat.
- (n1222y-da-unknown-size) A module of a size class that is not loaded is refused with its own words and warned of at start-up; one already fitted stays and works.
