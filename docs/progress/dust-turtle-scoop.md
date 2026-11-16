## 2026-11-16: CC track, item 3: the Dust Collecting Turtle scoops 0.4
The owner answered the Running page's row `n1116d-numbers` ("How much does a scoop give and cost?", my default 0.2 dust and 1 fuel) with no box ticked and the note ".4 dust and 1 fuel". Read as a change: a scoop gives **0.4 dust** at full density, and the fuel stays **1**.

- **What changed:** the default of the config `dustCollectorTurtleScoop` goes from 0.2 to 0.4 (`Config`; the fuel's default was 1 already). A turtle's attack takes about 0.4 seconds, so a scoop at full density is now about a dust a second, as much as a body flying at 10 blocks a second, and twice what it was. A thinner cloud still gives less (the density times the config). A world that already has its own config file keeps the number written in it.
- **Docs:** `docs/CC_PERIPHERALS.md` (the Dust Collecting Turtle's entry). The lang tooltip's "Default: 0.4" is regenerated.
- **Test:** `CCDustCollectorTurtleGameTests.aScoopStartsAt04DustAndOneFuel` asks the config's defaults (0.4 and 1). The scoop tests that were there follow the config, so they needed no change.
- **A reading to check:** ".4 dust" could also mean 0.4 dust a second in all, but a scoop is the unit the row asked about, and the other numbers of the row (the fuel) are per scoop. If it was meant per second, a scoop of 0.16 would match: say so on the page.

## Known issues
- None new.

## Decisions pending (for the owner)
- None new. The reading above needs no answer unless the owner meant otherwise.

## Ideas for the owner
- None new.
