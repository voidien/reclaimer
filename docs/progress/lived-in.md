## 2026-12-25: a cabin someone lives in: table, stool, wall screen, clutter, plants, suits and posters (`lived-in`)
The owner's answers `n1225d-lived` (all six), `n1225d-lived-do` ("Stools sit, and a table shows an item you put on it"), `n1225d-clutter` ("Drifts slowly in place") and `n1225d-prices` ("The same as the pieces so far").

- **Table** (`table`): side by side they are one long table. Use an item on its top and one of it lies there; an empty hand takes it back; a broken table drops it. Sneak to set a block on it. A script reads what lies there (`getItem`).
- **Stool** (`stool`): sit on it, aboard a flying ship too. Create's own seat underneath, so being carried, a crash and getting up work as on any seat. No controls.
- **Wall Screen** (`wall_screen`): a Video Screen two sixteenths thick, on the same code. It joins its own kind up to 8 by 6, takes a Feed Card, and a CC program draws on it. With no camera on, it shows a calm picture (orbits, waves, stars, dawn, chart, or off) that an empty hand or a script (`setPicture`) changes for the whole screen.
  **What it cannot do:** none of the Holo Projector's modes. They are drawn by the projector in free space and did not come free. It shows a picture, a camera, or what a program draws.
- **Floating Clutter** (`floating_clutter`): a mug, a spanner, a notebook or a pouch drifting inside its own block; still where there is gravity. Nothing bumps into it, and nothing about it is saved or sent but which one it is. Drawn within 32 blocks, with its own line in `/vrclient framecost`.
- **Plant Tray** (`plant_tray`): four looks and a light of 10. **Suit Rack** (`suit_rack`): two blocks high. **Poster** (`poster`): eight pictures, on any face. Looks only.
- The pictures are drawn by `tools/art/pictures/make_pictures.py`, the models by the model kit. `tools/verify.sh` checks the pictures are what the script makes.
- Tests: TESTS_LINE
- Known limits, as vanilla's item frames and chests: an item on a table is in the chunk's save and the hand's in the player's, so a crash between the two saves can lose or double that one item.
Client look: CLIENT_LINE

## Decisions pending (for the owner)
- **Wall Screen's price** (default taken alone, `lived-in`): the Video Screen's (dust 30/20/10/20, two circuits, a glass, after Starship), as it does all that one does. Else a hull piece's few dust and a plate after First Structure, with no camera or program on it.
- **The prices of the rest** (default taken alone, `lived-in`): four for a plate and a few dust after First Structure, and a crafting recipe, as the hull pieces. The exact dusts are mine: table 4 metallic; stool 2 metallic, 1 silicate, 1 carbon; clutter 2 metallic, 1 carbon; plant tray 3 metallic, 1 ice, 1 carbon; suit rack 4 metallic, 3 carbon; poster 2 metallic, 2 carbon.
- **What the posters say** (default taken alone, `lived-in`): MIND THE GAP, HOLD ON, GROW GREEN, CHECK SEALS, QUIET and THIS WAY UP, and two with no words (a ringed planet, a comet). Signs only, no story and no names.
- **A table takes from hands only** (default taken alone, `lived-in`): no hopper, funnel or helper drone lays or takes an item. Else open it to them as a one-slot shelf.
- **The new names** (default taken alone, `lived-in`): Table, Stool, Wall Screen, Plant Tray, Floating Clutter, Suit Rack, Poster.
