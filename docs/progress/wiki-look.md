## Docs: the Handbook and the CC wiki look like the mod (wiki-look, 2026-12-26)
The owner asked for better formatting, "more void reclaimer".
- **What changed:** both pages take the game's own screen colours, thin panels with brass studs and item wells (`tools/wiki_look.py`, shared). The Handbook opens on a voxel asteroid with the mod's items adrift round it; its entries are cards, dust prices carry each dust's colour, and the milestones are one chain with a picture beside each thing they open. The CC wiki opens on a computer running a ship script, and its Lua is coloured as CC's editor does.
- **Search** now hides the sections with no match, and says so when nothing matches. The contents menu marks the section on screen.
- The CC wiki no longer shows players the two notes written for whoever edits `docs/CC_PERIPHERALS.md`.

Tests: `tools/test_wiki_look.py` (nine): the colours are `Kit.java`'s and the dust kinds', the first script calls only functions the Helm has, coloured code keeps its text.

Not seen in a client: web pages only, looked at in a browser at 1200 and 500 pixels wide.

## Ideas for the owner
- (n1226w-i-wiki-block-pictures) **Real pictures of blocks in the Handbook:** a block with its own model shows a crop of its flat texture, which looks like scraps. The client could draw each block as it looks in a slot, once, for the page.
