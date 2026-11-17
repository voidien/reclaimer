## 2026-11-17: `faceVelocity` lets go of a way later than it takes it up (`n1116z-ap-face-hysteresis`)
The owner answered the Running page's row `n1116z-ap-face-hysteresis` "Build it" (2026-11-17). A ship that drifts at about 0.1 blocks a second, the speed under which `faceVelocity` has no way to face, took its wish away and gave it back every few ticks: the nose set off after a way, stopped, set off again.

- **The change:** `Autopilot.Situation` gains `faced`, whether the command wanted a way of the nose on the tick before (the 8-argument constructor keeps working, with `faced` false; `Situation.faced(boolean)` copies it). `FaceVelocity` takes a way up at `SLOWEST` (0.1 blocks a second) as before and, once it has one, keeps it down to the new `KEEPS` (0.05). The Helm counts it: `HelmBlockEntity.faceWanted` is set each tick from whether the command had a way, and reset when the script gives another command (the same command given again, as a script does for its dead man's switch, keeps it). It is not saved: a Helm that loads takes the way up at 0.1 again.
- **Only `faceVelocity` reads it.** `faceDirection` and the other commands ask for the same whatever `faced` is. No other command has a band; `reached` (the 2 degrees of `ap-face-reached`) is a separate number that is not affected.
- **Tests:** `AutopilotTest` (`faceVelocityKeepsItsWishDownToHalfTheSlowestOnceItHasOne`, `facedIsOnlyWhatTheCommandAsksOfASpeed`) and the GameTest `AeronauticsGameTests.aScriptsFaceVelocityKeepsItsWayWhenTheShipSlowsDown` (spot 425_000: the nose turns onto a north-east way at 0.42 blocks a second, the ship is slowed to 0.07 north, and the nose turns back north).
- **Docs:** `docs/CC_PERIPHERALS.md` (the `faceVelocity()` row) and `docs/design/ships-and-stations.md` (the autopilot table row).

### Decisions pending (for the owner)
- **Is 0.05 the right lower speed?** The row named a "band against flicker" and no number. The default is half of `SLOWEST`: a ship that has a way keeps it until it is at less than half the speed that takes one up, which keeps the nose steady about 0.1 and still lets it go when the ship has stopped. It is one constant (`Autopilot.FaceVelocity.KEEPS`).

### Ideas for the owner
- None.
