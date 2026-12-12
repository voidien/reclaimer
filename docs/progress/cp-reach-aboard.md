## UI: the Control Panel counts the vessel you stand on as in reach (2026-12-11, cp-reach-aboard)

From the owner's Build it to idea `n1211w-idea-cp-reach-aboard`: in the orbit scene the Control tab listed the vessel's own Helm, one block away, as "Helm, 1 blocks: out of reach", as a row's reach was only the relay signal from the body.

- A block of the ship the body is aboard (on it, held in it, or on a loose rock it holds: `Grids.of` gives a ship; a world station beside the body is no ship) is in reach without the network. Server side: `ControlRows` marks the own grid's rows so (`FarScreenRow.aboard`: `ready` at 100%; a `not_loaded` row stays so), `ControlReach`'s last gate passes it without reading the network (`ControlReach.aboard`, found by the listed gate), and a far open of a grid row passes its reach gate the same way (`FarMenus.attempt`). Both gate lists' words say so. No payload, saved-data or API change.
- A row one block away says "1 block" (new key `screen.void_reclaimer.far_screens.block`); every other count keeps "blocks".
- `FarScreensGameTests.debugFarWalksEachGateAndOpensARowFromAfar` reads the reach gate's words from `FarMenus.GATES` (they changed).
- Docs: `docs/design/ui.md` (writes from afar), `control/CLAUDE.md`.
- Tests: `FarRowTextTest.aBlockOfTheShipTheBodyIsAboardIsInReachAtOneBlock` (the words, the singular, the aboard row); `ControlReachGameTests.aGridBlockIsReachedAndOneSwappedHiddenOrAddedIsNot` now has the held player's grid chest reached with no relay and its Control row `ready` at 1.0 (it asserted the old refusal); `FarOpenGridGameTests` now opens the deck's generator with no relay. The not-aboard refusal stays covered by `ControlWriteGameTests` (a world station's chest with no relay).
- Faults (`tools/fault.py`, 4 of 4 caught, run in the ship's own hold, `tools/ship.sh --faults`, which stops the ship on a fault not caught): the aboard pass in `ControlReach.reaches` off, the aboard row in `ControlRows.section` off, the aboard check in `FarMenus.attempt` off, and the singular in `FarRowText.place` off.
- Not seen in a client: the heavy queue was full under the session's deadline; the words are held by `FarRowTextTest` and the rule by the two GameTests. A look at the orbit scene's Control tab belongs in the next client batch.

## Decisions pending (for the owner)
- `n1211w-da-aboard-full-signal` (decided alone, yours to undo): a row aboard shows "100%", not its relay signal or a new word such as "aboard": the body is on the block, and the tab already reads a percentage as "in reach". Undo: a new status word.
- `n1211w-da-aboard-scope` (decided alone, yours to undo): "aboard" is every row of the own grid's section when that grid is a ship (its held rocks and clamped ships too, which are joined to it), and never a world station's grid (the body is only beside it). Far opens of a grid row follow the same rule, so a lit row never refuses.
- `n1211w-da-one-block` (decided alone, yours to undo): the singular is by the rounded count, so 0.6 blocks reads "1 block" and 0 reads "0 blocks".
