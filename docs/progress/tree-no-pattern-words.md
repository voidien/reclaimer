## A tree with no saved pattern says the star saves one (2026-11-21, `tree-no-pattern-words`)
Found in the first-hour pass, part 4 (the owner's briefing of 2026-11-21: the first hour in a client, small fixes as small PRs). Every row of the Fabricator's list says "Right-click: plan a whole tree of crafts", and trees use saved patterns only (the owner's answer, Fabricator step 3). A new player has none, so the first right-click, on a Solar Panel, said "No saved pattern makes Solar Panel, and 1 are short." in the tree panel and on the action bar: wrong for one ("1 are"), and nothing said how to save a pattern.
- **The line** (`message.void_reclaimer.fabricator.tree.no_pattern`, `ModLangProvider` and `en_us.json`): "No saved pattern makes %s (%s short). A recipe row's star saves its pattern." The item and the count are as before; a computer's `planTree` still answers `no_pattern` with them, unchanged.
- `docs/design/ui.md`, "The Fabricator's views and patterns", quotes it.

Tests: `FabricatorSwitchLangTest.aTreeWithNoPatternSaysTheStarSavesOne` (unit, new): the line names the star, its count takes no verb, and it keeps both its item and its count.

Client look: (a fresh survival world, 1280 x 720 at GUI scale 3, a placed Fabricator, no saved patterns) a right-click on Plate shows "No saved pattern makes Plate (1 short). A recipe row's star saves its pattern." on three lines in caution amber; on Heavy Weighted Pressure Plate, the longest name in the first-hour list, four lines, the last just above Queue and Back.
