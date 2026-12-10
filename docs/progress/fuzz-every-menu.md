## Tests: the menu fuzzer runs on the Fabricator's and the Matter Extractor's menus (fuzz-every-menu)

2026-12-10, a test helper under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1116z-fuzz-every-menu

## What was built
- `gametest/ui/MenuFuzzGameTests`: `MenuFuzz` (until now run only on the Station Anchor's chest) on the two other menus that hold a block's items, the Fabricator's (its output, take-only) and the Matter Extractor's (its nine output slots): three seeds of 400 random clicks of every kind a survival player can make, each checked at once against the items in the block, the player's inventory, the cursor and those thrown nearby; none may be made or lost. Test-only.
- The idea also named the Dust Tank and the Replicator's screens: neither has an item menu (the tank is filled by hand and by pipes; the Replicator is a screen of its own over payloads), so there is nothing there for this fuzzer. The Probe Launcher's and the Data Monolith's menus are left out: a button there fires a probe or takes a tribute, which spends items by design, and the fuzzer counts that as lost.
- No bug found: both menus kept every item over all three seeds.

## Tests
- `randomClicksOnTheFabricatorsOutputMakeAndLoseNoItems`, `randomClicksOnTheMatterExtractorsOutputMakeAndLoseNoItems` (main suite).
- Faults (`tools/fault.py`, run by `tools/ship.sh --faults` in its hold, which stops the ship on one not caught), 2 of 2 caught: in each menu a shift-click that empties an output slot puts the stack back (items made).

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): the Probe Launcher's and the Data Monolith's menus are not fuzzed (their buttons spend items by design); fuzzing them would need the fuzzer to know a button's cost, a later change if wanted.

Not seen in a client: test-only.
