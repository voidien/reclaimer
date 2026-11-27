## far-rock-gone: bare rock far past the world's top or bottom is removed (2026-11-26)

The owner's answer on row `n1126i-far-rocks-pile-up` ("only rock, any size, 512 past"). A piece that breaks off a rock (`Fracture.send`) is pushed along its way out for good, and one sent straight up never leaves the chunk columns a base keeps loaded: the replay save `vrfirst6` held nine such vessels 20,000 to 59,000 blocks above its rig. Each one still named `rock_fragment` also counted against `asteroids.mostPieces` (12), so rocks near a long-lived base would in time have stopped splitting.

- `asteroid/FarRocks`: every 100 ticks, a loaded vessel whose every block is in `#void_reclaimer:asteroid_blocks` (rock, ore, rich rock, asteroid stone), of any size, is removed once its middle is more than `asteroids.farRockGone` (512; 0 removes none) blocks past the level's top or bottom. One block of anything else aboard keeps it. No new tag: the tag is the test of "bare rock".
- `api/event/FarRockRemoveEvent` (cancellable; the level, the vessel's id, its place and its block count, no Sable type): an addon's no keeps the vessel, and it is asked again at the next look. In `docs/design/extension-points.md`.
- Tests: `FarRocksGameTests.bareRockFarPastTheWorldsTopIsRemovedAndNothingElse` (batch `far_rocks`, its listener flag is server-wide: bare rock far up, rock with an iron block, and bare rock 100 short of the margin; a listener's no keeps the first, without it only the first goes) and `FarRocksTest` (the height rule).
- Nothing a player sees: no text, and the vessels it removes are tens of chunks past where anything is built.
- Closes: n1126i-far-rocks-pile-up
- The known-issues line of `far-rocks-cause` is deleted; what is left of it is this note's own line.

Faults caught (4 of 4, `tools/fault.py`, cold): a vessel with anything else aboard also removed (the `blocks > 0` check out: "listeners were asked about 2 vessels, not the one far rock"); a listener's no ignored ("a listener said no and the far rock was removed all the same"); the margin left out of the height rule, in the GameTest (the rock 100 short was asked about) and in `FarRocksTest` ("exactly the margin past the top").

Known issues: the look sees only loaded vessels and only up and down. A piece that leaves sideways freezes where the loaded chunks end and stays in the save. Below the floor it is not seen working in play: a vessel moved to y -2600 in a copy of a save was no longer among the loaded vessels (removed by Sable or only not loaded, not determined). No size cap and no slowing of pieces: those options were not picked.
