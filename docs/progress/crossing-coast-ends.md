## 2026-12-24: a passenger who floats aboard is not driven into the wall when the ship stops past a portal (`crossing-coast-ends`)
- **Found in a two-player run of 2026-12-24, and it killed the passenger:** after a crossing, the frame a floating passenger flies in held the ship's speed as it was for three seconds. The ship touched the ground and stood still within one, and the dampener went on driving the passenger into its wall at 7 blocks a second. (The run's config still had `crash.wearsFirst` off, an old default: with it on, the body's sections wear first.)
- Now the frame follows the ship as it is once the two speeds part by 1 block a second, from half a second after the crossing on (`RejoinPlace.followsAgain`). Both numbers are in the code, not the config. In the run's traces a client's copy of the arrived ship was within 0.3 blocks for ten ticks and exact after.
- Not after an orbit catch-up, where a client's copy glides for two seconds: that part of `docs/known-issues/carried-coast-hull-change.md` stays open.
- Tests: `ShipPortalGameTests.aFloatingPassengersFrameStopsWithTheShipAfterACrossing`, `CrossedCoastTest`. Faults (`tools/fault.py`): 3 of 3 caught; the 37 portal tests pass.
Client look: PENDING

## Decisions pending (for the owner)
- [n1224k-coast] A floating passenger's carry after a portal ends once the ship's speed parts from it by 1 block a second, from half a second after the crossing on. Default taken: both numbers as they are, in the code. Asked on the agent board.
