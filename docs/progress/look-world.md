## Debug: the look world, `scene owed` (2026-12-12, look-world)
The owner's "Build it" on `n1212b-idea-look-world`: a batch client look was an hour of setup, wreck by wreck.

- `/void_reclaimer scene owed` (`debug/LookWorld`, a new `TestScenes.Scene.OWED`) builds, in one call through the real code, a row of stops running east, 16 blocks of air between each (`debug/LookWorldLayout`, pure) and 3 cleared round each, so an asteroid the row runs through hides nothing: a small station `Look Station` (Station Core on an iron deck, assembled as `scene station` does, its Gravity Generator renamed `Look Generator` through `BlockNames.rename`); a shelf of the wreck props (`#void_reclaimer:relic_props`) and the three wreck lights; a shelf of one heavy part of each kind the designs name; then every wreck design by id, as `relic build` builds it, with a fixed seed a design so building again builds the same over itself. Last, the nearest real geode, found as `asteroid locate geode` finds it (not built: a geode is a giant asteroid).
- The reply lists each stop by number with its anchor and a `/tp @s X Y Z 0 20` that looks at it from the south, and under it each prop or part, a wreck's crawlspace cache and heavy parts, or the geode's crack mouth, with where it stands.
- `docs/debug-commands.md`: the `scene owed` row, and `scene owed` on the "find a tool by task" row for scenes.
- Tests: `LookWorldLayoutTest` (3 unit: the anchors, no two stops touching, a bad extent refused); `LookWorldGameTests.theLookWorldBuildsEveryWreckThePartsAStationAndFindsAGeode` (aero: every design's stop has its first block where it says, each shelf its key block and names every prop, light and heavy part kind, the station is afloat with its Station Core and the renamed Gravity Generator aboard, a geode stop is listed). Faults (`tools/fault.py`, baseline green): 4 of 4 caught: the first design left out ("no stop for the wreck void_reclaimer:ark"), the generator's rename left empty (its name null), the wrecks not written ("no relic_hull at ..."), and the layout's gap dropped (both layout tests).
- Not seen in a client: owed to the 12-12c batch look (it is the tool for that look).

Closes: n1212b-idea-look-world

Known issues: none.

## Decisions pending (for the owner)
- (n1212c-da-look-world) Decided alone (a debug aid): the stops and their order (station, props and lights, heavy parts, the wrecks by id, the nearest real geode last, found rather than built), 16 blocks between stops along +x from the scene's spot, the look spot south of each stop looking north, and "a renameable tagged block" read as a block given a name (the Gravity Generator, the block of the owed names look), since `#void_reclaimer:control_panel_no_rename` is empty in play.
