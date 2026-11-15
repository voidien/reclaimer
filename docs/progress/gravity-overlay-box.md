## The debug gravity overlay draws a box field as its box (2026-11-14)
- Photo mode's overlay (O, `debug/GravityOverlay`) drew a box field's rings as the sphere that holds it, with only its label giving the box's sides (a known issue from Track G2). It now draws the box itself, its twelve edges in the box's own axes, so on a turned ship the drawing turns with it: `GravityOverlay.boxCorners` gives the eight corners of the room `GravityField.inBox` holds, from `GravityField.BEHIND` under the face to its height over it. A sphere is drawn as before.
- Unit test `GravityOverlayTest.aBoxFieldIsDrawnAsTheRoomItPullsIn`: on a wall in the world's axes and on a deck turned 30 degrees, every corner is just inside the field and a step out along any of the box's axes is outside it, and the edges are the box's depth, height (with the 0.25 under the face) and width. The GameTest that draws a plane field's overlay (`GravityGameTests`, a deck turned on its side) is unchanged.
- Docs: `docs/design/world-and-dust.md` (the overlay sentence of the Gravity Generator).

## Known issues
- Not seen in the client: the drawing is the server's lines, as the rings were; the test reads them.
- This replaces the known issue "The debug gravity overlay still draws a box field's rings as the sphere that holds it; its label gives the box's sides."
