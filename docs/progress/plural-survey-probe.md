## The Survey Probe says "one black hole" (2026-11-21, `plural-survey-probe`)
Player-read wording, part of the owner's "Start on polishing the content in the mod". A probe that found a single black hole told its owner "The Survey Probe felt 1 black holes within 10000 blocks. They are marked." Now it says "The Survey Probe felt one black hole within 10000 blocks. It is marked." Nothing is saved or sent differently, and which black holes are found does not change.
- **`SurveyProbes.told(holes, range)`** builds the line the owner reads: `survey_probe.none` for none, the new `survey_probe.some_one` for one and `survey_probe.some` for more. It is the same pattern as `screen.void_reclaimer.respawn.distance_one` and `assembly.void_reclaimer.grid_one`; the singular line reads the range as `%2$s` and leaves the count out, so both are given `(holes, range)`.
- **`docs/design/plans.md`** quotes the line and now says the singular too. The lang file is generated: `ModLangProvider` and `en_us.json` carry the one new key (`runData`'s only change).
- **Tests:** `SurveyProbesTest` (new, unit): which key and which arguments the line has for none, one, two and twelve. `TranslationKeysTest` checks the new key is in the lang file.

Seen to fail (`tools/fault.py`, 2026-11-21): 3 of 3 caught. The one-hole choice turned off (a probe that felt one says the plural line); the none case lost (zero reads as the plural line); and the count dropped from the arguments (the plural line would show the range as the count). What no test sees: that `onProbeLanded` passes `within.size()` to `told` (one line, read in review); `SurveyProbeGameTests` find the black holes but have no player to read the line.

Not seen in a client: a chat line, read through its key and arguments in the unit test.
