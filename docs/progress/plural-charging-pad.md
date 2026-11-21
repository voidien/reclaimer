## A Charging Pad says "1 drone" (2026-11-21, `plural-charging-pad`)
Player-read wording, part of the owner's "Start on polishing the content in the mod". A Charging Pad with one drone on it said "Charging Pad: 500 / 4000 FE, 1 drones charging, reach 16" to a right-click and "Charging 1 drones within 16 blocks" to Engineer's Goggles and Jade. Now both say "1 drone". Nothing is saved or sent differently.
- **`ChargingPadBlockEntity.stateLine` and `dronesLine`** build the two lines from plain numbers and choose the new `charging_pad.state_one` and `charging_pad.drones_one` keys for one drone. It is the pattern of `screen.void_reclaimer.respawn.distance_one` and `assembly.void_reclaimer.grid_one`. The singular lines read their values by position (`%1$s`, `%2$s`, `%4$s`), so both keys are given the same arguments as before.
- The lang file is generated: `ModLangProvider` and `en_us.json` carry the two new keys and nothing else changed in `runData`.
- **Tests:** `ChargingPadTextTest` (new, unit): the key and the arguments of each line for none, one and several drones. `TranslationKeysTest` checks the new keys are in the lang file.

Seen to fail (`tools/fault.py`, 2026-11-21): 3 of 3 caught. The right-click's one-drone choice turned off; the goggles' one-drone choice turned off; and the right-click line given one argument fewer. What no test sees: that `readout()` and `goggleLines()` pass the pad's own numbers to the two builders (one line each, read in review).

Not seen in a client: two lines of text, read through their keys and arguments in the unit test.
