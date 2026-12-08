## The spin ring scenes, tilted and upside down (2026-12-08, `scene-spin-ring-tilted`)
**Asked by:** the owner's go of 2026-12-08 on the plan of row n1207a-physics-tools (the ideas file's IDEA-001/003/004; `docs/design/world-and-dust.md`, "Gravity ideas": "tilted and upside-down ring scenes ... before any camera or physics change"). For the owner's scenario D: the camera and a held body on a ring whose spin axis is not straight up.

- **The commands.** `scene ring tilted [degrees]` (45 when none is given, -180 to 180) and `scene ring inverted` (180); `bigring` takes both. Any other scene refuses them in chat.
- **How it is built (`debug/RingScene`).** The ring and its four vessels are built and assembled as ever, then turned together about the east-west line through the ring's middle (`RingScene.turn`), each ship's position and orientation by the same turn, so every vessel still stands in front of its clamp; after the usual settle the clamps take them in, and the ring is spun about its own axis (`RingScene.axis(tilt)`) at the same speed as the upright ring. The tilt rides through the rebuild and the wait for an unloaded ring. The east and west clamps stay where they are; the view is the upright ring's.
- **Tests.** `RingSceneGameTests.aTiltedRingDocksItsVesselsAndSpinsAboutItsTiltedAxis` (45°) and `anInvertedRingDocksItsVesselsAndSpinsUpsideDown` (180°), each in a batch of its own: the ring is the only ship, all four clamps hold a vessel, its own up lies along the tilted axis, and it turns at the scene's spin along that axis and not off it. The four older ring tests pass unchanged.
- **Docs.** The `ring` paragraph and the test scenes line of `docs/debug-commands.md`.

**Result.** `tools/gametest.sh main RingSceneGameTests`: all 6 required tests passed (2026-12-08).

Faults seen to fail (`tools/fault.py`, cold, both tests): the turn left out (`if (false)`): both fail, the inverted ring's up is (0, 1, 0), not (0, -1, 0); the spin set about the world's up instead of the ring's axis: both fail, the inverted ring turns at -0.906 rad/s about its axis, the 45° ring's up wanders off its axis. 2 of 2 caught.

Not seen in a client: a debug command's variant; no screen, HUD or player text but its chat refusal changes.

Known issues: none.

## Decisions pending (for the owner)
- (n1208b-ring-tilt-args) **The tilted ring's command shape, decided alone (a debug tool):** `scene ring|bigring tilted [degrees]`, 45° by default and -180 to 180, and `scene ring|bigring inverted` for 180°; the tilt turns the ring about the east-west line through its middle, so the east and west clamps stay put, and the view stays the upright ring's. Undo: say which axis or default you want.
