## 2026-12-21: A Spire's charge says why it stands still (`spire-stalled-charge`)

Found by reading the code in the known-issues sweep.

- A Terraforming Spire whose shaft slowed or stopped during the charge kept saying "Charging for a Genesis Pulse: 40%" on the goggles, with no reason for the number standing still. It now says "Charge stopped at 40%: the shaft is too slow", in gold.
- Using a Spire that was only charging said "A Genesis Pulse is already sweeping out from this Spire." It now says how far the charge is, that the slow shaft holds it, or that it waits for another Spire's pulse.
- `Start.BUSY` and the CC peripheral's answers are as before.
- Tests: `SpireCostGameTests.theChargeNeedsRotationAndPaysWhenItEnds` reads both lines with the shaft turning and still; the two-tower test reads them while the charge waits.
- A row on the Running page (decided alone, yours to undo): `n1221l-da-spire-stalled-charge`.

Not seen in a client: the tests read the lines' keys and numbers; both show where the Spire's other lines already do.
