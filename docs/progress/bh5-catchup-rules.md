## Black holes Phase 5: the orbit catch-up's verdict (2026-11-29)
- **What changed:** the fourth pure piece of the catch-up, after the owner answered every `n1129k-wake-*` row. `ship/motion/ShipCatchUpRules` decides whether a vessel that was unloaded catches up when it wakes, and how far. Nothing calls it yet: the wake is next.
  - **`seconds(awayTicks, capTicks)`:** its whole ticks away, up to the cap; the rest is forgotten (n1129k-wake-cap-rest; the cap a config number, one in-game day by default, n1129k-wake-cap-number). It is -1 with no stamp, or with a cap of 0, which is off.
  - **`verdict(...)`:** go along its path (`OrbitPath.walk`), or stay where it woke for a reason. The reasons come in order:
    - the row's own: no stamp, no time away, switched off, woke away from its row, its resume cancelled;
    - the live ones: the test attractor, an Anchor holding it (n1129k-wake-anchor-short: it stays, as held), joined to another vessel;
    - where it is: no black hole, outside the reach (n1129k-wake-drifters);
    - dust on the way: 32 looks over the path up to its fate and one lap at most, only while cloud drag is on (n1129j-catchup-dust);
    - a plan that is not finite.
  - `ShipCatchUpRules.Reason` is a new fixed set (`extension-points.md`). Its last three reasons (not ready, buried, spared) are the wake's.
- **Tests:** `ShipCatchUpRulesTest` (unit):
  - the seconds at no stamp, a cap of 0, none away, under, at and past the cap;
  - each gate stopping it for its own reason, in order, and going with every gate open;
  - a held station staying where an unheld deck at rest is lost;
  - dust freezing it on the far arc and on a tail, but not past an edge crossing nor with drag off;
  - dust asked exactly 32 times over one lap at most.
  
  `ShipCatchUpRulesTest` 5 of 5, `ExtensionPointsListedTest` 5 of 5.
- **Fault checks (`tools/fault.py`):** 4 of 4 caught, each by a readable failure: the Anchor's flag inverted (a held station went, every other stayed as held); dust looked for past the fate (the dust after a crossing froze it); the seconds left in ticks (600 for 30); the cap read as no catch-up (ten days away gave none).

## Decisions pending (for the owner)
- None: every rule here is one of the owner's answers. The LAN guests' ledger (n1129k-wake-lan-guests, "Build the ledger now") is its own saved-data PR, next.
