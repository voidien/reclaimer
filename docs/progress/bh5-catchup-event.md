## Black holes Phase 5: the orbit catch-up's event (2026-11-29)
- **What changed:** `api.event.ShipCaughtUpEvent`, cancellable, posted by `ShipCatchUp` just before it moves a vessel on along its orbit: once every rule lets the vessel go and its landing has loaded, so a cancel is the last word. It carries where the vessel's middle woke, where it goes and the seconds caught up. Cancelled, the vessel stays where it woke, for `ShipCatchUpRules.Reason.CANCELLED` (its why names the event). This is the owner's answer to `n1129l-wake-event` (2026-11-29: a cancellable event before the move). It is built on its own, as the first piece before the edge PR; the switch `ships.catchUpOrbits` stays off.
  - `docs/design/extension-points.md`: the event's row.
  - `TestEventListeners`: a vessel named `vr_test_refuse_catch_up` is cancelled, and every catch-up heard is recorded (`CAUGHT_UP`).
- **Tests:** `BlackHoleCatchUpGameTests.anAddonCancelsACatchUpAndTheDeckStaysWhereItWoke` (the deck is not moved, stays for CANCELLED, heard once); the circle tests (`aDeckOnACircleCatchesUpAlongIt`, `aCatchUpGoesNoFurtherThanItsMostTicks`) now need the event heard once, for the seconds they catch up.
- **Fault checks (`tools/fault.py`):** 2 of 2 caught, the baseline (all of `BlackHoleCatchUpGameTests`) green: the cancel ignored (the cancelled deck "was moved on", 173 blocks) and the event never posted (3 tests: the circle tests heard nothing, and the cancel test's deck moved on).
- **Not seen in a client:** nothing a player sees changes.

## Decisions pending (for the owner)
- None (the owner answered the event's row).
