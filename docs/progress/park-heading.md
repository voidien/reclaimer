## Held bodies 6.1b, part three: a parked body points where its deck carries it (2026-11-11)
- `Holds.parkedHeading` gives a parked big body's heading in the world from its ship's pose; `BodyTurning.of` answers with it first, so `BoxCollision`'s boxes, the box overlay and the thrust axes see the body where it stands on a ship that turns or tilts, whatever its view does.
- Drawn the same way: `HeldClient.push` turns by the whole frame and `localLook` gives the parked yaw with no pitch, for the player's own body and anyone else's.
- Let go, it keeps pointing where it stood (`BodyTurning.resume`) and turns to its view at its own rate, on the flying client and in what the server has heard.
- `BodyHeading.of(rotation, nearYaw)` reads a turn back as yaw, pitch and roll (pure; `partWay` uses it).
- Tests: `HeldPlayerGameTests.aParkedShuttlePointsWhereItsDeckCarriesIt` (14 boxes, corners equal on a deck tilted 20 and turned 35 degrees; the heading is heard at release), `BodyHeadingTest.aTurnReadsBackAsTheHeadingThatMakesIt`. Faults caught: `BodyTurning.of` ignoring the parked heading, no `resume` at release, a flipped up in `BodyHeading.of`.

## Known issues: a parked body's heading (2026-11-11)
- A parked body let go while its thrusters stay off (it drifts out of the field) snaps to its view: only a flying body turns from where it stood.
- `BodyTurning.at` (the HUD's nose mark, the photo camera) still answers by the view for a parked body; the body's drawing does not use it while parked.
- The heading is by the ship's pose this tick; between ticks the drawing uses the drawn pose, so the two can differ by a tick's turn on a fast-spinning ship.
