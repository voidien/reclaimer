## A refused `matchVelocity()` keeps the match it had (2026-11-15, tests only)
- Closes the second half of a known issue of "CC item 2, PR H, first half" (2026-11-11): "nor for a refused `matchVelocity()` leaving a match that is past the picking range and inside the keeping one". The first half, a pilot taking the seat under `matchVelocity` telling nothing, is outdated: since 2026-11-12 every end is told, and `matchVelocity pilot` is already checked.
- `AeronauticsGameTests.aRefusedMatchVelocityKeepsTheMatchItHad` (aero suite, X 376,000, batch `helmMatchRange` of its own): with `ship.helmMatchRange` at 10, the script's ship matches a stone 7 blocks off; the stone is moved to 13 blocks off (past 10, inside the kept 15); `matchVelocity()` again answers false, and the command and its match stand, then and ten ticks on, with nothing told. The range is set back when the test ends.
- **Seen to fail:** 1 of 1 fault caught (`tools/fault.py`): `clearMatch()` in `scriptMatchVelocity`'s refusal fails it ("the stone 7.00 blocks off then 13.00", then the match and the command gone).
- Docs: `docs/design/ships-and-stations.md`, CC item 2 PR H, names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
