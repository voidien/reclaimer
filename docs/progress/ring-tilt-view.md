## Tooling: a tilted test ring is seen along its own axis (2026-12-08, ring-tilt-view)

- The owner's Build it of 2026-12-08 on idea n1208b-ring-tilt-view (from the scene-spin-ring-tilted builder). `scene ring|bigring tilted [deg]` and `inverted` put the player at the upright ring's spot until now, so a ring tilted 90° or more was seen edge-on or from below and every scenario-D check began by turning the camera. `RingScene.view(origin, size, tilt)` now turns the upright view's spot (90 up and 55 south, times the size) with the ring, by the same `turn(tilt)` about the east-west line, and points the camera at the ring's middle, with no roll. The upright view is unchanged, to the block and the degree.
- Tests: `RingSceneTest.aTiltedRingIsSeenAlongItsOwnAxisAsAnUprightOneIs`, for both sizes and six tilts (45, 90, 135, 180, -45, -120): the spot is as far from the middle and as far off the ring's axis as the upright view's, the yaw and pitch look at the middle, and an inverted ring is seen from below; the upright view is the old one.
- Seen to fail (`tools/fault.py`, 1 of 1 caught): the tilted spot left unturned fails it ("as far off the axis at 45.0", 0.97 for 0.85).
- Docs: `docs/debug-commands.md`, the tilted scene's line.
- Client look (2026-12-08, `quick.sh`, owner's ask): `scene ring`, `scene ring tilted 90`, `tilted 135` and `inverted` each put the camera where the ring is centred and seen at the same slant as the upright one; at 135° and inverted the sun shows behind the ring, the camera turned with it.
- Known issues: none.

## Decisions pending (for the owner)

- None.
