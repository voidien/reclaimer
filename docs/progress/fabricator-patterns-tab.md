## Fabricator answers, PR 10b: the Patterns tab, and a star on every recipe

The screen half of "a Patterns tab" (the owner's answer of 2026-11-14 on the Step 3 page: "Trees use saved patterns only (many, kept on the block, a Patterns tab)"). PR 10a sends the screen the block's saved patterns; this PR shows them. The button beside the Fabricator screen's title now cycles four views, the list, the Grid, the Storage tab and the Patterns tab (its label names the next one). The Patterns tab is the list of recipes with only the ones this Fabricator holds a pattern for, so the search box, the greying of what can't be made yet, the tooltips, the scroll and a click to queue all work as they do in the list.

Every row of the list, in either view, has a star at its right end: hollow when the mouse is on the row, filled (in the accent colour) when the recipe is a saved pattern. A click on the star (the row's last 12 px) saves the recipe as a pattern, or forgets its pattern, and does not queue it; a click anywhere else on the row queues it as before. The click only sends `FabricatorActionPayload.savePattern` or `forgetPattern`: the server checks again (`Fabricator.mayPattern`, the milestone and the world's limited crafting, and `fabricator.patterns`, the most), and the star follows what `FabricatorPatternsPayload` says came of it, so a refused click changes nothing. The star's tooltip says what the click does: "Save as a pattern", "Forget this pattern", or why it can't: "Patterns are switched off", or "Patterns are full: 64 of 64" with a second line, "3 of them can't be read, and still count", when patterns kept unread are what fills it. With nothing saved, the Patterns tab says how to save one ("No patterns saved: click a star by a recipe").

Words: 7 lines under `screen.void_reclaimer.fabricator.` (`patterns`, `patterns.empty`, `pattern.save`, `pattern.forget`, `pattern.off`, `pattern.full`, `pattern.unread`), generated; `FabricatorSwitchLangTest.thePatternsTabAndItsStarsHaveTheirWords` checks that each exists. The look and the clicks were seen in the test client (`debug screen fabricator`): a star saved a recipe on the server and the menu's payload turned it filled; the toggle went Grid, Storage, Patterns and back to the list; the Patterns tab listed only the saved recipe.

Not in this PR: a Save button beside Make and Clear in the Grid (the laid recipe is a row in the list too, so its star does it), keyboard and narrator support for the star (the rows are widgets, the star is a part of one), and what a pattern is for: the planner and the tree panel follow (PRs 11 to 13).

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- **Keyboard access to the star** (a key on the focused row, say Shift+Enter, to save or forget its pattern). Not built without a yes.
- **A Save button in the Grid** that saves the recipe the laid items make, as the row's star does. Not built without a yes.
