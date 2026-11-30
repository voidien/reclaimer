## Relics: a Relic Locker given a loot table keeps what it kept as saved (L134) (2026-11-30)
- **What changed:** `RelicLockerBlockEntity.saveAdditional`, when the locker has a loot table not yet rolled, writes what it kept as saved (the stacks it can't read) in its `Items` beside the loot table; its readable slots are still not written then, as vanilla's. `loadAdditional`, finding a loot table, takes that `Items` list as kept, as saved. Before, a locker given a loot table after it kept something (a command, a showcase rebuild after a `/data merge`) wrote only the loot table, and what it kept was gone at the next load. Once the loot table is rolled and the locker saves and loads again, what can be read by then is read into its slots as before (`SavedStacks.loadItems`).
- **Tests:** GameTest `KeptItemsGameTests.aRelicLockerGivenALootTableKeepsWhatItCantRead` (a locker loaded with two stacks it can't read and two it can, then given a loot table: it saves the loot table and only the two kept ones; loaded and saved again it still has them; with the loot table gone and an apple put in, it saves the apple and then the two kept ones, the pickaxe's gone component whole).
- **Fault checks (`tools/fault.py`):** FAULTS_RESULT (planned: drop the `else if` in `saveAdditional`; drop the `else` in `loadAdditional`; each should fail the new test).
- **Review:** REVIEW_RESULT (saved data: the reviewer agent, CLAUDE.md rule 9).
- **Known issues narrowed:** L134 loses "a Relic Locker given a loot table later writes it over what it kept" and its "Checked 2026-11-23" note of the same.
- **Stacked on** `held-items-ride-deck` (it narrows the same L134 line).
- **Found by:** the known-issues sweep of the 11-29d stretch (built in a wait; not landed that stretch: its verify, faults and review are owed).
- Not seen in a client: no text or drawing changed.

## Decisions pending (for the owner)
- (n1130f-locker-loot-readable) A readable stack written beside a Relic Locker's loot table by hand (a `/data merge` on a locker holding items) is kept as saved and read into the locker once its loot is rolled, where vanilla's chest drops it: the default taken (extensibility rule 9: nothing saved is dropped). The other choice: keep only the stacks it can't read, as vanilla would drop the rest.
