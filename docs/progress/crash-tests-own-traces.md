## 2026-12-23: four restart tests read what the game saved (`crash-tests-own-traces`)
- The Lifter's crash tests asked for their area right on the chest. `TestAreas.inLoadedArea` clears that area first, so the second half wiped the chest it then looked for: `aLiftCutInTwoNeverHappened`, `aSetDownOutlivesACrash` and `aSavedSetDownOutlivesACrash` could not pass, and the ones that expect an empty world proved nothing about it. They ask for it 40 blocks up now, as the Runner's do.
- `aRelayListOutlivesARestart`: the relay stops running once it is on the list. In the batch, beside slower tests, it ran out before the server stopped.
- `aWokenWreckOutlivesARestart`: looks only for its own wreck. The lights' test wakes another in the same level.
- `aWokenWrecksLightsOutliveARestart`: a light taken down left glass in its place, where none would be hung again whatever was saved. It passed with the saved mark taken out of the code. The place is left empty now.
- Tests only; the mod is unchanged.
- Results on the joined second stack: 27 of 31 restart tests green at first and all of them with these; 17 of 17 faults caught, one of them only since the lights' test was mended.
- Not seen in a client: tests only.
- Known issues: none.
