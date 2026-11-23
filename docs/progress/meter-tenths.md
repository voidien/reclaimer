## The dust meter shows tenths under 1, so it agrees with First Dust (2026-11-23, meter-tenths)
**Asked by:** the owner's Build it on the Running page, 2026-11-22, row `n1121b-meter-tenths` (its line leaves `docs/approved-ideas.md`).

**Built:** First Dust is granted as soon as any dust is held, while the meter showed whole dust and still read 0, so the objective said gathered and the meter said none. The number beside each dust bar now shows tenths under 1 ("0.1" to "0.9") and whole dust from 1 on, as before. The least trace reads 0.1, never 0.0. The inventory screen's rows share the meter's code and show the same. The meter wakes from its dimmed state when a tenth changes under 1, as it does for a whole number above (`client/hud/DustMeterAmount`).

**Defaults taken alone (on the Running page, `n1123a-meter-tenths-choices`):**
- Tenths only under 1; from 1 on the meter stays whole, so the column is no wider in normal play.
- A trace under 0.1 reads 0.1 (rounded up), everything else rounds down.
- The Replicator's prices and its "Needs N more" line are not changed.

**Tests:** `DustMeterAmountTest` (3: the texts, whole dust from 1, and the wake step changing exactly when the text does). A client look only, so no GameTest. Not yet seen in a client: the playtest of 2026-11-23 starts with dust well above 1.

Seen to fail: two faults, two caught (a trace reading 0.0; the wake step counting whole dust only).
