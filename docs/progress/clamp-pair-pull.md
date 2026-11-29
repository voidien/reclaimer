## clamp-pair-pull: fix: a Mag Clamp facing a ship whose own clamp holds its ship pulls nothing and pays nothing (2026-11-29)
The known-issues sweep (the owner, 2026-11-28). Known issue L116 named "two clamps on one pair" as untested. The held-aboard skip (`MagClampPull.heldAboard`) has a test for two clamps of one ship (`aSecondClampLeavesAShipItsOwnShipHoldsAlone`, 2026-11-27), but nothing had tried the pair the other way round, and a probe found it a bug.

- **Found (a probe, not kept):** ship B's clamp holds ship A. A's clamp faces B with one empty cell between them. A's clamp still pulled B against B's own lock and paid for it: 200 FE in its first 20 ticks, 3,800 of 4,000 left. It would have gone on paying until the stall rule stopped it 100 ticks in. `heldAboard` only asked about the clamps aboard the clamp's own ship.
- **Fix:** `MagClampBlockEntity.reachOut` asks `heldAboard` both ways: whether a clamp of this ship holds the other ship, or a clamp of the other ship holds this one. Either way the pair is held already, so there is nothing to pull: the clamp says there is nothing there and keeps its energy, as a second clamp of the holding ship does.
- **Test:** `MagClampGameTests.aClampLeavesAShipWhoseOwnClampHoldsItsShipAlone`, at `AREA` + (40, 0, 60) in batch `mag_clamp`, inside the batch's ship clean-up. B's clamp locks A, then A's clamp is filled and turned on. 20 ticks later A's clamp says `NOTHING_THERE`, is neither pulling nor locked, still has all its energy, and B's clamp still holds.
- **L116** is narrowed: two clamps on one pair are tested both ways now. Still left: a Helm with working thrusters against a pull, an Anchor-held station's pull, a sleeping target, and the reach line through rock. A second clamp whose face touches the held ship still locks (`lock()` reads no `heldAboard`, so the pair gets a second joint). That case is untested, and is listed there.
- **Game code** (one line in `reachOut`). It is the 10th game-code merge since the last full CI (`7649b53ea`), so a full CI falls due after it.

Faults caught: 2 of 2. With the new half of the check taken out, A's clamp was `PULLING` with 3,800 of 4,000 FE left. With it asking whether the other ship holds itself, the result was the same. The class's other tests pass beside it.

## Decisions pending (for the owner)
- None.
