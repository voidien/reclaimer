## Debug tools: the base scene's doors are tall enough for a Mech (2026-12-13, scene-base-mech-doors)
A Mech frame (size class scale 1.2) stands about 2.2 blocks tall, but every way through `scene base` was 2 high: the station's 2 x 2 iris, its porch (floor y 0, roof y 3), the vessel's 2 x 2 bow hatch and the 2-high Hull Door to the hold.
- `debug/BaseScene`: the station's door and the vessel's hatch are Iris Hatches 2 wide and 3 tall (an iris may be a rectangle: `IrisHatches` sizes width and height apart); the porch's roof is at y 4, with its sides one higher; the Hull Door in the cockpit's bulkhead is now a 2 x 3 iris in line with the hatch (`BaseScene.HOLD_DOOR`), so every door of the scene opens the same way. Chat's lines and the class's javadoc say so.
- `docs/debug-commands.md`: the `scene base` row.
- Tests: `BaseSceneGameTests` checks each of the three irises is 2 x 3 (six segments) and starts shut.
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/scene-base-mech-doors/faults.txt` (the station's door and the hold's iris each put back to 2 tall).
- Not seen in a client: no player text states a rule; the next pack carries it.
- Ref: `scene-base-mech-doors`.

## Decisions pending (for the owner)
- (n1213a-da-scene-base-mech-doors) The base scene's doors became 2 wide and 3 tall so a Mech walks through, and the hold's Hull Door became an iris like the others; a test scene's layout, decided alone.
