## Black holes Phase 5, PR 13: a body in a ship a black hole pulls no longer lags its frame (L154) (2026-11-29)
- **What changed (a bug fix, known issue L154):** a ship's speed where a body is (`ShipMotion.speedAt`) is an average over the last 20 ticks, steadied against a client's jumpy poses; a ship a black hole pulls goes faster each tick, so that average ran behind it, by about 5 b/s at three edge radii, and a body flying in its frame drifted toward its far wall. `ShipFrame.speedAt(level, ship, at)` adds what the average lags by for a ship that falls (`ShipFrame.fallsWith`'s word, not one a Station Anchor holds still): the pull at the ship's middle a tick (`BlackHoleGravity.perTickAt`, the server's nearest black hole, as `BlackHolePull` pulls the ship; on a client the one it was told of, not the debug command's made-up one) times LAG over the window it averaged (`ShipMotion.window`, up to 20 ticks). The frame's speed (`ShipFrame.tick`), the speed a body let go of a hold keeps (`Drift.start`) and the speed a hold measures a body against (`Holds.relativeSpeed`) all read it, so the three agree. The pose history stays as it was; estimating the speed change from it was tried on paper and rejected: a client's poses jump by a server tick's travel, about ±9 b/s of noise.
- **Tests:** `ShipFrameTest.UNIT` . GameTest `BlackHoleBodyGameTests.aBodyInAFallingDecksFrameKeepsUpWithTheDeck` (batch `black_hole_frame_lag`): a 5 x 5 deck falls freely from three edge radii with a body held on it, its frame ticked each tick for 25 ticks; the frame's speed is then within 0.5 b/s of the deck's real velocity (Sable's), where the plain average is over 2 b/s off. RESULTS
- **Fault checks (`tools/fault.py`):** FAULTS
- **Review:** REVIEW
- Not seen in a client: CLIENT
- Removes `docs/known-issues/L154.md`.

## Decisions pending (for the owner)
- None.
