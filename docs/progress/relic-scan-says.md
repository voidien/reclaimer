## 2026-12-21: A Relic Scanner says when a ping found nothing, or must wait (`relic-scan-says`)

Found by reading the code in the known-issues sweep.

- A ping costs 40 energy and starts a 60 second wait. With no wreck in reach it showed no mark and said nothing, and a press during the wait did nothing at all, so the scanner read as broken.
- It now says "The ping found no wreck within 12000 blocks", or "Relic Scanner: ready again in 43 s". A ping that marks wrecks says nothing more, and without a scanner the key is silent, as before.
- What a ping costs, its reach and its wait are as before.
- Tests: `RelicScannerGameTests.aPingIsDear` reads the line of each press; the new `aPingThatFindsNothingSaysSo` pings from a level with no wrecks (Ruined Earth has its own).
- A row on the Running page (decided alone, yours to undo): `n1221n-da-relic-scan-says`.

Not seen in a client: the tests read both lines; they show on the action bar, where the scanner's power line already does.
