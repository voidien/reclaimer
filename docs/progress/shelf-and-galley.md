## 2026-12-25: a Parts Shelf holds items and a Galley Counter has a crafting grid (`shelf-and-galley`)
The owner's Build it of 2026-12-25 on both.
- **Parts Shelf:** each block holds one row of nine stacks behind its look, and is storage in everything the Medicine Cabinet is: the chest screen, hoppers and pipes, a comparator, CC's inventory functions, a Fabricator, a Create contraption, a vessel or a station and back. Shelves side by side still look like one long shelf, each with its own row. One set down while it was a look works as it stands.
- **Galley Counter:** a right-click opens the game's own crafting grid, also aboard a vessel under way. It keeps nothing: what is left on the grid comes back when it closes, when the player leaves its reach and when it is broken. To a player who logs out it comes back too, where a crafting table drops it on the floor (`hull/GalleyMenu`).
- Create's wrench turns a Parts Shelf and does not open it. It turned a Galley Counter before and still does.
- The handbook said a Cargo Crate holds one row; it says three now.
- No far screen for either: a computer reads the shelf, and the counter has nothing to read. The counter has no block entity, so no peripheral.
- Tests: `StowageGameTests` (the shelf joins its two tests, and `aPartsShelfFromWhenItWasALookHoldsItems`), `GalleyGameTests`, `RemovalPathsGameTests.aPartsShelfKeepsEveryItemOnceThroughEveryRemoval`, a holder in `StationGameTests`, both in `HullDetailGameTests.aWrenchTurnsAPieceThatAnswersAClick`.
- Seen to fail: 9 of 9 faults caught (`tools/fault.py`), each for its own reason: no hopper, no Fabricator, not on a contraption, nothing dropped, two rows, the vanilla crafting table check, no check at all, nothing given back at log-out, nothing given back at closing.
- Client look: the shelf's screen, two shelves side by side, the counter's grid and a recipe on it, both aboard a vessel (the grid stays open at 0.5 blocks a second), and the tooltips and Replicator lines at GUI scale 2 (`shelf-*.png`). Not seen: items coming back at log-out (a GameTest covers it).
- Old wording: none.
- Closes: n1225x-idea-parts-shelf, n1225x-idea-galley
