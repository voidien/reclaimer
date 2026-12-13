## Debug tools: `debug ray`, the rangefinder's ray with no computer (2026-12-13, debug-ray)
The owner's Build it on `n1213a-idea-debug-ray` (raised by the rangefinder's builder and its reviewer: it would have shown the chunk-loading bug the review found in a minute).
- `debug ray <pos> <dx> <dy> <dz> [reach]` (`debug/RayReadout`): the ray `range()` casts (`SensorRay.cast`) from the block at `pos`, and the readout of it: the start (the block's centre in the world, and the ship when `pos` is in a plot), every chunk column the walk read (`SensorRay.loadedReach`, each marked when not loaded), where it is cut (the margin short of the first unloaded chunk) or "Not cut", and the hit (block id, point, distance from the centre, world block or the ship's name) or "Met nothing". Reach: the one asked (0.001 to 4,096), else config `vesselSensorRayRange`. Read only: it loads no chunk.
- Tests: `RayReadoutGameTests.debugRayNamesWhatItMetAndWhereAnUnloadedChunkCutIt` (main suite: stone 5 blocks east met 4.5 from the centre, not cut; a 2,000-block ray north cut short of an unloaded chunk it names, which stays unloaded; no ray for a direction with no length).
- `docs/debug-commands.md`: the row.

## Decisions pending (for the owner)
- None (built on the owner's Build it; read-only).
