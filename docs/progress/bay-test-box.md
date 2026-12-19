## Tools: bay-test-box, a Repair Bay's box built round a vessel in one command (2026-12-19, bay-test-box)

The owner's Build it on `n1218k-idea-bay-test-box` (checking the hold meant building a frame by hand, minutes every time).
- Closes: n1218k-idea-bay-test-box
- `/void_reclaimer debug bay hold [margin]` (`debug/BayTestBox`): frame blocks on the twelve edges of a box `margin` blocks (default 2) clear of the nearest vessel's world box, and the bay on the edge at the least x and z, one block up. All or nothing: a side past `repairBay.maxSide`, an edge not loaded, or a block that is no frame on an edge refuses and names the place.
- The idea wrote `debug bay hold <pos>`; it takes the nearest vessel, as the other vessel readouts do, and an optional margin instead of a place.
- Listed in `docs/debug-commands.md` (a script row and a task row).

Tests: `BayTestBoxTest` (the box's corners, the edges each once and only edges); GameTest `BayTestBoxGameTests.theTestBoxFormsRoundAVesselAndHoldsItAndABlockedEdgeBuildsNothing`. Faults: 3 in `~/Projects/reclaimer-audit/solo-1219b/bay-test-box/faults.txt`.

Not seen in a client: a debug command, checked by the GameTest.

Known issues: none.

## Decisions pending (for the owner)
- (n1219b-da-bay-hold-args) Decided alone (a debug tool): `debug bay hold [margin]` takes the nearest vessel and a margin (default 2), not a place. Undo: a place argument for the bay.
