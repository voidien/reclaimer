## Debug: `debug screen NAME [pos]`, the working twin of `/vrphoto screen` (i072, 2026-11-13)
`/vrphoto screen` opens a picture of one of our screens on made-up numbers, built on the client with a container id the server never hands out, so none of its buttons or slots do anything. `debug screen` (`debug/DebugMenus`) is the server's version, the owner's choice of 2026-11-12: it places the real block (in air only: three blocks along the player's gaze, or at `<pos>`), fills it with made-up contents and opens its real menu, so every button, slot and order works as it does for a player. The block stays until it is broken. First slice, the blocks whose menu reads only its own block entity:

- `fabricator`: a queue as long as the config gives (to the nine cells the screen draws), the front job 60% done, five stacks in the output, an iron pickaxe laid out on the Grid and a full Forge Energy buffer, so its jobs really run. The jobs go in as a save would hand them over (the block entity has no way in for a job from outside its package, and a save is how every job arrives after a restart).
- `gravity_generator` (a box field at the largest size, push strength full) and `gravity_sphere` (a sphere pulling to itself), and `artificial_mass` (65%): left with no energy, so a field never moves the tester out of the menu's reach; `debug charge` switches them on.
- With no name it lists them; a taken place places nothing and says so (it never builds over a block); an unknown name lists the names.

Test: `DebugMenusGameTests.debugScreenPlacesTheRealBlockAndOpensItsRealMenu` (batch `debug_screen`): every name opens a menu with an id from 1 to 100 that is still valid on its own block, at the place given; the Fabricator holds the made-up queue, output, Grid and energy, and a shift-click on its screen's output slot empties the real output into the player's inventory; the gravity blocks have no energy; a taken place keeps its stone; an unknown name opens nothing. Docs: `docs/debug-commands.md` (a `debug screen` row, and the `/vrphoto screen` row points at it), `docs/approved-ideas.md` (the i072 line says what is built and what is left).

**Seen to fail** (`tools/fault.py`, 7 of 7 caught): building over a taken place, not opening the menu, no energy for the Fabricator, an empty queue, an empty output, no fill at all, and energy in a gravity block.

Left of i072 (not built): the screens that read a station, a seat or a shell (Station Core, Anchor, Monolith, Shell Picker) and the Probe Launcher, which need that scene built first; the Backup Core's screen has no menu at all.

## Decisions pending (for the owner)
- `debug screen` leaves the block it placed where it stands (default taken alone: break it by hand, as `setblock` would leave it; a `debug screen clear` or a block that removes itself on close are the alternatives).
- The three gravity entries are left with no energy so their fields never push the tester out of the menu (default taken alone: `debug charge` switches them on, so the screen's picture differs from `/vrphoto screen`'s lit generator).
