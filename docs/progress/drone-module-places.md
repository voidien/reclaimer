## 2026-12-22: Bodies, the Drone's utility module and its claw's second tool are drawn (`drone-module-places`)
- Neither look of the Drone had a place for them, so a fitted utility module or second tool worked but was not seen. The utility module now stands on the empty shelf at the back of the frame, at 0.6 of its own size: the rings that turn over it leave about 3 pixels. The second tool lies along the right side of the claw's arm and swings with it, on a new bone (`mount_tool_2` in `tools/art/models/specs/entity/_drone_gyroscope.js`; nothing else of the two models changed).
- Test: `UtilityModuleGameTests.everyModuleOfTheDroneAndTheMechHasAPlaceOnBothTheirLooks` reads the Drone as well as the Mech.
- Seen to fail: 2 of 2 faults (the claw's second tool mount taken off the plain Drone's model, the first utility mount off the gyroscope's), each named by the test.
- Drawn with `frames.js` over a whole cycle of `idle` and `thrust` on both looks, with the tallest modules in both places: nothing passes through them.
- Not seen in a client: the pictures come from the model kit, which draws the game's own files.
- Known issues: `drone-modules-not-drawn` is fixed.
