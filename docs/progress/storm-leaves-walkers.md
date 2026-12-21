## 2026-12-21: A storm on ruined Earth leaves a body on foot alone (`storm-leaves-walkers`)

- Fixes `walking-mech-drifts` (survival playthrough of 2026-12-20, items 96 and 97): a Mech on foot on ruined Earth slid at 0.6 to 0.9 b/s with no key held, one way for minutes, until a block stopped it, and its clicks missed.
- **Cause:** the storm of the required addon Create: Advanced Electricity ("stormy"). While one blows, its client pushes the player along its wind every tick, wherever the eyes see the sky: at full strength on the ground, at 0.35 of it in the air. With vanilla's ground friction that comes to about 0.7 b/s. The server never sees a push, so its own speed for the body read zero, as the issue noted. `no-storm-in-space` (2026-11-27) had turned the same push off in deep space.
- **Fix:** on ruined Earth the push reaches only a body flying on its thrusters (`StormInSpace.pushes`, `mixin/StormInSpaceMixin` at the addon's `StormClient.push`), as our own Earth wind does: `docs/design/earth.md` says Earth's weather moves nothing grounded. Its gusts and wind sound stay, and other dimensions are the addon's.
- Tests: `StormInSpaceTest` (who is pushed where; the addon still has the method the mixin hooks). Fault: 1 of 1 caught.
- Client look: on ruined Earth at 381.5 66 386.5, a Mech on foot in survival, no key held, `/weather stormy`: without the fix it slid 4.1 blocks due north within ten seconds until a block stopped it (`build/client-shots/storm-walk-unfixed.png`); with it, it stood on the same spot for 20 s of storm (`storm-walk-fixed.png`). In calm weather it stood still both times.

## Decisions pending (for the owner)
- (n1221j-storm-on-earth) The addon's storm still pushes a flying body on ruined Earth, blows gusts and plays its wind there, also with the Climate Shield up ("The storms are over"). Default taken: only the push on foot is gone.
