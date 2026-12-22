## 2026-12-22: The Mech is as tall as a player (body overhaul, step 3: `mech-one`)
- The Mech's size class has scale 1.0 (it was 1.2), so its box is 0.6 by 1.8 blocks and its eyes are 1.62 up (they were 0.72 by 2.16, and 1.94). It goes through a passage two blocks high. A body already worn, parked or saved takes the new size when it loads: the size is data, nothing in a save changes.
- Unchanged: reach, speed, step, mass and slots (none is worked out from the scale), and the Colossus, which keeps the Mech's model, its scale of 5 and its box of 3 by 9. No rig, model or animation file is touched, so the Mech is the old model drawn a sixth smaller.
- What follows the size: the Mech's Mag Boots draw it in from 3.125 blocks (3.75 before), its exhaust, where a shell is set down, the free spot it is recalled to, and the body screens.
- A three-block cabin still has no room for a Mech on the Helm's base (1.25 + 1.8 = 3.05), so it still steps out beside the chair.
- Words: the tooltip of the config `gravity.bootsDrawReach` says a Mech reaches two and a half times as far as a Drone.
- Tests: new `BodyGameTests.aMechGoesThroughATwoBlockPassage`. `TetherGameTests.aSpotFitsTheBodyThatWillStandThere` reads the Mech's size from its class and gives it the spot under a ceiling three blocks up; a taller box takes the Mech's old part. `SpotForReadoutGameTests` uses the test pack's barge for the size no spot fits. `BoxedReliefGameTests.aMechLetGoInASlantedShaftIsFreedAtEveryOffset` cuts its shaft to a radius of 0.8, since a Mech of the new size stood clear at one of the 64 offsets in one of 0.9. `HeldJamTest` starts from where the smaller box comes to rest in the replay's slot. `MagBootsGameTests` checks the reach itself. `PortalSweepTest`, `PortalWhyBoxTest`, `RoughRockWalkTest`, `SpotForReadoutTest` and `BodyLookTest` pass the new size.
- RESULTS_LINE
- FAULTS_LINE
- Not seen in a client: the smaller Mech, its view from 1.62 blocks up, its hands and tools in first person. The old model stands about 1.56 blocks tall in the 1.8 box. The rig file has no size of its own on this branch; the branch `rig-looks` adds an optional `scale` to it, and 1.15 there would fill the box without touching a shared file.
- Left: the sign of the showcase's Mech shell (`ShellExhibit`) still says "scale 1.2".
- Known issues: none.

## Decisions pending (for the owner)
- (n1222y-q-mech-boots-reach) **The Mech's Mag Boots reach 3.125 blocks, down from 3.75.** The reach is the Drone's 1.25 times the body's size, so it shrank with the Mech. Taken: the rule as it is.
- (n1222y-q-mech-model-fill) **The old Mech model is about 1.56 blocks tall in a 1.8-block box until the knight comes.** Taken: left so, as the plan's step says.
- (n1222y-da-mech-boots-words) **The boots' config tooltip says "a Mech two and a half times as far"**, where it said three times.
