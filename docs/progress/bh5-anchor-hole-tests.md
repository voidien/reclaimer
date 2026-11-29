## Black holes Phase 5, PR 3: the Anchor in a black hole's pull, pinned, and a price bench (2026-11-29)
- **What changed:** tests only. No test held an Anchor-held station in a real black hole's reach; these pin what the Anchor does there today, before Phase 5 changes anything. A new `gametest/AnchorBlackHoleGameTests`, its decks 5 edge radii out from the black hole nearest spawn, built with `AnchorHoldGameTests.withAnchoredDeck`.
- **Tests:** `aChargedAnchorHoldsItsStationInABlackHolesPull` (batch `anchor_black_hole`): charged, the Anchor holds its deck against the pull for 5 seconds, moving under a tenth of a block, and its reserve falls by more than its upkeep, the stops paid for each second (`AnchorHold.stopLines`). `anEmptyAnchorLetsABlackHolePullItsStationIn` (the same batch, the other side): empty, it holds nothing and the deck falls in, faster than a second of the pull where it is gives. Measured in the first run, round the medium black hole nearest spawn (edge 24): held at 4.9 r, the deck moved 0.0000 blocks in 100 ticks and spent 2,270 FE against an upkeep of 1,010 (254 FE a second for stops); empty, it fell 18.3 blocks closer in 3 seconds, at 14.7 b/s.
- **The bench:** `anAnchorInABlackHolesPullBench` (a bench, in no suite; `docs/debug-commands.md`): the deck at 3, 5, 10 and 20 edge radii, each held 2 s on a full reserve, logging its mass, the pull, the stops' FE a second beyond the upkeep and the physics steps a tick. Its first run, a 5 x 5 iron deck with an Anchor (mass 101), round the medium black hole nearest spawn (edge 24), at 2 physics steps a tick, the default upkeep of 10 FE a tick:

  | Out | Pull | Stops beyond the upkeep |
  |---|---|---|
  | 2.7 r (66 blocks) | 14.4 b/s² | 2,623 FE/s (131 FE/t) |
  | 4.9 r (118 blocks) | 4.5 b/s² | 249 FE/s (12.5 FE/t) |
  | 10 r (239 blocks) | 1.1 b/s² | 10 FE/s (0.5 FE/t) |
  | 20 r (480 blocks) | 0.27 b/s² | 0 |

  So the stops go as the pull squared (half the mass times a step's change of speed, squared, each step), not as the pull: 3 r costs 13 times the upkeep, 10 r a twentieth of it, for this deck; a station of 1,000 mass would pay ten times these. Catching the deck after its unheld second took most of a 100,000 FE reserve at 2.7 r (it fell at 14 b/s by then): an Anchor that runs dry near a black hole and is charged again pays for the fall it let happen. The plan's second run at `VR_SABLE_STEPS=4` was left out: no such switch exists (`ShipLayer.stepsPerTick` reads the steps Sable takes; its sub-level step count is Sable's own config).
- **Fault checks (`tools/fault.py`), 3 of 3 caught:** the Anchor's hold skipped in the ship layer (the charged test: its deck fell in past the edge and was gone before the 5 seconds were out); a reserve faked full, an empty Anchor holding and paying what it hasn't (the empty test: it held, 0.1 blocks in 3 seconds); the stops never taken from the reserve (the charged test: it spent only its upkeep).
- Not seen in a client: tests only.

## Decisions pending (for the owner)
- None.
