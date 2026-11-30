## Black holes: a body held to the world's blocks on a vessel's deck counts as aboard it (2026-11-30)
- **What changed:** the owner's answer `n1129l-away-world-held-deck` ("Count it, in a small PR"). A body held in the world's own frame that stands on a vessel's deck, and so rides it (`Holds.rideDeck`), now counts as aboard that vessel wherever the game asks who is aboard: `BlackHoleShips.vesselOf`, its private `aboard(level, entity, ship)` and `crewOf` all go through one new helper, `Holds.vesselOf(entity)` (the frame's ship, or for a world hold the deck it stands on, `Hold.deck`, which is not saved: a body loaded onto a deck counts from its first move on it). So a black hole's edge takes it with the vessel and its own crossing no longer decides for it, the black hole's pull leaves it to the vessel, the crew-away ledger writes the vessel down when it logs out there, a Helm's computer hears a hole it finds, and jump marks count it. Off the deck (falling, jumping, on the world's own floor) it is aboard none, as before.
- **Tests:** GameTest `HeldWorldGameTests.aBodyHeldToTheWorldOnADeckIsAboardItsVessel` (a pig held in the world's frame two blocks over a deck is aboard none while it falls, and aboard the deck's vessel once it stands on it).
- **Fault checks (`tools/fault.py`):** FAULTS_RESULT
- **Design doc:** `docs/design/plans.md`, the crew away: who counts as aboard.
- Not seen in a client: no text or drawing changed.

## Decisions pending (for the owner)
- None.
