## 2026-12-22: pick a plate's shape from a wheel (`hull-shape-wheel`)
- With a hull plate in hand, hold the key under Esc: a wheel shows the full block and the seventeen shapes, drawn in that plate's own look. Let go on one and every plate goes in as it, one plate each; an outline shows which way round the next one will lie (the owner's answer n1222b-q-pick).
- A right-click on the wheel reshapes the placed plate the crosshair is on, for nothing, and keeps its wear; on the shape it already has, it turns it.
- It is the Module Wheel's key: a tool works from an empty main hand, so with a plate in it that wheel has nothing to pick. With the plates in the other hand and the main hand empty the key still opens the Module Wheel. It is a binding of its own in Controls. The default was taken alone (n1222k-wheel-key).
- Stairs and slabs from the crafting table stay as they are and are not on the wheel (n1222k-stairs-slabs).
- Every plate's tooltip names the key.
- Tests: `ShapeWheelScreenTest` (the mouse on a cell points at its shape, every shape has a cell, they fit the smallest window), `HullShapeGameTests.theWheelReshapesAPlacedPlateForNothing` (what the server does and refuses), the message in `EveryPayloadRoundTripsTest`, the key in `KeyDefaultsTest`.
- 7 of 7 faults caught.
- Not seen in a client yet: the looks at the plates, shapes, wheel, sloped lamp and window and the First Ship are taken together from the top of the stack (`cover-frame`, whose note has them).
- Known issues: none.
