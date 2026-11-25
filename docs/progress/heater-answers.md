## heater-answers: a Heater's fuel lasts 80 seconds, and a block in hand is set against it (2026-11-25)

Two of the owner's answers of 2026-11-24 evening on the Running Decisions page, both from the replay's fan line (findings 26 and 27 of `replay-1124-fan-line`).

- **`n1124f-heater-fuel-life`, "Build it: 80 seconds a piece".** `heater.fuelTicks` is 1,600 by default (it was 800). A trip to the Carbon cloud is three and a half minutes each way, and 40 seconds a flake burnt a stack while the player set the rig up. An install that already has a config file keeps its 800 until the line is changed or the file deleted (NeoForge never rewrites a set value), and the log warns of it (`ConfigStale`).
- **`n1124f-heater-place-against`, "a plain use with a block in hand sets the block; an empty hand shows the status".** `HeaterBlock.useWithoutItem` passes when the main hand holds a block item, so the item's own use sets it against the Heater. Fuel in hand still goes in first (`useItemOn`), and an empty hand or a plain item reads the Heater as before. Shift is the down thruster in flight, so a flying player had no sneaking use to fall back on.
- Tests: `HeaterGameTests.aBlockInHandIsSetAgainstAHeater` (an empty hand sets nothing, fuel goes in, a stone is set and taken from the hand). `HeaterRulesTest` runs on 1,600.

Seen to fail: with the pass taken out (`instanceof BlockItem && pos == null`), `aBlockInHandIsSetAgainstAHeater` fails with "a stone in hand was not set against the Heater".
