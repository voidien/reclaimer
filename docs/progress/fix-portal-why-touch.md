## Fix: fix-portal-why-touch, `debug portal why` no longer counts a pane the body only touches (2026-12-18, fix-portal-why-touch)

Fixes the known issue `flyer-look` (found in the test client under `scene portal_flyer`, 2026-12-18): a Mech resting against the frame's bottom beam, its box's face flush on the pane's plane, read "in the pane at ...: sent on alone" while the game rightly never sent it.
- `ShipPortalTravel.blocksInside(AABB)`: the first and last block a box is inside as vanilla's `Entity.checkInsideBlocks` finds them (each face pulled in by 1.0E-7, read from the 21.1.265 sources), which is how the pane's `entityInside` is reached. `whyLines` reads its pane line through it, so a block the box only touches at a face is left out. Only the readout changes; the crossing itself was right.
- Test: `PortalWhyBoxTest` (the flyer-look box flush on z 20000 is inside only the blocks at z 19999; a top face flush on a block's face leaves the block above out; a box reaching 0.01 into the next blocks is inside them).
- Faults caught: see the ship log (the inset taken out of the high corner; the inset taken out of the low corner).
- Known issue `docs/known-issues/flyer-look.md` deleted; `docs/known-issues.md` rebuilt.
- Not seen in a client: the readout's pane line is read by its unit test; the flyer-look look already saw the wrong line, and the box it gave is the test's.
- Old wording: none.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-pwhy-inset) The readout takes vanilla's own 1.0E-7 inset (the known issue offered 1.0E-5 too), so it finds exactly the blocks the pane's crossing is reached through. Debug tool implementation, decided alone.
