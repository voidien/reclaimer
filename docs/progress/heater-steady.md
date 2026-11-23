## A Heater on too little power holds steady and says what it needs (2026-11-23, heater-steady)

Built from the owner's answer of 2026-11-23 on the Running row `n1123f-heater-steady-choices`: "It stays Kindled or cold until it gets its 40 FE a tick, and its goggles say 'needs 40 FE a tick, gets 10'". The playtest had found a Heater on one Solar Panel flipping between Seething and cold five times a second (`playtest-truss`).

**What changed:**
- **The rule (`HeaterRules.step`).** A superheated tick takes `heater.fePerTick` (40) Forge Energy, as before. Power that is too little for a tick is now used up and superheats nothing. Kept, one panel's 10 FE a tick added up to 40 every fourth tick, which was the flicker. A Heater fed less than it needs now stays Kindled on its fuel, or cold, for as long as that lasts; on its full 40 it superheats every tick, and what is over is kept in the buffer as before. A buffer filled at once (a battery, a cable) still superheats until it is spent.
- **The goggles (and Jade).** The Heater counts what it took a tick over the last second. When that is more than nothing and less than it needs, a red line follows its power line: "Needs 40 FE a tick, gets 10". A Heater on fuel alone, and one with enough, show no such line. The number goes to the client in the block's update tag; it is not saved.
- **The config's comment** on `heater.fePerTick` says that too little power is used up for nothing.

**The small choices, taken alone** (they go on the Running page as one row, `n1123i-heater-steady-choices`):
- Too little power is **used up**, not kept: a Heater on one panel no longer fills its 8,000 FE buffer. Keeping it would bring the flicker back as soon as 40 had gathered, or call for the reserve rule the owner did not pick.
- "Gets" is what the Heater **took** over the last 20 ticks, a whole number; it shows only on the goggles and Jade, not in the right-click line or the peripheral.
- The line is red and shows whatever the fuel is doing: a Kindled Heater on one panel says it too.
- It also shows while a filled buffer is still superheating on too little power: there it says the buffer is running down.
- **The rule has an edge:** 38 of 40 FE a tick gives no superheat at all, where it gave 19 ticks in 20 before. That is the answer as given ("until it gets its 40 FE a tick"); the red line says how much is missing. Rain in deep space (`n1123h-space-rain-sun`) now turns a Heater on exactly four panels cold for as long as it rains.

**Tests:** `HeaterRulesTest` (too little power never superheats and is used up over 200 ticks; enough superheats every tick and keeps the rest; a full buffer given at once superheats; what "short of power" means), and the GameTest `HeaterGameTests.aHeaterOnTooLittlePowerHoldsSteadyAndSaysWhatItNeeds`: 10 FE a tick for 60 ticks never superheats, keeps nothing, the goggles say "Needs 40 FE a tick, gets 10" and the update tag carries 10; then 40 FE a tick superheats every tick and the line is gone. The older Heater, Basin rig, goggles and display tests pass unchanged (24 in the run).

**Fault checks** (`tools/fault.py`, four, each caught and read):
- The too-little power kept, as before (`HeaterRules.step`): the GameTest failed with "on a quarter of its power it superheated for 14 of 60 ticks".
- The same fault against the unit tests: `nothingToBurnIsCold` saw 39 FE kept and `tooLittlePowerNeverSuperheatsAndIsUsedUp` saw 10 kept at tick 0.
- The goggles' line broken in `HeaterBlockEntity`: "the goggles do not say what it needs".
- "Short of power" made wrong in `HeaterRules`, so a Heater with enough still counts as short: "a superheated Heater still says it needs power".

**Seen in the client** (the test arena, Engineer's Goggles on, two looks):
- **One Solar Panel:** cold in every sample, "Energy: 9 / 8,000 FE", and in red "Needs 40 FE a tick, gets 9". (That panel read 9 there, not 10: the light at its spot. Not looked into.)
- **Four panels** (east, west, top, south; clear weather): 38 FE a tick, two of them reading 9. Cold in every sample, "Needs 40 FE a tick, gets 38". Before this change those 38 would have superheated 19 ticks in 20. One under the Heater is in its shade and gives nothing.
- **A fifth panel**, touching one of the four (panels share): Seething, and the buffer grew by about 7 FE a tick, to some 700 in five seconds.
- **Then `/weather rain`:** the five gave 38. The Heater went on superheating from its buffer (689, 633, 573 FE over three samples) with the red line showing, "Needs 40 FE a tick, gets 38", which here says the buffer is running down.

**Known issue:** A Heater given its power in bursts that average under 40 FE a tick (100 FE every fourth tick, say) still superheats for the ticks a burst covers, so it can flicker; a steady source such as Solar Panels cannot. No such source is known in the pack.

- Closes: n1123e-heater-steady

## Ideas for the owner
- (n1123i-heater-income-cc) **Let a computer read what the Heater gets.** `getIncome()` on the Heater's peripheral, beside `getEnergy()`, so a script can tell "short of power" from "cold". One method and a line in its test.
