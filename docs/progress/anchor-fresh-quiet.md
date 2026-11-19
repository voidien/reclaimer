## 2026-11-18: a new Station Anchor does not say it ran out
A known issue from the Station Anchor showcase exhibit (2026-11-12, `docs/known-issues.md`): an Anchor assembled with no charge counted as run out, so building the exhibit, or any new Anchor in survival, sent its owner the "Anchor reserve empty" toast once.

- `station/StationAnchorBlockEntity.warn`: running out is now a reserve seen to fall to nothing. A new field `hadCharge` (not saved) remembers whether the reserve held any charge at the last look, and the empty toast and `told_empty` need it. An Anchor that never had charge drifts and shows "Drifting: reserve empty" on its goggles and screen as before, without a toast; one loaded empty says nothing either. The low warning and the trickle rule (a reserve that keeps running out says so once) are unchanged. The misplaced javadoc over the two flags is back on them.
- GameTest `AnchorHoldGameTests.aNewAnchorDoesNotSayItRanOutUntilItHasHadCharge` (batch `anchor_fresh_quiet`): a new Anchor's saved `told_empty` stays false; given five ticks of upkeep, it runs out and the flag is set.
- `docs/design/ships-and-stations.md` (A2, the warnings) says so; the known-issues line is gone.

Not seen in a client: no new text; one toast fewer.

**Decisions pending (for the owner):**
- `n1118e-anchor-fresh`: a new Anchor with no charge says nothing (kept), or says once that it needs charge to hold its station (a toast of its own). I took the quiet one: the goggles and screen already say "Drifting: reserve empty", and building the showcase or any new station sent a warning about something that had not happened.
