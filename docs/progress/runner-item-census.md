## 2026-12-22: The item count looks inside a Runner pack (`runner-item-census`)
- `/void_reclaimer link census` counted a Runner pack with the stack on its bot's hooks and the filters in its slots as one thing, so a count taken while the bot was out read its stack as gone, and one after as new. A pack now counts as the plain pack, with that stack and each real filter on their own; a picture of an item in a slot is no item. Only the debug readout and the tests that use it change.
- Test: `ItemCensusGameTests.theCensusCountsWhatARunnerCarriesAndItsFilters`. Seen to fail three ways: the bot's stack not counted, a real filter not counted, and a picture counted as an item.
- The known issue `runner-item-census` is closed.
- Not seen in a client: a debug command's text, no new words.
