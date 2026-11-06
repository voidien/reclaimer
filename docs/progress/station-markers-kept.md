## Fix: a station out of sight stays on the station list
- The mod review (2026-11-06, "stations vanish") found that a station dropped off the level's `StationList`, and so off the HUD, as soon as its chunk unloaded: hearts register only while loaded (`Stations.track` from `onLoad`), and an unloading chunk calls `setRemoved` on its block entities, so the next refresh left the station out. Markers only ever showed stations within view distance.
- `Stations.refresh(level)` now keeps a station listed before whose heart isn't loaded, as it was last seen, while the chunk at its position is unloaded (`Stations.loaded(level, position)`, `ServerLevel.hasChunk`). Once that chunk is loaded again with no heart of its id (broken, its ship gone, or never there), the next refresh drops it. A heart that moves (assembled into a station, set down) keeps its id and claims its entry at once.
- The level's `stations` attachment is now saved with the level (`.serialize(StationList.CODEC)`), so markers outlive a restart. The codec already read lists without the newer fields.
- A Helper Drone looking for somewhere to charge passes over a station out of sight (`StationList.nearest(from, range, which)`): it could not reach it, and would stop at the edge of the loaded area.
- The Replicator's station speed, a drone's charge from a nearby station and the Uplink Seat share still read every listed station. Their ranges (8, 32 and 8 blocks by default) keep a player or drone in range of an out-of-sight station only at the very edge of the loaded area.
- GameTest `StationCoreGameTests.aStationOutOfSightStaysListed`: a listed station at a never-loaded spot (9,000,000) stays through a refresh, and one listed in a loaded chunk with no heart goes; `nearest` with the drone's filter skips the one out of sight. The existing `aPlacedCoreIsListed` still sees a broken core go. Fault-checked: not carrying stations out of sight, carrying them in a loaded chunk too, and `nearest` ignoring its filter each fail the test.

## Known issues
- A station on a ship that drifts into unloaded chunks is listed where the last refresh (up to a second before it unloaded) saw it. If that spot's chunk is still loaded, the station drops off the list until its ship loads again.
- The drone's filter in `HelperDrone.nearestHome` has no test of its own; the test checks the `nearest` filter it uses.

## Ideas for the owner
- A `/void_reclaimer debug stations` command listing the level's stations with "loaded" or "out of sight" for each (the review raised it too) would make this list easy to check in a world.
