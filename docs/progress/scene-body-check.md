## Debug: scene orbit aboard says which body it stood (2026-12-10, `scene-body-check`)
- `scene orbit aboard`'s chat now starts with "Standing aboard: " and `body get`'s own line (size class, mass of budget, inventory slots, top speed), held or not, so a hold that fails for the body worn (the test world's scale-1.2 body) is explained by the first line rather than a second run. `ModCommands.bodyLine(player)` is `body get`'s first line, now shared; `body get` says the same as before. `docs/debug-commands.md`'s scenes line says so.
- GameTest `SceneBodyCheckGameTests.theAboardSceneSaysFirstWhichBodyItStood` (main suite, `debug/`): `OrbitScene.standAboard` on a plain deck with no field (the hold fails, the player goes back to the view) says first exactly "Standing aboard: " and `body get`'s first line for that player.
- Fault check (in the ship's hold, `--faults`): the line dropped from the scene, mass and budget swapped in the shared line (the scene and `body get` would still agree, so this one shows whether the test reads the scene apart from the command).
- Closes: n1201d-scene-body-check
- Not seen in a client: a debug chat line made of `body get`'s existing lang line; the test reads it as sent.

## Decisions pending (for the owner)
- (Decided alone: wording.) The line reads "Standing aboard: " and then `body get`'s line, in grey, said first whether the hold takes or not; only `aboard` says it (`shell` parks a Mech shell, whose body the scene picks).
