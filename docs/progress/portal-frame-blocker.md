## 2026-12-21: The Portal Igniter names the block inside a frame that keeps it from lighting (`portal-frame-blocker`)

Found by reading the code in the known-issues sweep.

- A whole portal frame with something inside said only "Something is inside the frame. Clear it to light the portal." A frame for a vessel can be 32 x 32 inside, and what is in the way may be as small as a torch.
- It now says "Something is inside the frame: Torch, at 12 70 -34. Clear it to light the portal.", the lowest block inside.
- Which frames light is as before.
- Tests: `PortalShapeTest.aBlockedFrameNamesTheLowestBlockInside`; `PortalGameTests.aBrokenFrameDoesNotLight` reads the igniter's line.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-portal-frame-blocker`.

Not seen in a client: the test reads the line; it shows on the action bar, where the shorter line already did.
