## Control Panel, readout kinds: the Data Monolith (2026-12-05, readouts-monolith)
- From row(s): cp-readout-coverage (a readout for each far screen block, one PR each), cp-trial-rows (decide and log); the Control Panel plan's PR 34, the last of the seven readout kinds. Builds on `readouts-probe-launcher`.
- **What changed:**
  - `display/ReadoutKinds`: a new titled kind, `data_monolith` (`DATA_MONOLITH`, a method reference to `monolith`), reading the nearest Data Monolith, or the pinned one, through the existing pin (`nearest`).
  - `display/Readouts`: the pure formatter `monolith` and its snapshot `Monolith`: "DATA MONOLITH"; before it rises "N of M blocks left to fill" and "with the Nanite Swarm" (its right-click's words, on two lines); once raised "Online, using P FE/t" or "Dark: no power, needs P FE/t" (its right-click's "using" and "needs"), "Energy X / Y FE", "Trust: T of 100, WORD" (the screen's four words), "Houses: H of A", "V villagers" ("1 villager"), and the archive's line in the screen's words ("Archive: R of A logs", "decoding P%", "needs power", "S of N shards", "nothing new in this"; an unknown state named, which `named` cuts at 36 characters).
  - `monolith/MonolithBlockEntity.menuData()` is public, so the readout reads what its screen reads (houses, the archive's state, percent, shards and logs).
  - `datagen/ModDataMapProvider` + `readout.json`: the Data Monolith mapped; `datagen/ModLangProvider` + `en_us.json`: "Data Monolith".
  - `BlockReadoutCoverageGameTests.STILL_MISSING` is empty: every machine and far screen block has its kind; the set and its check stay for a block added later.
  - Docs: `docs/design/extension-points.md` (the `readout` row's built-ins), `docs/design/plans.md` (the built-in readouts), `docs/design/earth.md` (the Monolith's readout).
- **Tests:**
  - `ReadoutsTest` (unit): `theDataMonolithSaysWhatIsLeftToFillOrItsPowerTrustHousesAndArchiveAsItsScreenDoes` (unraised, online, dark, every trust word's edge, every archive state and an unknown one), `theDataMonolithFitsWithTheLargestNumbers` (Integer.MAX_VALUE everywhere, lit and dark, every archive state and an 80-character one, within 8 lines of 48 characters).
  - `gametest/control/BlockReadoutGameTests.aDataMonolithsReadoutCountsTheCellsLeftToFill` (538_000, 80, 12_000): a Monolith just set down has every cell of its shape left; a cell filled with its stone takes one off the count.
  - `BlockReadoutCoverageGameTests.everyMachineAndFarScreenBlockHasAReadoutKind` passes with nothing missing.
- **Seen to fail:** FAULTS
- Not seen in a client: one batch look at the stretch's end (the holo look command).
- Left: the client look (the stretch's batch look). The raised lines are tested by the unit test only: raising a Monolith in a GameTest needs Earth and its whole shape (`MonolithGameTests.villageAt`), too heavy for a readout test.
- Old wording: none.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205f-da-readouts-monolith-1: the raised lines are its right-click's and its screen's in their order (title, online or dark with what it uses, energy, trust with its word, houses, villagers, the archive's line); before it rises, its right-click's "N of M blocks left to fill with the Nanite Swarm" on two lines. Why: the words a player already reads on the block, and both fit 48 characters with the largest numbers.
- Decided alone, yours to undo: n1205f-da-readouts-monolith-2: the screen's "Houses: H of A, V villagers" is split into "Houses: H of A" and "V villagers", and the right-click's energy line into "Online, using P FE/t" and "Energy X / Y FE". Why: one line each overflows 48 characters with the largest numbers; split they fit, and the readout still has 7 of its 8 lines.
- Decided alone, yours to undo: n1205f-da-readouts-monolith-3: no sector line and no tributes line. Why: the screen shows neither as text (the tributes are its slots), and the row's place on the grid already says where it stands.
