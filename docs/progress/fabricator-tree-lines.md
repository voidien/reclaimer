## Fabricator screen: a tree's "Makes" and "Costs" no longer fall out of the panel (2026-11-14)

The second look at the screen on `main` (after `fabricator-screen-fit`), at a tree with several steps: "Acacia Boat with Chest" from a chest of logs and four saved patterns. The tree panel draws a line only if it fits above its two buttons, and that room is four lines. "Runs: 2 x Acacia Planks, 1 x Acacia Boat, 1 x Acacia Boat with Chest" wrapped onto three lines, so "Takes" was the last line to show and "Makes" and "Costs", which a player reads before pressing Queue, were dropped without a sign. Any tree with three steps does this.

A tree that can be made is now four lines, one each (Runs, Takes, Makes, Costs), so that all four are always there. A longer line is cut with an ellipsis ("Runs: 2 x Acacia Planks, 1 x A...") and is shown whole, wrapped, in a tooltip while the mouse is on it. The text for a tree that cannot be made, or has no room, or is short, is unchanged: it is one sentence and wraps as it did. `FabricatorScreen.renderTree` (it takes the mouse now) and `TREE_TIP_WIDTH`; the rule is in the Fabricator paragraph of `docs/design/ui.md`.

Seen in the test client (`debug screen fabricator`, window 1280x720, GUI scale 3): the same tree before (three lines of "Runs", then "Takes", nothing after), and after (four lines, the cut ones ending in "...", the tooltip of "Runs" showing the whole line over two lines); Queue on that tree ran it as one job (the "New Recipes Unlocked" toast came with it, as a tree learns each recipe it runs) and the panel planned the next one from what was left.

Tests: none; a drawn line cannot be asserted in a GameTest (no screen) or a unit test (no font).

## Decisions pending (for the owner)
- **A tree's lines are cut and shown whole in a tooltip, in the order Runs, Takes, Makes, Costs.** The other ways: scroll the panel's text with the mouse wheel; or put "Makes" and "Costs" first and let "Runs", the longest, be the one that is cut. A tooltip loses nothing and changes no layout, so it was taken alone.
