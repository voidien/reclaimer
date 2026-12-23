## 2026-12-23: `debug lookat` turns your eyes to an entity (`debug-look-at`)
- The approved idea `n1222z-idea-debug-look-at`: in the test client a click on a parked body, or a picture from the side, needed exact coordinates, and a miss cost a whole client run.
- `/void_reclaimer debug lookat <entity>` turns your view to the middle of its hit box, aimed from the eyes, and prints how far it is against your reach and what a click would meet first (`debug/LookAt`). It moves nothing else.
- Tests: `LookAtGameTests.debugLookatTurnsTheEyesToAnEntityAndNamesWhatIsInTheWay`.
- Seen to fail: 3 of 3 faults (aimed from the feet; yaw mirrored; a block in the way not named).
- Not seen in a client: a debug command, first used by the next look that needs it.
- Known issues: none.
- Closes: n1222z-idea-debug-look-at
