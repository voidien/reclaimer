## Fabricator screen: the words fit (found by a look at the screen as it is on main, 2026-11-14)

Steps 5 to 13 of the Fabricator track each changed the screen in its own branch, and each was looked at there. Nobody had looked at all of it together on `main`, so this was done after the full CI: `debug screen fabricator` in the test client (window 1280x720, GUI scale 3), every view (List, Grid, Storage, Patterns), every button, a chest of logs and stone beside the block. `quick.sh gui` found no overlap in any view. Three places had words that did not fit, and are fixed here, all in `FabricatorScreen`:

- **The toggle's label "Patterns" was cut to "atterns"** (and it scrolls, as a clipped button label does). The toggle was 42 px wide, made for "Storage", and PR 10b gave it a fourth view whose label is 43 px long; a button keeps 2 px of margin on each side. It is 50 px now (`TOGGLE_WIDTH`), so the search box beside it is 56 px wide, not 64.
- **The empty-list sentences ran out of the list,** over the queue's heading and under the JEI side bar: "No storage touches this Fabricator, or it is empty" in the Storage tab, and "No patterns saved: click a star by a recipe" in the Patterns tab. They are word-wrapped to the list's width now (`drawWordWrap`), as is the line for a search that nothing matches.
- **The tree panel's title cut a long name without a sign** ("Acacia Boat with" for "Acacia Boat with Chest"). It ends in "..." now, as the Replicator's lists do (`FabricatorScreen.cut`).

Seen and fine: the list with its split counts ("you have 0 (+12 in storage)"), a row's tooltip, the star hollow and filled with its two tooltips, saving and forgetting a pattern, the Grid with its ghost cells and Make and Clear, the Storage tab's cells ("1.4k", "64", a lone diamond with no count) with their tooltip, taking a stack and putting it back by clicking, the Pay and Out buttons cycling with their tooltip, the tree panel with a count (Shift for ten) and a tree that cannot be made (orange text, the Queue button dim), and the queue's "Done, but the output is full".

Tests: none. A drawn label cannot be asserted in a GameTest (no screen) or a unit test (no font); the three fixes were looked at again in the test client after they were made, in the same views.

## Ideas for the owner
- **Have `quick.sh gui` say when a button's label is wider than the button.** The toggle's clipped "Patterns" was only found by looking at a shot; the screen already hands `gui` every widget with its box, so listing each widget whose message is wider than its width less 4 px ("clipped") would find this kind of fault at once, in every screen. Not built without a yes (it would go in `docs/debug-commands.md`).
