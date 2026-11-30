## The client look batch of 2026-11-30 (owed by the 11-29d stretch's player text)
- **What changed:** docs only. These are the test client looks that the 11-29d stretch's player text was owed (CLAUDE.md, "Tests"), done in one batch at the stretch's end.
- **Client look:** 2026-11-30, the test client at 1280 x 720, GUI scale 3 (a 427 x 240 GUI), on main 6519f4691. The setup was the arena in creative, wearing Create's goggles, with a Matter Extractor in a casing of portal frame.
  - `bh6-extractor-block`:
    - the name "Matter Extractor" in Jade;
    - the action bar "Matter Extractor casing formed." on a sneak-use (`debug use ... sneak`);
    - in a second client on `extractor-screen-inset`, at GUI scale 3, through `debug use ... sneak` with command feedback off: "Matter Extractor casing set down." fits the action bar, as does the item's tooltip in the inventory ("The heart of a 3 x 3 x 3 casing of frame blocks, in the middle of its near face: sneak-use to form it. Runs on Forge Energy.", wrapped, whole);
    - **found:** "The casing is incomplete: a 3 x 3 x 3 cube of frame blocks in front of the extractor, with the extractor in the middle of its near face." is one action bar line much wider than the screen, cut at both edges, so neither its start nor its end can be read. `client/hud/ActionBarClearance` wraps a long line only when the pilot's rows or the stack right of the hotbar stand beside it, and with nothing beside it left the line to vanilla. It is fixed in `action-bar-screen-edges` (merged as 5a241e2c8: the room is bounded by the screen's edges less 4 px too, so the line wraps onto two centred rows at 720p), which has its own look;
    - the Replicator's description, under `bh6-extractor-text` below.
  - `bh6-extractor-standing` and `bh6-extractor-goggles`, Jade and the goggles:
    - an unformed extractor: "Not extracting: its casing is not formed.", with "0FE / 100kFE" in Jade and "Energy: 0 / 100000 FE" in the goggles;
    - formed, but standing on the world: "Not extracting: it must be aboard a vessel or station.".

    The right-click line that `bh6-extractor-standing` reworded is no longer shown in the game since `bh6-extractor-menu`; its reasons show in these lines.
  - `bh6-extractor-output`: the full reason, in the screen's picture (`/vrphoto screen matter_extractor full`). It reads "Not extracting: its output is full: take its items out, or let a Fabricator draw its dust.", wrapped over three rows, with "Carbon: 1000 / 1000" under it.
  - `bh6-extractor-menu`:
    - A real right-click on the formed extractor opens the screen. It shows the title, the goggle lines wrapped to the panel ("Energy: 0 / 100000 FE", "Not extracting: it must be / aboard a vessel or station."), the nine output slots and the inventory. `quick.sh gui` found no overlaps.
    - The picture of a working one (row `n1130i-da-working-line`) reads "Energy: 64000 / 100000 FE", "At 42.0% of full output, in orbit; 3 working this black hole", "Ice: 40 / 1000" and "Metallic: 120.5 / 1000", with three stacks out.
    - **Found:** at this 240-tall GUI the frame's circuit band ran under the title and under the text's first and last letters. It is fixed in `extractor-screen-inset` (merged as bfc60019d), which has its own look.
  - `bh6-extractor-text`: the Replicator's Blocks tab, searched for "extractor", lists "Matter Extractor" at 400 / 300 / 200 / 300 dust and 180 s.
    - Selected, its text panel shows the first line cut with "...".
    - Under the mouse the whole description shows as a tooltip, inside the screen: "Draws matter out of a black hole ... It works only while its vessel is loaded: far from you a lit Relay aboard keeps it loaded."
  - JEI:
    - the Matter Extractor's recipe: the Replicator, 400 / 300 / 200 / 300 dust, 180 s, "Unlocked by: Dense Swarm", 4 Void Alloy;
    - Exotic Matter (row `n1130a-da-exotic-matter-name`): "JEI shows no recipe", which is right, since nothing makes it;
    - in the inventory, Exotic Matter shows its name and the mod's, and no other line, since it has no tooltip.
  - `bh5-catchup-on`: the config tooltip at Mods > Void Reclaimer > Config > Common settings > Vessel physics > "Catch up orbits".
    - Its title and 13 lines read whole when the row sits near the list's top.
    - Hovered mid-list at this GUI, it opens above the row and the screen's top cuts off its first two lines. Vanilla's tooltip placement for a widget flips a tall tooltip above the widget without keeping it on screen. This is NeoForge's config screen, not ours, and scrolling the row up reads the whole tooltip.
- **Not looked at:** `swarm-outline-schematic`. Its note says no text changed. Its outline needs a deployed Create schematic in the offhand, and no debug command sets one up.

## Ideas for the owner
- (n1130q-config-tooltip-length) **Config tooltips that fit a 720p screen, held by a test.** Six config tooltips run over 400 characters. `hiddenLayers`'s is 1016, about 30 lines, so at a 720p window (GUI scale 3) it never shows whole. Shorten the longest to what a player needs to choose, put the rest in the docs, and add a unit test that every config tooltip stays under a length that fits. Why: some of the config's help can't be read at that window size.
