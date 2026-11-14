## Black holes: the edge takes a body that crosses it (2026-11-14)
Black holes Phase 2, PR 5, the second half of the edge for bodies: `blackhole/BlackHoleEdge` checks each player's body on the server, every tick of its own, against the edge of the black hole nearest it. A body inside the edge, or whose path since its last tick passed inside it (so a fast body cannot skip over the edge between two ticks), is killed by `void_reclaimer:black_hole`, which leaves nothing (PR 4): the main body is gone for good, and a shell being flown is gone while the mind goes home, in the same tick (the check runs before the end of the server's tick, where the wake is made).
- A path is only drawn within one body: a move of over 32 blocks in a tick (`BlackHoleEdge.JUMP`, over three times a ship's top speed: a teleport), a link, a wake or a respawn starts it again where the body is. Without that, a main body waiting within 32 blocks of where its shell crossed was taken the next tick (found while writing the tests).
- Left alone: creative and spectating bodies, a body another mod carries (`api/CarriedEntities`), anything outside deep space, and a body that is already dying.
- A new event, `api.event.BlackHoleCrossedEvent` (cancelable; the entity, the kind's id, the middle and the edge radius), fired before the edge takes a body and asked again each tick it stays inside (`docs/design/extension-points.md`).
- `debug blackhole` in `docs/debug-commands.md` says the edge now takes a survival body.

Tests: unit `BlackHoleEdgeTest` (the path's math); GameTests `BlackHoleEdgeGameTests` (batch `black_hole_pull`, through a real player tick by the black hole nearest spawn): `aBodyInsideABlackHolesEdgeIsTaken`, `aBodyThatPassesThroughTheEdgeBetweenTicksIsTaken`, `aJumpPastABlackHoleIsNotACrossing`, `aCreativeOrCarriedBodyIsLeftAlone`, `anAddonCanKeepABodyAtTheEdge`, `aShellFlownIntoTheEdgeIsGoneAndTheMindWakesUnharmed`. Seven faults, each caught: only the path's end checked, no jump rule, a path drawn across a wake, creative and carried bodies not skipped, a cancelled event ignored, and an unclamped path (the unit test).

## Known issues
- Ships, loose items and mobs at the edge: the next PRs. Nothing on the HUD marks the point of no return yet.
- A shell whose wake fails (its home body unreadable, nowhere to wake) stays in the shell inside the edge, and the edge asks again every tick, logging the failed wake each time. A wake fails only on a broken save.
- The edge is checked against the body's middle, so a big body (a Titan) is taken when its middle crosses, not its outer hit boxes.

## Decisions pending (for the owner)
- **A body is taken when its middle crosses the edge**, not the edge of its box or its hit boxes: default the middle, the point the pull is worked out at. Alternative: any part of its box, which takes a Titan some blocks sooner.
- **A move of over 32 blocks in one tick is a jump**, and only where it lands counts (a teleport across a black hole is not a crossing): default 32 blocks a tick, three times a ship's top speed.
- **An addon that cancels the crossing is asked again every tick** the body stays inside, with no grace: default yes, so a shield that runs out lets the edge take the body at once.

## Ideas for the owner
- A `debug blackhole goto <edges>` argument, to land a set number of edge radii out (say 1.5 for the inner band, 3 for the point of no return): today `goto` lands only at 24, and the client checks of the HUD's point-of-no-return mark and the inner band would want the others.
