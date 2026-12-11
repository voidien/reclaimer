## Black holes: the Orbital Computer's dotted path (2026-12-11, orbit-path)

- The Orbital Computer, PR (4) (docs/design/plans.md, "The Orbital Computer"; the owner's answer `n1211b-orb-draw`, "a dotted predicted path in the world, near a hole only"): while a module carrying the upgrade works in the body and the body flies in a black hole's reach, `client/render/OrbitPathRenderer` draws the body's own predicted path round the hole (`space/OrbitPlot.path`, 128 points: one lap, or up to where it meets the edge or leaves the reach) as cyan dashes after the particles, plain lines as the black hole's look is drawn, so chunk rendering is untouched (Sodium safe). Worked out once a tick. Not at a Helm: a ship's orbit waits on the server's word, PR (2).
- `OrbitPathDots` (pure): a dash and a gap as long, each a 48th of its distance from the eye (at least half a block), so the dashes keep about one size on screen and the path thins with distance; alpha 0.9 near to 0.25 at the far plane; none past it; at most 512 pieces a frame.
- `FrameCost` times it (`render/OrbitPathRenderer stage`).
- Tests: `OrbitPathDotsTest` (new, 3).
- Seen to fail: `tools/fault.py`, 4 of 4 caught: no gaps (all drawn), dashes not lengthened with distance, nothing cut at the far plane, the cap checked only between segments (515 pieces).
- Client look: the test client at 1280 x 720, round the orbit scene's small hole with the upgraded Gravimeter: held still, the path is a straight dashed line into the hole; flown along the way round, cyan dashes curve round the hole ahead of the body, longer near the eye and finer far off, over the stars and the disc, with no flicker on turning. Round a giant rock (orbit-rocks) the path curves into the rock.
- Known issues: none new.
- Ref: `orbit-path`.

## Decisions pending (for the owner)
- n1211w-da-orbit-path-look: the path is cyan dashes, each with a gap as long, a 48th of their distance from the eye (at least half a block), fading from 0.9 to 0.25 alpha toward the far plane, at most 512 pieces. (Decided alone: what the screen shows, no gameplay effect.)
