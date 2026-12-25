## 2026-12-25: a command prints what the goggles say about a block (`block-says-command`)
A client check had to aim the camera at a block to read its goggles lines, and missed a block aboard a vessel under way.
- **`/vrclient goggles nearest <block> [radius]`** prints the overlay's lines for the nearest such block, in the world or aboard a vessel (64 blocks without a radius); **`/vrclient goggles at <x y z>`** does it for a place in the world, a place in a vessel's plot, or the world place a vessel's block is at now. The lines come from the client's own block entity, with those the overlay shows while sneaking when they differ (`client/debug/GogglesClient`, `debug/GogglesReadout`).
- It asks Create's own interfaces (`IHaveGoggleInformation`, `IHaveHoveringInformation`, `IProxyHoveringInformation`), so every addon's block answers too. It reads only.
- `/vrclient pins add` finds its blocks through the same search now (`GogglesReadout.near`); it does what it did.
- Tests: `GogglesReadoutGameTests.theGogglesReadoutFindsABlockAboardAVesselByItsPlace`, on a turned vessel.
- Seen to fail: 3 of 3 faults caught (`tools/fault.py`): vessels searched without their pose, a world place not looked up aboard, and the nearest not first.
- Client look: 2026-12-25, a vessel with an Intake on a Dust Tank flown at 8 blocks a second through a Metallic cloud; the command printed "Scooping Metallic dust: 0.4 a second", then 0.2 and 0.1 as the vessel slowed, and "Fly mouth first to scoop this cloud" before and after. So the Intake does scoop in a real client.
- Left: a piston pole's length, which the overlay works out by itself with no block entity, is not printed. `/vrclient pins add` was not run again in a client.
