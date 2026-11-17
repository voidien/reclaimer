## 2026-11-16: the Shift check on a recipe with one price can fail now (test only)
A review of the held-Shift PR (`ae23f2fc3`), confirmed by a second reader, found that `ComponentGameTests.aHeldShiftPaysTheDustAloneAndKeepsTheComponents` could not fail in its last block: it asked `Replicator.queueDustAlone` for a one-price recipe with an empty inventory, and a Shift path that never takes items (`queueDustAlone` always calling `queue(player, id, false)`) gives the same `NOT_ENOUGH_ITEMS` as the right one.

- **The fix (test only; no game code changed):** after the refusal with no items, the player is given 3 iron ingots and an oak plank (what `items_too` in the test pack takes) beside 100 Metallic. `queueDustAlone` must now return `QUEUED`, the iron and the plank must be gone, and the Metallic must be 95 (the recipe's 5), then the job is cancelled.
- **Fault:** replacing `queueDustAlone`'s ternary with `queue(player, id, false)` leaves the iron and the plank in the inventory, so the test now fails. Run with `tools/fault.py "main aHeldShiftPays"`: caught, at the new check ("a Shift on a recipe with one price and its items"), with the refusal check before it still passing, which is the case the old test could not tell apart.
- **Client look:** none needed; no game code or player text changed.

### Ideas for the owner
- The client works out the Shift price with `ReplicatorPrices.dustAlone`, while the server uses `choose(recipe, dust, List.of())` and gets the dust-only price only through `choose`'s empty-inventory fallback. If that fallback changes, the two disagree. A shared helper that both call would keep them together.
- Shift means "queue many" on the Fabricator's queue and "pay dust alone" on the Replicator. A player who learns one meets the other; worth a look when the keys are next listed.

### Decisions pending (for the owner)
- None.
