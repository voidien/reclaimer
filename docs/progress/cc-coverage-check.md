## CC: Tweaked coverage: every block with state has a peripheral or a written reason, and the inherited peripherals are called by a real computer (2026-12-01)
Answers n1201a-x-core-peripherals and n1201a-x-cc-coverage-tests.
- **The reasons:** `docs/CC_PERIPHERALS.md` has a new section, "Blocks with no peripheral", one line for each block entity type with no peripheral and why:
  - the **Dense Core** keeps nothing of its own: every one pulls the same, by the config;
  - the **Relic Core**'s kind of logs would tell the wreck's story before a log is decoded;
  - the **Relic Locker** is a chest that CC's own inventory functions already reach.
- **The rule's wording:** `docs/design/ships-and-stations.md` said "All existing blocks with state now have peripherals". It now says each has a peripheral or a written reason in that section. The new-block skill says the same.
- **The fast check:** `EveryBlockEntityHasAPeripheralOrAReasonTest` (in `fastTest`) reads the sources, as `CCPeripheralsListedTest` does. Each block entity type registered in `ModBlockEntities` needs one of these:
  - a generic source in `CCCompat.Sources.all()` with a `@LuaFunction` whose first parameter is the type's class or one it extends or implements (the Bio Engine is covered by the Chemical Thruster's functions);
  - every one of its blocks on CC's block capability (`registerCapabilities`);
  - a line under "Blocks with no peripheral".
  It also fails for a line there naming a type that has a peripheral after all, or one that does not exist. The list of reasons lives only on the page, so a reason and the check cannot drift apart.
- **Files the unit tests read:** `docs/CC_PERIPHERALS.md` is now in `tools/rule-files.txt`, so a docs-only branch that edits the list runs `fastTest`. The `build.gradle` comment names the new test beside the others that read the page.
- **The real-computer test:** `CCRealComputerGameTests.aRealComputerCallsWhatTheBioEngineAndTheSolarTrackerMk2HaveFromTheirParents` has a batch of its own (`cc_real_inherited`), spot 537,000, computer 5,226,160. A real computer finds a Bio Engine and a Solar Tracker Mk II by their ids. It reads the engine's tank (500 mB of Purified Water) and `isFiring`, and the tracker's `getSunlight` and `getSpeed`. Each answer must be the block's own.
- **Tests:** TESTS_LINE

## Decisions pending (for the owner)
- **The Relic Locker joins the list (taken alone).** The audit named only the Dense Core and the Relic Core. The check found a third block entity with no peripheral: the Relic Locker. It gets the line "CC's own inventory functions reach it" (`RelicBlockGameTests.aLockerFillsFromItsLootTable` shows it has an item handler), not a peripheral of its own. To undo it: give it a peripheral and remove its line.
