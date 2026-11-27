## photo-scale-says-got: /vrphoto scale says the GUI scale the game took (2026-11-27)

From the known-issues sweep of 2026-11-27. A debug command only. `/vrphoto scale 4` (and `quick.sh scale 4`) did nothing at 1280 x 720 and said nothing: the game takes the biggest scale at which the GUI is still 320 by 240, which is 3 there. Now the command says in chat and the log what the game took once the window has resized: `GUI scale 3`, `GUI scale auto: 3 at 1280 x 720`, or `GUI scale 3, not the 4 asked for: 1280 x 720 fits no more than 3`.

- `client/camera/PhotoState.scaleWords` (pure); `client/camera/PhotoScript` says it.
- Test: `PhotoStateTest.theScaleCommandSaysTheScaleTheGameTook`.
- Docs: `docs/debug-commands.md`; the known-issues line keeps only what is left (JEI's item list stays where it was until the screen reopens).

Faults caught: 1 of 1 (the words never name the scale asked for: "expected: <GUI scale 3, not the 4 asked for: 1280 x 720 fits no more than 3> but was: <GUI scale 3>").

Client look: in the test client at 1280 x 720, `quick.sh scale 4`, `0`, `2` and `3` logged "Photo: GUI scale 3, not the 4 asked for: 1280 x 720 fits no more than 3", "GUI scale auto: 3 at 1280 x 720", "GUI scale 2" and "GUI scale 3".

Known issues: none new.
