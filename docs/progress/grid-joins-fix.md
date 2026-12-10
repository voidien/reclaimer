## Control Panel: grid joins take the chain's frogports, and a broken join costs only itself (2026-12-10, `grid-joins-fix`)
- Bug fixes from the review of grid-gap-joins (plan PR 56), its SHOULDs 1, 2 and 4:
  - `compat/create/ChainConveyorJoin` also names the frogports on a chain (the keys of Create's public `loopPorts` and `travelPorts`, each the port's place relative to the conveyor, as Create's frogport target stores it: checked with `javap -c`). Packages get on and off a chain only at its frogports, so a real package line's far chest (beside its frogport, not the conveyor) was never listed.
  - `control/GridJoins.of` calls each registered join under a catch (a join that throws joins nothing and is logged once, as `api/CarriedEntities` does), skips null places and copies each place (`immutable`), so an addon's join can no longer stop the census on the server tick (held asks are answered in `AskControlRowsPayload.onServerTick`).
  - `debug grid`'s walk line says "carriers and joined places walked past them", and `docs/debug-commands.md` no longer says the walk runs only when the fill met its limit.
- Tests (aero): `GridJoinGameTests.aChainsFrogportJoinsTheChestBesideIt` (a frogport put on the far conveyor's loop, a chest beside the port only) and `aBrokenJoinCostsOnlyItself` (the GameTest pack's barrel join made to throw for one barrel and to name a null for another: the census goes on, the other place is followed). `GridGameTests`' walk-line check takes the new words.
- Fault checks (`tools/fault.py`): see the PR body.
- Not seen in a client: no text a player reads (the debug line only).

## Decisions pending (for the owner)
- None.
