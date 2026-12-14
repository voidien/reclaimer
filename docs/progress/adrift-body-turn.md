## Flight: a big body adrift turns after its view (2026-12-14, `adrift-body-turn`)
A big body let go adrift (thrusters off in zero-G) by the frame it was parked in no longer snaps to its view in one tick: `BodyTurning.turn` now runs adrift too (`LivingEntityTravelMixin`), as it does in flight, so the body turns after the view at its own rate from where it stood, and its boxes and first-person cockpit don't jump. Narrows known issue L46 (what is left: `BodyTurning.at` still answers by the view while parked; a fast-spinning ship's heading can be a tick off).

- Tests: no new automated test (a client-side travel mixin); seen in the test client instead.
- Client look: a Titan parked on the scene ship (`debug hold @s park`), the view turned 90°, thrusters off, let go (`~/Projects/reclaimer-audit/solo-1213b/camera-letgo/l46.sh`). On main (`l46-before.txt`): the body's turn becomes the view's in the first frame after the let-go ("the view's"). On this branch (`l46-after.txt`): "turning after the view", yaw -180.0° then -169.4°, -143.8° a second later, -93.0° (the view's) after five.
- How to park a Titan in the test client: `/void_reclaimer debug hold @s park` (not `debug hold @s`, which holds it as a body of one box), after `scene ship`, `debug sit` and `ride @s dismount`.

## Decisions pending (for the owner)
- None.
