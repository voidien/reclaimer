## Control Panel, readout kinds: the Station Core (2026-12-05, readouts-station-core)
- From row(s): cp-readout-coverage (a readout for each of the seven far screen blocks, one PR each), cp-trial-rows (decide and log); the Control Panel plan's PR 31. Builds on `readouts-gravity` and `readouts-mass-anchor`.
- **What changed:**
  - `display/ReadoutKinds`: a new titled kind, `station_core` (`STATION_CORE`, a method reference to `stationCore`), reading the nearest Station Core, or the pinned one, through the existing pin (`nearest`).
  - `display/Readouts`: the pure formatter `stationCore` and its snapshot `StationCore`: "STATION CORE", "Station: name" (cut with "~" past 39 characters, as the Anchor's), its station's blocks in its goggles' words ("Assembled: n of m blocks", "Not assembled: up to m blocks", "Not its station: n blocks"), "Chest: n slots open, m filled", and "Replicator 2x within 8 blocks" only when the Replicator works faster near it (the goggles' rule and number format, with an ASCII "x" as the other readouts use).
  - `station/StationCoreBlockEntity.stationBlocks()`: the count its goggles show, as the Anchor's.
  - `datagen/ModDataMapProvider` + `readout.json`: the Station Core mapped; `datagen/ModLangProvider` + `en_us.json`: "Station Core".
  - Docs: `docs/design/extension-points.md` (the `readout` row's built-ins), `docs/design/plans.md` (the built-in readouts), `docs/design/ships-and-stations.md` (the Core's readout).
- **Tests:**
  - `ReadoutsTest` (unit): `theStationCoreSaysItsStationItsChestAndItsReplicatorAsItsGogglesDo` (each blocks line, no Replicator line without a boost, one-decimal numbers), `theStationCoreFitsWithALongNameAndTheLargestNumbers` (8 lines of 48 characters).
  - `gametest/control/BlockReadoutGameTests.aStationCoresReadoutFollowsItsNameAndItsChest`: in the world it reads its kind, "Not assembled: up to n blocks" and an empty chest; "Station: Kestrel" after `setStationName`; "2 filled" after two stacks go into its chest.
  - `BlockReadoutCoverageGameTests`: the Station Core off `STILL_MISSING` (three left: Fabricator, Probe Launcher, Data Monolith).
  - `ourKindsWithATitleSayTheyHaveOne` needed no change: it walks every kind of ours, and `station_core` is created titled.
- **Seen to fail:** 6 of 6 faults caught (`tools/fault.py`, one grouped run, baseline green), each for its own reason. GameTests, 3 of 3: the chest's filled slots read as 0 ("given two stacks it reads [..., Chest: 16 slots open, 0 filled"); the name read as a fixed "Kestrel" ("a new Core reads [..., Station: Kestrel, ..."); the Station Core put back on `STILL_MISSING` ("has its kind now"). Unit, 3 of 3: a Replicator line with no boost; "Assembled" when not its station; the name not cut.
- Not seen in a client: time was short at the end of the 12-05e lane (the lane's brief said to skip it); the lines are short, the unit test holds them to 8 of 48 characters, and `/void_reclaimer holo <pos> look` shows them in the next batch look.
- Left: an assembled station's lines are covered by the unit test, not a GameTest (assembling a station is a slow rig), as for the Anchor.
- Old wording: none.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205d-da-readouts-station-core-1: the Station Core's lines: "STATION CORE", "Station: name", its goggles' blocks words, "Chest: n slots open, m filled", and the goggles' "Replicator 2x within 8 blocks" only with a boost. Why: the goggles' own lines in their order, plus the chest, which is what a player keeps in a Core.
- Decided alone, yours to undo: n1205d-da-readouts-station-core-2: "the hold's state" in the plan is read as the Core's chest (open and filled slots), not an Anchor's hold, which the Core does not know. Why: the Core has no hold of its own; the Anchor's readout already says whether the station is held.
- Decided alone, yours to undo: n1205d-da-readouts-station-core-3: the block count comes from a new `stationBlocks()`, the goggles' cached count, not a fresh count. Why: one number for goggles and readout, as the Anchor's; counting reads every cell of the station's box.
