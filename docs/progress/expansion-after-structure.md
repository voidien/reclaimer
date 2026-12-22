## 2026-12-22: Expansion waits for the first base (body overhaul: `expansion-after-structure`)
- The owner's answer of 2026-12-22: Expansion asks for First Structure as well as 200 gathered of one kind of dust, so the first base comes before the next body. Data only (`all_of` of `milestone_reached` and `dust_collected`); dust gathered before the base still counts, so Expansion opens in the same check when the base stands and the dust is there.
- The Objectives panel no longer names Expansion before the first base. A player who already has Expansion keeps it. The hint reads "Build the first base (First Structure), and gather 200 dust of one kind".
- Tests: `ReplicatorLogicTest` (the rule, and what `why` says), `ObjectivesTest.expansionIsNoObjectiveBeforeTheFirstBase`, `BodyGameTests.gatheringOneKindReachesExpansion`, `StarshipGameTests.starshipWaitsForExpansion`.
- Seen to fail (`tools/fault.py`): the condition swapped for another milestone in the generated file (`gatheringOneKindReachesExpansion` unlocks with no first base) and left out of the built-in one (`ReplicatorLogicTest`, `ObjectivesTest`).
- Not seen in a client: one hint's words.
- Known issues: none.
