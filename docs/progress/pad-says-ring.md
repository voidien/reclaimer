## pad-says-ring: a launch pad that sets itself down says so, and the sneak-use names the missing ring cell (2026-11-26)

The owner's answer to `n1126g-pad-down-says-nothing` ("Both"), from replay finding 76: I mined a ring block of the pad in `vrfirst6`, the pad set itself down with no word, the payload line went on filling a controller that would not fire, and finding the gap (a second cell was air too) took reading the ring cell by cell.

- **The pad says when it sets itself down.** `LaunchComplex.check`, on a broken ring, tells every player within 64 blocks of the controller (`LaunchComplex.TELL_RANGE`) in the chat: "The launch pad at X Y Z set itself down: a ring block is missing at X Y Z." Once: a pad already down checks nothing.
- **The sneak-use names the cell.** With at least half the ring standing, a refused assembly says "one frame block is missing, at X Y Z" or "N frame blocks are missing, the nearest at X Y Z" (the nearest to the player; `LaunchComplex.ringMessage`). With less than half it gives the ring's shape as before, which is what a first builder needs.
- A computer's `assemble()` still answers `ring_incomplete`; nothing changed for CC.
- Test: `LaunchComplexGameTests.aPadThatSetsItselfDownSaysSoAndTheUseNamesTheMissingCell` (the chat line and its six numbers, nobody out of hearing told, no second line from a pad already down, one and two blocks gone, most of the ring gone, the ring whole again).

Seen to fail: four faults, all caught (the hearing range made endless; the chat line removed; the farthest cell named for the nearest; the shape never given).

Client look: in the `launch` scene (world `vrtest`) a ring corner set to air: within two seconds the chat read "The launch pad at 20512 200 20000 set itself down: a ring block is missing at 20505 200 20000." on two lines. With four corners gone a sneak-use (`debug use ... sneak`) put "The ring is incomplete: 4 frame blocks are missing, the nearest at 20519 200 20000." on the action bar, on one line clear of the hotbar; with three set back: "The ring is incomplete: one frame block is missing, at 20505 200 20000." Clip `pad-says-ring.mp4` (the chat line).

## Ideas for the owner
- (n1126h-pad-missing-for-computers) **A computer could ask which ring cells are missing.** `LaunchComplex.missingFrames` now lists them; the launch controller's peripheral could give them as `missing()`, so a script that keeps a pad running can say where the gap is. Not built: nobody asked.
